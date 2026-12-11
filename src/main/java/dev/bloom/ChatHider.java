package dev.bloom;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class ChatHider {
	private static int hidden = 0;

	private ChatHider() {}

	private enum Mode { CONTAINS, STARTS_WITH, REGEX }

	private record Filter(String message, Mode mode, Pattern pattern) {
		boolean matches(String line) {
			return switch (mode) {
				case CONTAINS -> line.contains(message);
				case STARTS_WITH -> line.startsWith(message);
				case REGEX -> pattern.matcher(line).find();
			};
		}
	}

	private static Filter contains(String message) { return new Filter(message, Mode.CONTAINS, null); }
	private static Filter startsWith(String message) { return new Filter(message, Mode.STARTS_WITH, null); }
	private static Filter regex(String regex) { return new Filter(regex, Mode.REGEX, Pattern.compile(regex)); }

	private static Predicate<String> any(Filter... filters) {
		return line -> {
			for (Filter filter : filters) {
				if (filter.matches(line)) return true;
			}
			return false;
		};
	}

	public enum Rule {

		EMPTY_LINES("Empty chat lines",
			() -> Settings.hideEmptyLines, v -> Settings.hideEmptyLines = v,
			any(regex("^[\\s\\u00A0\\u200B-\\u200D\\u2060\\uFEFF]*$"))),

		LOOT("Dungeon loot & blessings",
			() -> Settings.hideLootLines, v -> Settings.hideLootLines = v,
			any(
				startsWith("    Wither Essence x"),
				startsWith("    Undead Essence x"),
				startsWith("    Enchanted Book (Infinite Quiver "),
				startsWith("    Enchanted Book (Feather Falling "),
				startsWith("    Enchanted Book (Rejuvenate "),
				startsWith("    Enchanted Book (Wisdom "),
				startsWith("    Enchanted Book (Ultimate Wise"),
				startsWith("    Enchanted Book (Last Stand"),
				startsWith("    Enchanted Book (Bank "),
				startsWith("  WOOD CHEST REWARDS"),
				startsWith("  GOLD CHEST REWARDS"),
				startsWith("  DIAMOND CHEST REWARDS"),
				startsWith("  EMERALD CHEST REWARDS"),
				startsWith("    Enchanted Book (No Pain No Gain"),
				startsWith("    Enchanted Book (Ultimate Jerry"),
				contains(" has obtained Superboom TNT"),
				contains(" has obtained Revive Stone!"),
				contains(" has obtained Premium Flesh!"),
				contains(" has obtained Blessing of "),
				startsWith("ESSENCE!"),
				startsWith("A Blessing of "),
				startsWith("    Enchanted Book (Combo "))),

		COMBO("Kill combo",
			() -> Settings.hideKillCombo, v -> Settings.hideKillCombo = v,
			any(
				startsWith("+5 Kill Combo +3% \uE01A Magic Find"),
				startsWith("+10 Kill Combo +10 coins per kill"),
				startsWith("+15 Kill Combo +3% \uE01A Magic Find"),
				startsWith("+20 Kill Combo +15\u262F Combat Wisdom"),
				startsWith("+30 Kill Combo +10 coins per kill"),
				contains("75 Kill Combo"),
				contains("00 Kill Combo"),
				contains("25 Kill Combo"))),

		DAMAGE("Dungeon damage lines",
			() -> Settings.hideDamageLines, v -> Settings.hideDamageLines = v,
			any(
				startsWith("Maxor's Frenzy hit you for "),
				startsWith("Maxor's Wither TNT hit you for "),
				startsWith("Maxor's Shadow Explosion hit you for "),
				startsWith("Maxor's Shadow Wave hit you for "),
				startsWith("Your Spirit Sceptre hit "),
				startsWith("A Crypt Wither Skull exploded, hitting you for "),
				startsWith("The Tripwire Trap hit you for "),
				startsWith("The Arrow Trap hit you for "),
				startsWith("The Flamethrower hit you for "))),

		TALK("Boss, statue & crowd talk",
			() -> Settings.hideBossTalk, v -> Settings.hideBossTalk = v,
			any(
				startsWith("[BOSS]"),
				startsWith("[STATUE] Oruo the Omniscient:"),
				startsWith("[SKULL] Wither Skull: "),
				startsWith("[CROWD]"))),

		PROGRESS("Milestones, doors & bonus score",
			() -> Settings.hideDungeonProgress, v -> Settings.hideDungeonProgress = v,
			any(
				startsWith("A Prince falls. +1 Bonus Score"),
				startsWith("Berserk Milestone "),
				startsWith("Mage Milestone "),
				startsWith("Tank Milestone "),
				startsWith("A Bat has been slain. +1 Bonus Score"),
				contains("WITHER door"),
				contains(" Wither Key!"))),

		MISC("Misc server spam",
			() -> Settings.hideMiscSpam, v -> Settings.hideMiscSpam = v,
			any(
				startsWith("[CommandKeys] Ratelimit exceeded by key "),
				startsWith("[Bazaar] Couldn't find any buyers for "),
				startsWith("New day! Your "),
				startsWith("New buff: "),
				startsWith("               You have "),
				startsWith("              (This totals "),
				startsWith("You earned "),
				startsWith("Request join for "),
				startsWith("You can disable this m"),
				startsWith("You are not allowed to use "),
				startsWith("                  >>> CLICK HERE to claim them! <<<"),
				startsWith("\u25AC\u25AC\u25AC\u25AC\u25AC"),
				startsWith("                You helped cut "),
				contains("fell from the Tree!"),
				contains("BRONZE!"),
				contains("SILVER!")));

		public final String label;
		private final BooleanSupplier enabled;
		private final Consumer<Boolean> setter;
		private final Predicate<String> matcher;

		Rule(String label, BooleanSupplier enabled, Consumer<Boolean> setter, Predicate<String> matcher) {
			this.label = label;
			this.enabled = enabled;
			this.setter = setter;
			this.matcher = matcher;
		}

		public boolean isEnabled() { return enabled.getAsBoolean(); }
		public void setEnabled(boolean on) { setter.accept(on); }
	}

	public static void init() {

		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
			if (overlay || !Settings.hideChatEnabled) return true;
			try {
				String line = clean(message.getString());
				for (Rule rule : Rule.values()) {
					if (rule.isEnabled() && rule.matcher.test(line)) {
						hidden++;
						return false;
					}
				}
			} catch (Throwable t) {
				BloomClient.LOGGER.warn("hide chat filter failed", t);
			}
			return true;
		});
	}

	static String clean(String raw) {
		return raw == null ? "" : raw.replaceAll("\u00A7.", "");
	}

	public static int hiddenCount() { return hidden; }
}
