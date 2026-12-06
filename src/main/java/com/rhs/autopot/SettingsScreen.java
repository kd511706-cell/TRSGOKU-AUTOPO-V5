
package com.rhs.autopot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class SettingsScreen extends Screen {

    private String listening = null;

    public SettingsScreen() {
        super(Text.literal("TRSGOKU Auto Pot"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 105;
        int y = Math.max(10, height / 2 - 190);

        // Mode
        addDrawableChild(ButtonWidget.builder(
                modeText(),
                b -> {
                    AutoPotClient.autoPotToggleMode = !AutoPotClient.autoPotToggleMode;
                    b.setMessage(modeText());
                }
        ).dimensions(x, y, 210, 20).build());

        // Auto heal
        addDrawableChild(ButtonWidget.builder(
                toggleText("Auto heal", AutoPotClient.autoPotOn),
                b -> {
                    AutoPotClient.autoPotOn = !AutoPotClient.autoPotOn;
                    b.setMessage(toggleText("Auto heal", AutoPotClient.autoPotOn));
                }
        ).dimensions(x, y + 23, 210, 20).build());

        // Potion restock
        addDrawableChild(ButtonWidget.builder(
                toggleText("Potion restock", AutoPotClient.restockOn),
                b -> {
                    AutoPotClient.restockOn = !AutoPotClient.restockOn;
                    b.setMessage(toggleText("Potion restock", AutoPotClient.restockOn));
                }
        ).dimensions(x, y + 46, 210, 20).build());

        // Look Down toggle
        addDrawableChild(ButtonWidget.builder(
                toggleText("Look Down", AutoPotClient.lookDownEnabled),
                b -> {
                    AutoPotClient.lookDownEnabled = !AutoPotClient.lookDownEnabled;
                    b.setMessage(toggleText("Look Down", AutoPotClient.lookDownEnabled));
                }
        ).dimensions(x, y + 69, 210, 20).build());

        // Look Down Degrees
        addDrawableChild(new SliderWidget(
                x, y + 92, 210, 20,
                degreesText(AutoPotClient.lookDownDegrees),
                AutoPotClient.lookDownDegrees / 90.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(degreesText((int) Math.round(value * 90)));
            }

            @Override
            protected void applyValue() {
                AutoPotClient.lookDownDegrees =
                        (int) Math.round(value * 90);
            }
        });

        // Look Down Duration: 0.0–1.0 seconds
        addDrawableChild(new SliderWidget(
                x, y + 115, 210, 20,
                durationText(AutoPotClient.lookDownDurationTenths),
                AutoPotClient.lookDownDurationTenths / 10.0
        ) {
            @Override
            protected void updateMessage() {
                int duration = (int) Math.round(value * 10);
                setMessage(durationText(duration));
            }

            @Override
            protected void applyValue() {
                AutoPotClient.lookDownDurationTenths =
                        (int) Math.round(value * 10);
            }
        });

        // Switch Back
        addDrawableChild(ButtonWidget.builder(
                toggleText("Switch Back", AutoPotClient.switchBack),
                b -> {
                    AutoPotClient.switchBack = !AutoPotClient.switchBack;
                    b.setMessage(toggleText("Switch Back", AutoPotClient.switchBack));
                }
        ).dimensions(x, y + 138, 210, 20).build());

        // Heal threshold
        addDrawableChild(new SliderWidget(
                x, y + 161, 210, 20,
                healText(AutoPotClient.healBelow),
                (AutoPotClient.healBelow - 2f) / 18f
        ) {
            @Override
            protected void updateMessage() {
                setMessage(healText(2f + Math.round(value * 18f)));
            }

            @Override
            protected void applyValue() {
                AutoPotClient.healBelow = 2f + Math.round(value * 18f);
            }
        });

        // Potions per press
        addDrawableChild(new SliderWidget(
                x, y + 184, 210, 20,
                potionCountText(AutoPotClient.potionsPerPress),
                (AutoPotClient.potionsPerPress - 1) / 4.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(potionCountText(1 + (int) Math.round(value * 4)));
            }

            @Override
            protected void applyValue() {
                AutoPotClient.potionsPerPress =
                        1 + (int) Math.round(value * 4);
            }
        });

        // Throw cooldown
        addDrawableChild(new SliderWidget(
                x, y + 207, 210, 20,
                throwCooldownText(AutoPotClient.throwCooldownTicks),
                (AutoPotClient.throwCooldownTicks - 2) / 38.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(throwCooldownText(2 + (int) Math.round(value * 38)));
            }

            @Override
            protected void applyValue() {
                AutoPotClient.throwCooldownTicks =
                        2 + (int) Math.round(value * 38);
            }
        });

        // Switch delay
        addDrawableChild(new SliderWidget(
                x, y + 230, 210, 20,
                switchDelayText(AutoPotClient.switchDelayTicks),
                AutoPotClient.switchDelayTicks / 10.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(switchDelayText((int) Math.round(value * 10)));
            }

            @Override
            protected void applyValue() {
                AutoPotClient.switchDelayTicks =
                        (int) Math.round(value * 10);
            }
        });

        // Throw delay
        addDrawableChild(new SliderWidget(
                x, y + 253, 210, 20,
                throwDelayText(AutoPotClient.throwDelayTicks),
                AutoPotClient.throwDelayTicks / 10.0
        ) {
            @Override
            protected void updateMessage() {
                setMessage(throwDelayText((int) Math.round(value * 10)));
            }

            @Override
            protected void applyValue() {
                AutoPotClient.throwDelayTicks =
                        (int) Math.round(value * 10);
            }
        });

        // Keybinds
        addDrawableChild(keyButton(
                "Auto Pot key", "auto",
                AutoPotClient.autoPotKeyCode, x, y + 278
        ));

        addDrawableChild(keyButton(
                "Restock key", "restock",
                AutoPotClient.restockKeyCode, x, y + 301
        ));

        addDrawableChild(keyButton(
                "GUI key", "gui",
                AutoPotClient.guiKeyCode, x, y + 324
        ));

        // Done
        addDrawableChild(ButtonWidget.builder(
                Text.literal("Done"),
                b -> close()
        ).dimensions(x, y + 349, 210, 20).build());
    }

    private ButtonWidget keyButton(
            String label, String which, int code, int x, int y
    ) {
        return ButtonWidget.builder(
                keyText(label, which, code),
                b -> {
                    listening = which;
                    b.setMessage(Text.literal(label + ": press a key..."));
                }
        ).dimensions(x, y, 210, 20).build();
    }

    private Text keyText(String label, String which, int code) {
        String keyName = GLFW.glfwGetKeyName(code, 0);

        return Text.literal(
                label + ": " +
                (which.equals(listening)
                        ? "press a key..."
                        : keyName == null
                        ? "Key " + code
                        : keyName.toUpperCase())
        );
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (listening != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                listening = null;
                clearAndInit();
                return true;
            }

            if (listening.equals("auto")) {
                AutoPotClient.autoPotKeyCode = keyCode;
            } else if (listening.equals("restock")) {
                AutoPotClient.restockKeyCode = keyCode;
            } else {
                AutoPotClient.guiKeyCode = keyCode;
            }

            listening = null;
            AutoPotClient.saveConfig();
            clearAndInit();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        AutoPotClient.saveConfig();
        super.close();
    }

    private static Text modeText() {
        return Text.literal(
                "Mode: " +
                (AutoPotClient.autoPotToggleMode
                        ? "Auto heal toggle"
                        : "Manual throw")
        );
    }

    private static Text toggleText(String name, boolean enabled) {
        return Text.literal(name + ": " + (enabled ? "ON" : "OFF"));
    }

    private static Text degreesText(int value) {
        return Text.literal("Look Down Degrees: " + value + "°");
    }

    private static Text durationText(int tenths) {
        return Text.literal(
                "Look Down Duration: " +
                String.format(java.util.Locale.ROOT, "%.1f", tenths / 10.0)
                + " seconds"
        );
    }

    private static Text healText(float value) {
        return Text.literal(
                "Allow throw at: " + (value / 2f) + " hearts or below"
        );
    }

    private static Text potionCountText(int value) {
        return Text.literal("Potions per press (1-5): " + value);
    }

    private static Text throwCooldownText(int value) {
        return Text.literal("Throw cooldown: " + value + " ticks");
    }

    private static Text switchDelayText(int value) {
        return Text.literal("Switch delay: " + value + " ticks");
    }

    private static Text throwDelayText(int value) {
        return Text.literal("Throw delay: " + value + " ticks");
    }

    @Override
    public void render(
            DrawContext context, int mouseX, int mouseY, float delta
    ) {
        context.fill(0, 0, width, height, 0x66000000);

        int x = width / 2 - 116;
        int y = Math.max(5, height / 2 - 202);

        context.fill(x, y, x + 232, y + 405, 0x88707070);
        context.drawBorder(x, y, 232, 405, 0x99FFFFFF);

        super.render(context, mouseX, mouseY, delta);

        context.drawCenteredTextWithShadow(
                textRenderer,
                title,
                width / 2,
                y - 12,
                0xFFFFFF
        );
    }

    @Override
    public void removed() {
        AutoPotClient.saveConfig();
    }
}
