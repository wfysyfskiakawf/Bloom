package dev.bloom;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class BloodScreen extends Screen {
    private final Screen parent; private static final int W=270,H=20,STEP=24;
    public BloodScreen(Screen parent){super(Component.literal("5s blood open (-3 score here)"));this.parent=parent;}
    @Override protected void init(){
        int x=width/2-W/2,y=Math.max(4,height/2-2*STEP);
        addRenderableWidget(Button.builder(ConfigScreen.onOff("MelonESP",MelonEsp.enabled),b->{
            MelonEsp.enabled=!MelonEsp.enabled;
            b.setMessage(ConfigScreen.onOff("MelonESP",MelonEsp.enabled));
        }).bounds(x,y,W,H).build());
        addRenderableWidget(Button.builder(ConfigScreen.onOff("DeathTick Timer",Settings.deathTickEnabled),b->{Settings.deathTickEnabled=!Settings.deathTickEnabled;Settings.saveConfig();b.setMessage(ConfigScreen.onOff("DeathTick Timer",Settings.deathTickEnabled));}).bounds(x,y+=STEP,W,H).build());
        addRenderableWidget(Button.builder(Component.literal("DeathTick HUD settings..."),b->minecraft.gui.setScreen(new HudScreen(this))).bounds(x,y+=STEP,W,H).build());
        addRenderableWidget(Button.builder(Component.literal("Back"),b->minecraft.gui.setScreen(parent)).bounds(x,y+=STEP,W,H).build());
    }
    @Override public void onClose(){minecraft.gui.setScreen(parent);}
}
