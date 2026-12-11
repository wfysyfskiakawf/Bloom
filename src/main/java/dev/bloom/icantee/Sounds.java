package dev.bloom.icantee;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.Map;

public final class Sounds {
    private Sounds() {}

    public static final String[] IDS = {"none", "alert1", "alert2", "alert3", "alert4", "trumpet"};
    public static final String[] LABELS = {"Off", "Sound 1 (1.mp3)", "Sound 2 (2.mp3)", "Sound 3 (3.mp3)", "Sound 4 (4.mp3)", "Trumpet (original)"};

    private static final Map<String, SoundEvent> EVENTS = new HashMap<>();

    public static int indexOf(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return 0;
    }

    public static void play(IcanteeConfig.Cat cat) {
        if (cat.sound == null || "none".equals(cat.sound) || indexOf(cat.sound) == 0) return;
        Minecraft mc = Minecraft.getInstance();
        SoundEvent event = EVENTS.computeIfAbsent(cat.sound, id -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(Icantee.MOD_ID, id)));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(event, cat.pitch, cat.volume));
    }
}
