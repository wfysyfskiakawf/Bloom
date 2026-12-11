package dev.bloom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Settings {
 private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
 private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("Bloom");
 private static final Path CONFIG = DIR.resolve("config.json"), DATA = DIR.resolve("data.json");
 public static volatile boolean enabled=false, rightEnabled=false;
 public static volatile int min=16,max=20,rightMin=16,rightMax=20;
 public static volatile boolean clickInScreens=false,keepFocus=true,deathTickEnabled=true;
 public static volatile int deathTickX=120,deathTickY=10,deathTickScale=100;
 public static volatile boolean hideChatEnabled=true,hideEmptyLines=true,hideLootLines=true,hideKillCombo=true,hideDamageLines=true,hideBossTalk=true,hideDungeonProgress=true,hideMiscSpam=true;
 public static final List<String> items=new ArrayList<>(), rightItems=new ArrayList<>();
 private Settings() {}
 public static void load() {
  try {
   if(Files.exists(CONFIG)){ JsonObject o=GSON.fromJson(Files.readString(CONFIG),JsonObject.class); if(o!=null){
    if(o.has("enabled"))enabled=o.get("enabled").getAsBoolean(); if(o.has("min"))min=clamp(o.get("min").getAsInt()); if(o.has("max"))max=clamp(o.get("max").getAsInt());
    if(o.has("rightEnabled"))rightEnabled=o.get("rightEnabled").getAsBoolean(); if(o.has("rightMin"))rightMin=clamp(o.get("rightMin").getAsInt()); if(o.has("rightMax"))rightMax=clamp(o.get("rightMax").getAsInt());
    if(o.has("clickInScreens"))clickInScreens=o.get("clickInScreens").getAsBoolean(); if(o.has("keepFocus"))keepFocus=o.get("keepFocus").getAsBoolean();
    if(o.has("deathTickEnabled"))deathTickEnabled=o.get("deathTickEnabled").getAsBoolean(); if(o.has("deathTickX"))deathTickX=o.get("deathTickX").getAsInt(); if(o.has("deathTickY"))deathTickY=o.get("deathTickY").getAsInt(); if(o.has("deathTickScale"))deathTickScale=Math.max(50,Math.min(300,o.get("deathTickScale").getAsInt()));
    if(o.has("hideChatEnabled"))hideChatEnabled=o.get("hideChatEnabled").getAsBoolean(); if(o.has("hideEmptyLines"))hideEmptyLines=o.get("hideEmptyLines").getAsBoolean(); if(o.has("hideLootLines"))hideLootLines=o.get("hideLootLines").getAsBoolean(); if(o.has("hideKillCombo"))hideKillCombo=o.get("hideKillCombo").getAsBoolean(); if(o.has("hideDamageLines"))hideDamageLines=o.get("hideDamageLines").getAsBoolean(); if(o.has("hideBossTalk"))hideBossTalk=o.get("hideBossTalk").getAsBoolean(); if(o.has("hideDungeonProgress"))hideDungeonProgress=o.get("hideDungeonProgress").getAsBoolean(); if(o.has("hideMiscSpam"))hideMiscSpam=o.get("hideMiscSpam").getAsBoolean();
   }}
   if(Files.exists(DATA)){ JsonObject o=GSON.fromJson(Files.readString(DATA),JsonObject.class); items.clear();rightItems.clear(); if(o!=null){ readItems(o,"items",items);readItems(o,"rightItems",rightItems); } }
  } catch(Exception e){BloomClient.LOGGER.error("Failed to load settings",e);}
 }
 private static void readItems(JsonObject o,String key,List<String> into){ if(o.has(key))for(JsonElement e:o.getAsJsonArray(key))into.add(e.getAsString()); }
 public static synchronized void saveConfig(){ JsonObject o=new JsonObject(); o.addProperty("enabled",enabled);o.addProperty("min",min);o.addProperty("max",max);o.addProperty("rightEnabled",rightEnabled);o.addProperty("rightMin",rightMin);o.addProperty("rightMax",rightMax);o.addProperty("clickInScreens",clickInScreens);o.addProperty("keepFocus",keepFocus);o.addProperty("deathTickEnabled",deathTickEnabled);o.addProperty("deathTickX",deathTickX);o.addProperty("deathTickY",deathTickY);o.addProperty("deathTickScale",deathTickScale);o.addProperty("hideChatEnabled",hideChatEnabled);o.addProperty("hideEmptyLines",hideEmptyLines);o.addProperty("hideLootLines",hideLootLines);o.addProperty("hideKillCombo",hideKillCombo);o.addProperty("hideDamageLines",hideDamageLines);o.addProperty("hideBossTalk",hideBossTalk);o.addProperty("hideDungeonProgress",hideDungeonProgress);o.addProperty("hideMiscSpam",hideMiscSpam);write(CONFIG,o); }
 public static synchronized void saveData(){ JsonObject o=new JsonObject();JsonArray a=new JsonArray(),r=new JsonArray();for(String s:items)a.add(s);for(String s:rightItems)r.add(s);o.add("items",a);o.add("rightItems",r);write(DATA,o); }
 private static void write(Path p,JsonObject o){try{Files.createDirectories(DIR);Files.writeString(p,GSON.toJson(o));}catch(IOException e){BloomClient.LOGGER.error("Failed to save "+p,e);}}
 public static int clamp(int v){return Math.max(1,Math.min(20,v));}
}
