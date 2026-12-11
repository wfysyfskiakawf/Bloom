package dev.bloom;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class LeverSound {
	private static LeverSoundConfig config;
	private static long lastPlayed = 0L;
	private static boolean openGuiNextTick = false;

	private LeverSound() {}

	public static LeverSoundConfig config() { return config; }

	public static void init() {
		config = LeverSoundConfig.load();
	}

	public static void openGui() { openGuiNextTick = true; }

	public static void clientTick(Minecraft mc) {
		if (openGuiNextTick) {
			openGuiNextTick = false;
			mc.gui.setScreen(new LeverSoundScreen(null));
		}
	}

	public static void onAttack(Minecraft mc) {
		try {
			if (config == null || !config.enabled) return;
			if (mc.player == null || mc.level == null || mc.gui.screen() != null) return;

			Vec3 eye = mc.player.getEyePosition();
			Vec3 end = eye.add(mc.player.getLookAngle().scale(config.range));
			BlockHitResult bhr = mc.level.clip(
				new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
			if (bhr.getType() != HitResult.Type.BLOCK) return;

			BlockPos pos = bhr.getBlockPos();
			if (mc.level.getBlockState(pos).getBlock() != Blocks.LEVER) return;

			HitResult game = mc.hitResult;
			if (game != null && game.getType() == HitResult.Type.ENTITY
				&& eye.distanceToSqr(game.getLocation()) < eye.distanceToSqr(bhr.getLocation())) return;

			onSecret(mc, pos);
		} catch (Throwable t) {
			BloomClient.LOGGER.warn("Lever Sound check failed", t);
		}
	}

	private static void onSecret(Minecraft mc, BlockPos pos) {
		long now = System.currentTimeMillis();
		if (now - lastPlayed < config.cooldownMs) return;
		lastPlayed = now;
		if (config.debug) {
			BloomClient.LOGGER.info("Lever left-click at {}", pos);
			mc.player.sendSystemMessage(Component.literal("[LeverSound] lever clicked"));
		}
		playSound();
	}

	public static void playSound() {
		SoundEvent event = resolveSound(config.sound);
		Minecraft.getInstance().getSoundManager()
			.play(SimpleSoundInstance.forUI(event, config.pitch, config.volume));
	}

	private static SoundEvent resolveSound(String key) {
		try {
			SoundEvent e = BuiltInRegistries.SOUND_EVENT.getValue(Identifier.parse(key));
			if (e != null) return e;
		} catch (Exception ignored) {
		}
		return SoundEvents.EXPERIENCE_ORB_PICKUP;
	}
}
