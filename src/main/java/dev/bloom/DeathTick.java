package dev.bloom;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;

public final class DeathTick {

	private static int ticks = -1;
	private static boolean serverTickActive = false;

	private static int countdown = 20;
	private static boolean countdownActive = false;
	private static String text = "20";
	private static int color = 0xFF55FF55;

	private static volatile boolean inDungeon = false;
	private static boolean scoreboardDungeon = false;
	private static boolean chatDungeon = false;
	private static long chatDungeonTime = 0L;
	private static ClientLevel lastLevel = null;
	private static int scoreboardCooldown = 0;

	private static long pingCount = 0;
	private static long timeCount = 0;
	private static long lastPingNanos = 0L;

	private DeathTick() {}

	public static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("bloom", "death_tick"), (graphics, delta) -> {
			if (!Settings.deathTickEnabled) return;
			Minecraft mc = Minecraft.getInstance();
			boolean preview = mc.gui.screen() instanceof HudScreen;
			if (!preview && !inDungeon) return;

			float scale = Settings.deathTickScale / 100f;
			var pose = graphics.pose();
			pose.pushMatrix();
			pose.translate((float) Settings.deathTickX, (float) Settings.deathTickY);
			pose.scale(scale, scale);
			graphics.text(mc.font, text, 0, 0, color, true);
			pose.popMatrix();
		});

		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (overlay) return;
			String s = message.getString();

			if (s.contains("Sending to server")) ticks = -1;

			if (s.contains("entered") && s.contains("The Catacombs, Floor")) {
				chatDungeon = true;
				chatDungeonTime = System.currentTimeMillis();
				inDungeon = true;
			}
		});
	}

	public static void clientTick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level != lastLevel) {
			lastLevel = level;

			ticks = -1;
			serverTickActive = true;

			chatDungeon = chatDungeon && (System.currentTimeMillis() - chatDungeonTime) < 15000L;
			scoreboardDungeon = false;
			scoreboardCooldown = 0;
			if (countdownActive) {
				countdownActive = false;
				countdown = 20;
				setDisplay();
			}
		}

		if (level == null) {
			inDungeon = false;
			chatDungeon = false;
			return;
		}

		if (--scoreboardCooldown <= 0) {
			scoreboardCooldown = 10;
			scoreboardDungeon = scoreboardHasCatacombs(level);
		}
		inDungeon = scoreboardDungeon || chatDungeon;

		if (System.nanoTime() - lastPingNanos > 1_000_000_000L) {
			tickInternal();
		}
	}

	public static void onServerTick() {
		pingCount++;
		lastPingNanos = System.nanoTime();
		tickInternal();
	}

	private static void tickInternal() {

		if (serverTickActive) {
			--ticks;
			if (ticks <= 0) ticks = 40;
		}

		if (!inDungeon) {
			countdownActive = false;
			return;
		}
		if (!countdownActive) {
			countdown = 20;
			countdownActive = true;
			return;
		}
		if (ticks >= 0) countdown = ticks;
		else countdown--;
		setDisplay();
		if (countdown <= 0) countdownActive = false;
	}

	public static void onTimeUpdate(long totalWorldTime) {
		timeCount++;
		if (totalWorldTime == 0) return;
		ticks = (int) (40 - (totalWorldTime % 40));
		serverTickActive = true;
	}

	private static void setDisplay() {
		text = Integer.toString(countdown);
		color = countdown <= 5 ? 0xFFFF5555 : countdown <= 10 ? 0xFFFFAA00 : 0xFF55FF55;
	}

	private static boolean scoreboardHasCatacombs(ClientLevel level) {
		for (String line : sidebarLines(level)) {
			if (line.contains("The Catacombs")) return true;
		}
		return false;
	}

	private static List<String> sidebarLines(ClientLevel level) {
		List<String> out = new ArrayList<>();
		try {
			Scoreboard sb = level.getScoreboard();
			Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
			if (obj == null) return out;
			for (PlayerScoreEntry entry : sb.listPlayerScores(obj)) {
				PlayerTeam team = sb.getPlayersTeam(entry.owner());
				Component line = PlayerTeam.formatNameForTeam(team, entry.ownerName());
				String plain = ChatFormatting.stripFormatting(line.getString());
				out.add(plain == null ? "" : plain);
			}
		} catch (Throwable t) {
			out.add("<error reading scoreboard: " + t + ">");
		}
		return out;
	}

	public static void debug() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		say("\u00a77[DeathTick] inDungeon=" + inDungeon + " (scoreboard=" + scoreboardDungeon + ", chat=" + chatDungeon + ")");
		say("\u00a77[DeathTick] ticks=" + ticks + " countdown=" + countdown + " active=" + countdownActive
			+ " serverTickActive=" + serverTickActive);
		long ago = lastPingNanos == 0 ? -1 : (System.nanoTime() - lastPingNanos) / 1_000_000L;
		say("\u00a77[DeathTick] pings=" + pingCount + " (last " + (ago < 0 ? "never" : ago + " ms ago")
			+ ") timeUpdates=" + timeCount);
		List<String> lines = mc.level == null ? List.of() : sidebarLines(mc.level);
		say("\u00a77[DeathTick] sidebar lines: " + lines.size());
		for (String l : lines) say("\u00a78  | \u00a7f" + l);
	}

	private static void say(String s) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.sendSystemMessage(Component.literal(s));
	}
}
