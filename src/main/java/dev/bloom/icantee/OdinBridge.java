package dev.bloom.icantee;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class OdinBridge {
    private OdinBridge() {}

    private static long lastTry;
    private static Object listener;
    private static Method getLeapTeammates;
    private static Method getName;

    private static void init() {
        if (listener != null && getLeapTeammates != null && getName != null) return;
        long now = System.currentTimeMillis();
        if (now - lastTry < 5000) return;
        lastTry = now;
        try {
            Class<?> c = Class.forName("com.odtheking.odin.utils.skyblock.dungeon.DungeonListener");
            listener = c.getField("INSTANCE").get(null);
            getLeapTeammates = c.getMethod("getLeapTeammates");
            getName = Class.forName("com.odtheking.odin.utils.skyblock.dungeon.DungeonPlayer").getMethod("getName");
        } catch (Throwable t) {
            listener = null;
            getLeapTeammates = null;
        }
    }

    public static boolean available() {
        init();
        return listener != null && getLeapTeammates != null && getName != null;
    }

    public static int indexOf(String name) {
        List<String> order = leapOrder();
        if (order == null || name == null) return -1;
        for (int k = 0; k < order.size() && k < 4; k++) if (order.get(k).trim().equalsIgnoreCase(name.trim())) return k;
        return -1;
    }

    public static List<String> leapOrder() {
        init();
        if (!available()) return null;
        try {
            Object list = getLeapTeammates.invoke(listener);
            List<String> out = new ArrayList<>();
            for (Object o : (Iterable<?>) list) out.add(String.valueOf(getName.invoke(o)));
            return out;
        } catch (Throwable t) {
            return null;
        }
    }
}
