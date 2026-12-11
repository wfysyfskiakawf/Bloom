package dev.bloom;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.HashMap;
import java.util.Map;

public final class LeapOrderScreen extends Screen {
 private final Screen parent;
 private final Map<String,EditBox> fields=new HashMap<>();
 private Button toggle;
 private static final String[] CLASSES={"arch","bers","heal","mage","tank"};
 public LeapOrderScreen(Screen parent){super(Component.literal("LeapOrder settings"));this.parent=parent;}
 @Override protected void init(){
  int w=250,x=width/2-w/2,y=Math.max(10,height/2-105);
  toggle=Button.builder(label(),b->{LeapOrderClient.setEnabledFromGui(!LeapOrderClient.isEnabled());b.setMessage(label());}).bounds(x,y,w,20).build();addRenderableWidget(toggle);
  Map<String,String> configured=LeapOrderClient.getConfiguredNames();
  for(int i=0;i<CLASSES.length;i++){
   String cls=CLASSES[i];int rowY=y+28+i*27;
   addRenderableWidget(Button.builder(Component.literal(cls.toUpperCase()),b->{}).bounds(x,rowY,62,20).build()).active=false;
   EditBox box=new EditBox(font,x+68,rowY,w-68,20,Component.literal(cls+" player name"));box.setMaxLength(16);box.setValue(configured.getOrDefault(cls,""));box.setHint(Component.literal("Optional player name"));fields.put(cls,box);addRenderableWidget(box);
  }
  addRenderableWidget(Button.builder(Component.literal("Save names"),b->saveNames()).bounds(x,y+28+CLASSES.length*27,w/2-2,20).build());
  addRenderableWidget(Button.builder(Component.literal("Clear names"),b->{for(EditBox box:fields.values())box.setValue("");saveNames();}).bounds(x+w/2+2,y+28+CLASSES.length*27,w/2-2,20).build());
  addRenderableWidget(Button.builder(Component.literal("Back"),b->{saveNames();minecraft.gui.setScreen(parent);}).bounds(x,y+28+CLASSES.length*27+25,w,20).build());
 }
 private Component label(){return Component.literal("LeapOrder: "+(LeapOrderClient.isEnabled()?"\u00a7aON":"\u00a7cOFF"));}
 private void saveNames(){Map<String,String> names=new HashMap<>();for(String cls:CLASSES)names.put(cls,fields.get(cls).getValue().strip());LeapOrderClient.setConfiguredNames(names);}
 @Override public void onClose(){saveNames();minecraft.gui.setScreen(parent);}
}
