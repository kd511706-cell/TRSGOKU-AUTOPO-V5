package com.rhs.autopot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class AutoPotClient implements ClientModInitializer {

    // ---- settings (change in the GUI, saved to config/trsgokuautopot.properties) ----
    static float healBelow = 10.0f;        // health points; GUI setting is 1-10 hearts
    static int   throwCooldownTicks = 10;
    static int   restockDelayTicks = 3;
    static int   switchDelayTicks = 1;
    static boolean autoPotToggleMode = false; // false = key press looks down and throws once; true = key toggles health-trigger auto heal
    static int   lookHoldTicks = 0;           // retained for compatibility; camera now restores immediately
    static int   potionsPerPress = 2;          // 1 to 5 healing splash potions per R press

    static boolean autoPotOn = false;
    static boolean restockOn = false;
    private static int throwCooldown = 0;
    private static int restockCooldown = 0;
    private static float savedPitch = 0f;
    private static boolean pendingThrow = false;
    private static int pendingPreviousSlot = -1;
    private static int throwsRemaining = 0;
    private static int lastPotionSlot = -1;

    // Raw GLFW polling keeps these bindings out of Minecraft Controls.
    static int autoPotKeyCode = GLFW.GLFW_KEY_R;
    static int restockKeyCode = GLFW.GLFW_KEY_H;
    static int guiKeyCode = GLFW.GLFW_KEY_RIGHT_SHIFT;
    private boolean autoWasDown, restockWasDown, guiWasDown;
    private int throwStage = 0;

    @Override
    public void onInitializeClient() {
        loadConfig();


        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.interactionManager == null) return;

        long window = client.getWindow().getHandle();
        boolean autoDown = GLFW.glfwGetKey(window, autoPotKeyCode) == GLFW.GLFW_PRESS;
        boolean restockDown = GLFW.glfwGetKey(window, restockKeyCode) == GLFW.GLFW_PRESS;
        boolean guiDown = GLFW.glfwGetKey(window, guiKeyCode) == GLFW.GLFW_PRESS;
        if (client.currentScreen == null) {
            if (autoDown && !autoWasDown) {
                if (autoPotToggleMode) {
                    autoPotOn = !autoPotOn;
                    player.sendMessage(Text.literal("Auto Pot: " + (autoPotOn ? "ON" : "OFF")), true);
                } else throwPot(client, player, true);
            }
            if (restockDown && !restockWasDown) {
                restockOn = !restockOn;
                player.sendMessage(Text.literal("Potion Restock: " + (restockOn ? "ON" : "OFF")), true);
            }
            if (guiDown && !guiWasDown) client.setScreen(new SettingsScreen());
        }
        autoWasDown = autoDown; restockWasDown = restockDown; guiWasDown = guiDown;

        if (throwCooldown > 0) throwCooldown--;
        if (restockCooldown > 0) restockCooldown--;
        // Send the potion-use action immediately after selecting the potion and aiming down.
        if (pendingThrow && throwStage == 1) {
            // The selected slot and downward rotation are sent before this use packet.
            client.interactionManager.interactItem(player, Hand.MAIN_HAND);
            throwsRemaining--;
            if (throwsRemaining > 0) {
                // Find a second potion in another hotbar slot. Splash potions normally
                // do not stack, so the second throw must select the next available stack.
                int nextSlot = findHealingSplashInHotbarExcept(player, lastPotionSlot);
                if (nextSlot >= 0) {
                    lastPotionSlot = nextSlot;
