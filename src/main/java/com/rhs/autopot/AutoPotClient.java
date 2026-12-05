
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

    // ---------- Settings ----------

    static float healBelow = 10.0f;

    static int throwCooldownTicks = 10;
    static int restockDelayTicks = 3;

    static int switchDelayTicks = 1;
    static int throwDelayTicks = 1;

    static int lookDownDegrees = 90;

    static int potionsPerPress = 2;

    static boolean autoPotToggleMode = false;
    static boolean lookDownEnabled = false;
    static boolean switchBack = false;

    static boolean autoPotOn = false;
    static boolean restockOn = false;

    // ---------- Timers and counters ----------

    private static int throwCooldown = 0;
    private static int restockCooldown = 0;

    private static int switchDelayCounter = 0;
    private static int throwDelayCounter = 0;

    // ---------- Camera state ----------

    private static float originalPitch = 0.0f;
    private static boolean pitchSaved = false;
    private static boolean shouldLookDown = false;

    // ---------- Throw state ----------

    private static boolean pendingThrow = false;

    private static int pendingPreviousSlot = -1;
    private static int throwsRemaining = 0;
    private static int lastPotionSlot = -1;

    private int throwStage = 0;

    /*
     * Stages:
     * 0 = Idle
     * 1 = Look down
     * 2 = Wait throw delay and throw
     * 3 = Wait switch delay and select next potion
     * 4 = Finish and restore settings
     */

    // ---------- Key bindings ----------

    static int autoPotKeyCode = GLFW.GLFW_KEY_R;
    static int restockKeyCode = GLFW.GLFW_KEY_H;
    static int guiKeyCode = GLFW.GLFW_KEY_RIGHT_SHIFT;

    private boolean autoWasDown;
    private boolean restockWasDown;
    private boolean guiWasDown;

    @Override
    public void onInitializeClient() {
        loadConfig();
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    // ---------- Main Tick ----------

    private void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;

        if (player == null || client.interactionManager == null) {
            return;
        }

        long window = client.getWindow().getHandle();

        boolean autoDown =
                GLFW.glfwGetKey(window, autoPotKeyCode) == GLFW.GLFW_PRESS;

        boolean restockDown =
                GLFW.glfwGetKey(window, restockKeyCode) == GLFW.GLFW_PRESS;

        boolean guiDown =
                GLFW.glfwGetKey(window, guiKeyCode) == GLFW.GLFW_PRESS;

        if (client.currentScreen == null) {

            if (autoDown && !autoWasDown) {

                if (autoPotToggleMode) {
                    autoPotOn = !autoPotOn;

                    player.sendMessage(
                            Text.literal("Auto Pot: " + (autoPotOn ? "ON" : "OFF")),
                            true
                    );

                } else {
                    throwPot(client, player, true);
                }
            }

            if (restockDown && !restockWasDown) {
                restockOn = !restockOn;

                player.sendMessage(
                        Text.literal("Potion Restock: " + (restockOn ? "ON" : "OFF")),
                        true
                );
            }

            if (guiDown && !guiWasDown) {
                client.setScreen(new SettingsScreen());
            }
        }

        autoWasDown = autoDown;
        restockWasDown = restockDown;
        guiWasDown = guiDown;

        if (throwCooldown > 0) {
            throwCooldown--;
        }

        if (restockCooldown > 0) {
            restockCooldown--;
        }

        // ---------- THROW SEQUENCE ----------

        if (pendingThrow && throwStage == 1) {

            if (lookDownEnabled && shouldLookDown) {

                originalPitch = player.getPitch();
                pitchSaved = true;

                float targetPitch = Math.max(
                        0.0f,
                        Math.min(90.0f, (float) lookDownDegrees)
                );

                player.setPitch(targetPitch);
            }

            shouldLookDown = false;

            throwDelayCounter = 0;
            throwStage = 2;
        }

        else if (pendingThrow && throwStage == 2) {

            // Keep looking down while waiting for the throw.
            if (lookDownEnabled && pitchSaved) {
                player.setPitch(Math.max(
                        0.0f,
                        Math.min(90.0f, (float) lookDownDegrees)
                ));
            }

            if (throwDelayCounter < throwDelayTicks) {
                throwDelayCounter++;

            } else {

                // Set the angle again immediately before throwing.
                if (lookDownEnabled && pitchSaved) {
                    player.setPitch(Math.max(
                            0.0f,
                            Math.min(90.0f, (float) lookDownDegrees)
                    ));
                }

                client.interactionManager.interactItem(
                        player,
                        Hand.MAIN_HAND
                );

                throwsRemaining--;
                throwDelayCounter = 0;

                if (throwsRemaining > 0) {

                    int nextSlot = findHealingSplashInHotbarExcept(
                            player,
                            lastPotionSlot
                    );

                    if (nextSlot >= 0) {
                        lastPotionSlot = nextSlot;
                        switchDelayCounter = 0;
                        throwStage = 3;

                    } else {
                        throwsRemaining = 0;
                        throwStage = 4;
                    }

                } else {
                    throwStage = 4;
                }
            }
        }

        else if (pendingThrow && throwStage == 3) {

            if (switchDelayCounter < switchDelayTicks) {
                switchDelayCounter++;

            } else {

                player.getInventory().selectedSlot = lastPotionSlot;

                switchDelayCounter = 0;
                throwDelayCounter = 0;

                throwStage = 2;
            }
        }

        else if (pendingThrow && throwStage == 4) {
            finishThrowSequence(player);
        }

        // ---------- Auto Pot ----------

        if (autoPotToggleMode && autoPotOn) {
            handleAutoPot(client, player);
        }

        // ---------- Restock ----------

        if (restockOn) {
            handleRestock(client, player);
        }
    }

    // ---------- Finish Throw Sequence ----------

    private void finishThrowSequence(ClientPlayerEntity player) {

        // Return to original hotbar slot if enabled.
        if (switchBack && pendingPreviousSlot >= 0) {
            player.getInventory().selectedSlot = pendingPreviousSlot;
        }

        // Restore original camera angle.
        if (pitchSaved) {
            player.setPitch(originalPitch);
        }

        pendingThrow = false;
        throwStage = 0;

        throwsRemaining = 0;
        lastPotionSlot = -1;
        pendingPreviousSlot = -1;

        switchDelayCounter = 0;
        throwDelayCounter = 0;

        shouldLookDown = false;
        pitchSaved = false;
        originalPitch = 0.0f;
    }

    // ---------- Auto Pot ----------

    private void handleAutoPot(
            MinecraftClient client,
            ClientPlayerEntity player
    ) {
        if (player.getHealth() > healBelow) {
            return;
        }

        throwPot(client, player, false);
    }

    private void throwPot(
            MinecraftClient client,
            ClientPlayerEntity player,
            boolean manual
    ) {
        if (client.currentScreen != null || pendingThrow) {
            return;
        }

        if (throwCooldown > 0) {
            return;
        }

        if (player.getHealth() > healBelow) {

            if (manual) {
                player.sendMessage(
                        Text.literal("Health is above the selected heal threshold"),
                        true
                );
            }

            return;
        }

        int slot = findHealingSplashInHotbar(player);

        if (slot == -1) {

            if (manual) {
                player.sendMessage(
                        Text.literal("No healing splash potion in hotbar"),
                        true
                );
            }

            return;
        }

        // Save original slot.
        pendingPreviousSlot = player.getInventory().selectedSlot;

        // Select potion first.
        lastPotionSlot = slot;
        player.getInventory().selectedSlot = slot;

        throwsRemaining = potionsPerPress;

        pendingThrow = true;

        shouldLookDown = true;
        pitchSaved = false;
        originalPitch = 0.0f;

        switchDelayCounter = 0;
        throwDelayCounter = 0;

        throwStage = 1;

        throwCooldown = throwCooldownTicks;
    }

    // ---------- Find Healing Potions ----------

    private static int findHealingSplashInHotbar(
            ClientPlayerEntity player
    ) {
        for (int i = 0; i < 9; i++) {

            if (isHealingSplash(player.getInventory().getStack(i))) {
                return i;
            }
        }

        return -1;
    }

    private static int findHealingSplashInHotbarExcept(
            ClientPlayerEntity player,
            int excludedSlot
    ) {
        for (int i = 0; i < 9; i++) {

            if (i != excludedSlot &&
                    isHealingSplash(player.getInventory().getStack(i))) {

                return i;
            }
        }

        return -1;
    }

    // ---------- Potion Detection ----------

    private static boolean isHealingSplash(ItemStack stack) {

        if (stack.isEmpty() || !stack.isOf(Items.SPLASH_POTION)) {
            return false;
        }

        PotionContentsComponent contents =
                stack.get(DataComponentTypes.POTION_CONTENTS);

        if (contents == null) {
            return false;
        }

        for (StatusEffectInstance effect : contents.getEffects()) {

            if (effect.getEffectType().equals(StatusEffects.INSTANT_HEALTH)) {
                return true;
            }
        }

        return false;
    }

    // ---------- Potion Restock ----------

    private void handleRestock(
            MinecraftClient client,
            ClientPlayerEntity player
    ) {
        if (!(client.currentScreen instanceof InventoryScreen)) {
            return;
        }

        if (!(player.currentScreenHandler instanceof PlayerScreenHandler handler)) {
            return;
        }

        if (restockCooldown > 0) {
            return;
        }

        int emptyHotbar = -1;

        for (int i = 0; i < 9; i++) {

            if (player.getInventory().getStack(i).isEmpty()) {
                emptyHotbar = i;
                break;
            }
        }

        if (emptyHotbar == -1) {
            return;
        }

        for (int s = 9; s < 36; s++) {

            if (isHealingSplash(handler.getSlot(s).getStack())) {

                client.interactionManager.clickSlot(
                        handler.syncId,
                        s,
                        emptyHotbar,
                        SlotActionType.SWAP,
                        player
                );

                restockCooldown = restockDelayTicks;
                return;
            }
        }
    }

    // ---------- Config ----------

    private static Path configPath() {
        return FabricLoader.getInstance()
                .getConfigDir()
                .resolve("trsgokuautopot.properties");
    }

    static void loadConfig() {
        try {
            Path p = configPath();

            if (!Files.exists(p)) {
                return;
            }

            Properties props = new Properties();

            try (var in = Files.newInputStream(p)) {
                props.load(in);
            }

            healBelow = Math.max(
                    2f,
                    Math.min(
                            20f,
                            Float.parseFloat(
                                    props.getProperty("healBelow", "10")
                            )
                    )
            );

            potionsPerPress = Math.max(
                    1,
                    Math.min(
                            5,
                            Integer.parseInt(
                                    props.getProperty("potionsPerPress", "2")
                            )
                    )
            );

            throwCooldownTicks = Math.max(
                    2,
                    Math.min(
                            40,
                            Integer.parseInt(
                                    props.getProperty("throwCooldownTicks", "10")
                            )
                    )
            );

            restockDelayTicks = Math.max(
                    1,
                    Math.min(
                            20,
                            Integer.parseInt(
                                    props.getProperty("restockDelayTicks", "3")
                            )
                    )
            );

            switchDelayTicks = Math.max(
                    0,
                    Math.min(
                            10,
                            Integer.parseInt(
                                    props.getProperty("switchDelayTicks", "1")
                            )
                    )
            );

            throwDelayTicks = Math.max(
                    0,
                    Math.min(
                            10,
                            Integer.parseInt(
                                    props.getProperty("throwDelayTicks", "1")
                            )
                    )
            );

            lookDownDegrees = Math.max(
                    0,
                    Math.min(
                            90,
                            Integer.parseInt(
                                    props.getProperty("lookDownDegrees", "90")
                            )
                    )
            );

            autoPotToggleMode = Boolean.parseBoolean(
                    props.getProperty("autoPotToggleMode", "false")
            );

            lookDownEnabled = Boolean.parseBoolean(
                    props.getProperty("lookDownEnabled", "false")
            );

            switchBack = Boolean.parseBoolean(
                    props.getProperty("switchBack", "false")
            );

            autoPotKeyCode = Integer.parseInt(
                    props.getProperty(
                            "autoPotKeyCode",
                            Integer.toString(GLFW.GLFW_KEY_R)
                    )
            );

            restockKeyCode = Integer.parseInt(
                    props.getProperty(
                            "restockKeyCode",
                            Integer.toString(GLFW.GLFW_KEY_H)
                    )
            );

            guiKeyCode = Integer.parseInt(
                    props.getProperty(
                            "guiKeyCode",
                            Integer.toString(GLFW.GLFW_KEY_RIGHT_SHIFT)
                    )
            );

        } catch (Exception ignored) {
            // Keep defaults if config is missing or invalid.
        }
    }

    static void saveConfig() {
        try {
            Properties props = new Properties();

            props.setProperty("healBelow", Float.toString(healBelow));
            props.setProperty("potionsPerPress", Integer.toString(potionsPerPress));
            props.setProperty("throwCooldownTicks", Integer.toString(throwCooldownTicks));
            props.setProperty("restockDelayTicks", Integer.toString(restockDelayTicks));
            props.setProperty("switchDelayTicks", Integer.toString(switchDelayTicks));
            props.setProperty("throwDelayTicks", Integer.toString(throwDelayTicks));
            props.setProperty("lookDownDegrees", Integer.toString(lookDownDegrees));

            props.setProperty("autoPotToggleMode", Boolean.toString(autoPotToggleMode));
            props.setProperty("lookDownEnabled", Boolean.toString(lookDownEnabled));
            props.setProperty("switchBack", Boolean.toString(switchBack));

            props.setProperty("autoPotKeyCode", Integer.toString(autoPotKeyCode));
            props.setProperty("restockKeyCode", Integer.toString(restockKeyCode));
            props.setProperty("guiKeyCode", Integer.toString(guiKeyCode));

            try (var out = Files.newOutputStream(configPath())) {
                props.store(out, "Auto Pot & Restock");
            }

        } catch (Exception ignored) {
        }
    }
}
