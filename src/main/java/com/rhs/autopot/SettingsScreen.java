package com.rhs.autopot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class SettingsScreen extends Screen {
    private String listening = null;
    public SettingsScreen() { super(Text.literal("TRSGOKU Auto Pot")); }

    @Override protected void init() {
        int x = width / 2 - 105, y = Math.max(18, height / 2 - 145);
        addDrawableChild(ButtonWidget.builder(modeText(), b -> { AutoPotClient.autoPotToggleMode = !AutoPotClient.autoPotToggleMode; b.setMessage(modeText()); }).dimensions(x,y,210,20).build());
        addDrawableChild(ButtonWidget.builder(toggleText("Auto heal", AutoPotClient.autoPotOn), b -> { AutoPotClient.autoPotOn=!AutoPotClient.autoPotOn; b.setMessage(toggleText("Auto heal",AutoPotClient.autoPotOn)); }).dimensions(x,y+23,210,20).build());
        addDrawableChild(ButtonWidget.builder(toggleText("Potion restock", AutoPotClient.restockOn), b -> { AutoPotClient.restockOn=!AutoPotClient.restockOn; b.setMessage(toggleText("Potion restock",AutoPotClient.restockOn)); }).dimensions(x,y+46,210,20).build());
        addDrawableChild(new SliderWidget(x,y+72,210,20,healText(AutoPotClient.healBelow),(AutoPotClient.healBelow-2f)/18f){ protected void updateMessage(){setMessage(healText(2f+Math.round(value*18f)));} protected void applyValue(){AutoPotClient.healBelow=2f+Math.round(value*18f);} });
        addDrawableChild(new SliderWidget(x,y+95,210,20,potionCountText(AutoPotClient.potionsPerPress),(AutoPotClient.potionsPerPress-1)/4.0){ protected void updateMessage(){setMessage(potionCountText(1+(int)Math.round(value*4)));} protected void applyValue(){AutoPotClient.potionsPerPress=1+(int)Math.round(value*4);} });
        addDrawableChild(new SliderWidget(x,y+118,210,20,throwText(AutoPotClient.throwCooldownTicks),(AutoPotClient.throwCooldownTicks-2)/38.0){ protected void updateMessage(){setMessage(throwText(2+(int)Math.round(value*38)));} protected void applyValue(){AutoPotClient.throwCooldownTicks=2+(int)Math.round(value*38);} });
        addDrawableChild(new SliderWidget(x,y+141,210,20,holdText(AutoPotClient.lookHoldTicks),AutoPotClient.lookHoldTicks/10.0){ protected void updateMessage(){setMessage(holdText((int)Math.round(value*10)));} protected void applyValue(){AutoPotClient.lookHoldTicks=(int)Math.round(value*10);} });
        addDrawableChild(keyButton("Auto Pot key", "auto", AutoPotClient.autoPotKeyCode,x,y+166));
        addDrawableChild(keyButton("Restock key", "restock", AutoPotClient.restockKeyCode,x,y+189));
        addDrawableChild(keyButton("GUI key", "gui", AutoPotClient.guiKeyCode,x,y+212));
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"),b->close()).dimensions(x,y+237,210,20).build());
    }
    private ButtonWidget keyButton(String label,String which,int code,int x,int y){ return ButtonWidget.builder(keyText(label,which,code),b->{listening=which;b.setMessage(Text.literal(label+": press a key..."));}).dimensions(x,y,210,20).build(); }
    private Text keyText(String label,String which,int code){return Text.literal(label+": "+(which.equals(listening)?"press a key...":GLFW.glfwGetKeyName(code,0)==null?"Key "+code:GLFW.glfwGetKeyName(code,0).toUpperCase()));}
    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){
        if(listening!=null){ if(keyCode==GLFW.GLFW_KEY_ESCAPE){listening=null;clearAndInit();return true;} if(listening.equals("auto"))AutoPotClient.autoPotKeyCode=keyCode; else if(listening.equals("restock"))AutoPotClient.restockKeyCode=keyCode; else AutoPotClient.guiKeyCode=keyCode; listening=null; AutoPotClient.saveConfig(); clearAndInit(); return true; }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
    @Override
public void close() {
    AutoPotClient.saveConfig();
    super.close();
}
    private static Text modeText(){return Text.literal("Mode: "+(AutoPotClient.autoPotToggleMode?"Auto heal toggle":"Manual throw"));}
    private static Text toggleText(String n,boolean v){return Text.literal(n+": "+(v?"ON":"OFF"));}
    private static Text healText(float v){return Text.literal("Allow throw at: "+(v/2f)+" hearts or below");}
    private static Text potionCountText(int v){return Text.literal("Potions per press (1-5): "+v);}
    private static Text throwText(int v){return Text.literal("Throw cooldown: "+v+" ticks");}
    private static Text holdText(int v){return Text.literal("Look-down hold: "+v+" ticks");}
    @Override public void render(DrawContext context,int mouseX,int mouseY,float delta){
        // Dimmed, translucent overlay and ghosted panel.
        context.fill(0,0,width,height,0x66000000);
        int x=width/2-116,y=Math.max(10,height/2-167);
        context.fill(x,y,x+232,y+304,0x88707070);
        context.drawBorder(x,y,232,304,0x99FFFFFF);
        super.render(context,mouseX,mouseY,delta);
        context.drawCenteredTextWithShadow(textRenderer,title,width/2,y-12,0xFFFFFF);
    }
    @Override public void removed(){AutoPotClient.saveConfig();}
}
