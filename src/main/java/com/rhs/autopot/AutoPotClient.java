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
                    player.getInventory().selectedSlot = nextSlot;
                } else {
                    throwsRemaining = 0;
                    throwStage = 2;
                }
            } else {
                throwStage = 2;
            }
        } else if (pendingThrow && throwStage == 2) {
            // Restore the previous hotbar slot only after all use actions.
            player.getInventory().selectedSlot = pendingPreviousSlot;
            pendingThrow = false;
            throwStage = 0;
            // Restore the exact camera pitch immediately after the final throw.
            player.setPitch(savedPitch);
        }

        if (autoPotToggleMode && autoPotOn) handleAutoPot(client, player);
        if (restockOn) handleRestock(client, player);
    }

    // ---------- Auto Pot ----------
    private void handleAutoPot(MinecraftClient client, ClientPlayerEntity player) {
        // The selected threshold is the maximum health at which a throw is allowed.
        if (player.getHealth() > healBelow) return;
        throwPot(client, player, false);
    }

    // Looks down, throws one healing splash potion from the hotbar, then restores the view.
    private void throwPot(MinecraftClient client, ClientPlayerEntity player, boolean manual) {
        if (client.currentScreen != null || pendingThrow) return;
        if (throwCooldown > 0) return;
        if (player.getHealth() > healBelow) {
            if (manual) player.sendMessage(Text.literal("Health is above the selected heal threshold"), true);
            return;
        }

        int slot = findHealingSplashInHotbar(player);
        if (slot == -1) {
            if (manual) player.sendMessage(Text.literal("No healing splash potion in hotbar"), true);
            return;
        }

        // Both manual R presses and automatic health mode use the same instant sequence:
        // save the current view, aim straight down, then send the potion-use action.
        pendingPreviousSlot = player.getInventory().selectedSlot;
        lastPotionSlot = slot;
        throwsRemaining = potionsPerPress;
        player.getInventory().selectedSlot = slot;
        savedPitch = player.getPitch();
        player.setPitch(90.0f);
        pendingThrow = true;
        throwStage = 1;
        throwCooldown = throwCooldownTicks;
    }

    private static int findHealingSplashInHotbar(ClientPlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            if (isHealingSplash(player.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private static int findHealingSplashInHotbarExcept(ClientPlayerEntity player, int excludedSlot) {
        for (int i = 0; i < 9; i++) {
            if (i != excludedSlot && isHealingSplash(player.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private static boolean isHealingSplash(ItemStack stack) {
        if (stack.isEmpty() || !stack.isOf(Items.SPLASH_POTION)) return false;
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance effect : contents.getEffects()) {
            if (effect.getEffectType().equals(StatusEffects.INSTANT_HEALTH)) return true;
        }
        return false;
    }

    // ---------- Potion Restock ----------
    private void handleRestock(MinecraftClient client, ClientPlayerEntity player) {
        // only while your own inventory screen is open
        if (!(client.currentScreen instanceof InventoryScreen)) return;
        if (!(player.currentScreenHandler instanceof PlayerScreenHandler handler)) return;
        if (restockCooldown > 0) return;

        int emptyHotbar = -1;
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getStack(i).isEmpty()) { emptyHotbar = i; break; }
        }
        if (emptyHotbar == -1) return;

        // main inventory slots in PlayerScreenHandler are 9..35
        for (int s = 9; s < 36; s++) {
            if (isHealingSplash(handler.getSlot(s).getStack())) {
                client.interactionManager.clickSlot(handler.syncId, s, emptyHotbar, SlotActionType.SWAP, player);
                restockCooldown = restockDelayTicks;
                return;
            }
        }
    }

    // ---------- Config ----------
    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("trsgokuautopot.properties");
    }

    static void loadConfig() {
        try {
            Path p = configPath();
            if (!Files.exists(p)) return;
            Properties props = new Properties();
            try (var in = Files.newInputStream(p)) { props.load(in); }
            healBelow = Math.max(2f, Math.min(20f, Float.parseFloat(props.getProperty("healBelow", "10"))));
            potionsPerPress = Math.max(1, Math.min(5, Integer.parseInt(props.getProperty("potionsPerPress", "2"))));
            throwCooldownTicks = Math.max(2, Math.min(40, Integer.parseInt(props.getProperty("throwCooldownTicks", "10"))));
            restockDelayTicks = Math.max(1, Math.min(20, Integer.parseInt(props.getProperty("restockDelayTicks", "3"))));
            switchDelayTicks = Math.max(0, Math.min(10, Integer.parseInt(props.getProperty("switchDelayTicks", "1"))));
            lookHoldTicks = Math.max(0, Math.min(10, Integer.parseInt(props.getProperty("lookHoldTicks", "0"))));
            autoPotToggleMode = Boolean.parseBoolean(props.getProperty("autoPotToggleMode", "false"));
            autoPotKeyCode = Integer.parseInt(props.getProperty("autoPotKeyCode", Integer.toString(GLFW.GLFW_KEY_R)));
            restockKeyCode = Integer.parseInt(props.getProperty("restockKeyCode", Integer.toString(GLFW.GLFW_KEY_H)));
            guiKeyCode = Integer.parseInt(props.getProperty("guiKeyCode", Integer.toString(GLFW.GLFW_KEY_RIGHT_SHIFT)));
        } catch (Exception ignored) {
            // bad or missing config: keep defaults
        }
    }
