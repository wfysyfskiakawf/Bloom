package dev.bloom;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class MelonEsp {
    public static boolean enabled = false;

    public static volatile int rangeH = 64;
    public static volatile int rangeV = 64;

    private static final int BLOCKS_PER_TICK = 60_000;

    private static final int MAX_BOXES = 5000;

    private static final int FILL_ARGB = 0x66000000;

    private static final List<BlockPos> FOUND = new CopyOnWriteArrayList<>();

    private static List<BlockPos> pending = new ArrayList<>();
    private static BlockPos scanOrigin = null;
    private static int scanX = 0;

    private MelonEsp() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(MelonEsp::onTick);

        LevelRenderEvents.BEFORE_GIZMOS.register(ctx -> render());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
            dispatcher.register(ClientCommands.literal("melonesp")
                .executes(c -> {
                    enabled = !enabled;
                    if (!enabled) { FOUND.clear(); scanOrigin = null; }
                    msg("Melon ESP " + (enabled ? "enabled" : "disabled")
                        + " (range " + rangeH + " horizontal, " + rangeV + " vertical)");
                    return Command.SINGLE_SUCCESS;
                })
                .then(ClientCommands.literal("range")
                    .then(ClientCommands.argument("horizontal", IntegerArgumentType.integer(8, 256))
                        .then(ClientCommands.argument("vertical", IntegerArgumentType.integer(8, 256))
                            .executes(c -> {
                                rangeH = IntegerArgumentType.getInteger(c, "horizontal");
                                rangeV = IntegerArgumentType.getInteger(c, "vertical");
                                scanOrigin = null;
                                msg("Melon ESP range: " + rangeH + " horizontal, " + rangeV + " vertical");
                                return Command.SINGLE_SUCCESS;
                            }))))));
    }

    private static void msg(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal(text));
    }

    private static void onTick(Minecraft mc) {
        if (!enabled || mc.level == null || mc.player == null) return;

        if (scanOrigin == null) {
            scanOrigin = mc.player.blockPosition();
            scanX = -rangeH;
            pending = new ArrayList<>();
        }

        int sliceSize = (2 * rangeV + 1) * (2 * rangeH + 1);
        int slices = Math.max(1, BLOCKS_PER_TICK / sliceSize);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int n = 0; n < slices && scanX <= rangeH; n++, scanX++) {
            int x = scanOrigin.getX() + scanX;
            for (int y = scanOrigin.getY() - rangeV; y <= scanOrigin.getY() + rangeV; y++) {
                for (int z = scanOrigin.getZ() - rangeH; z <= scanOrigin.getZ() + rangeH; z++) {
                    pos.set(x, y, z);
                    if (mc.level.getBlockState(pos).is(Blocks.MELON) && pending.size() < MAX_BOXES) {
                        pending.add(pos.immutable());
                    }
                }
            }
        }

        if (scanX > rangeH) {
            FOUND.clear();
            FOUND.addAll(pending);
            scanOrigin = null;
        }
    }

    private static void render() {
        if (!enabled || FOUND.isEmpty()) return;

        GizmoStyle style = GizmoStyle.fill(FILL_ARGB);
        for (BlockPos p : FOUND) {
            AABB box = new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + 1.0, p.getY() + 1.0, p.getZ() + 1.0);
            Gizmos.cuboid(box, style).setAlwaysOnTop();
        }
    }
}
