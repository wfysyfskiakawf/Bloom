package dev.bloom;

import dev.bloom.autoterms.AutoTermsModule;
import dev.bloom.autoterms.gui.AutoTermsScreen;
import dev.bloom.ui.VigilanceScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public class ConfigScreen extends VigilanceScreen {
	public ConfigScreen() { this(null); }

	public ConfigScreen(Screen parent) { super("Bloom", parent); }

	private void open(Screen s) { minecraft.gui.setScreen(s); }

	@Override
	protected List<Category> buildCategories() {
		Category general = new Category("General").describe(
			"~§6§l§nBloom",
			"",
			"~§bcool stuff by that puss in boots guy",
			"~§bshoutout claude"
		)
			.add(new Switch("Keep focus", "Keep the game running while the window is not focused.", "Window",
				() -> Settings.keepFocus, v -> { Settings.keepFocus = v; Settings.saveConfig(); BloomClient.applyKeepFocus(minecraft); }))
			.add(new Switch("Party Return", "Party Return module.", "Party",
				PartyReturn::isEnabled, PartyReturn::set))
			.add(new Selector("Conjuring reply", "Which reply the Conjuring module sends.", "Chat replies",
				List.of("Bless", "Praise"), () -> Conjuring.isPraise() ? 1 : 0, i -> Conjuring.setPraise(i == 1)));

		Category clickers = new Category("Clickers")
			.add(new Switch("LCMAC", "Left click macro.", "LCMAC", () -> Settings.enabled, v -> Settings.enabled = v))
			.add(new Slider("Min CPS", "Lowest clicks per second.", "LCMAC", 1, 20, () -> Settings.min,
				v -> { Settings.min = v; if (Settings.max < v) Settings.max = v; }, v -> v + ""))
			.add(new Slider("Max CPS", "Highest clicks per second.", "LCMAC", 1, 20, () -> Settings.max,
				v -> { Settings.max = v; if (Settings.min > v) Settings.min = v; }, v -> v + ""))
			.add(new Switch("Click in GUIs", "Keep clicking while a screen is open.", "LCMAC", () -> Settings.clickInScreens, v -> Settings.clickInScreens = v))
			.add(new Button("LCMAC items", "Items the left click macro works with (" + Settings.items.size() + ").", "LCMAC", "Edit",
				() -> open(new ItemsScreen(this, 0, false))))
			.add(new Switch("RCMAC", "Right click macro.", "RCMAC", () -> Settings.rightEnabled, v -> Settings.rightEnabled = v))
			.add(new Slider("Min CPS", "Lowest clicks per second.", "RCMAC", 1, 20, () -> Settings.rightMin,
				v -> { Settings.rightMin = v; if (Settings.rightMax < v) Settings.rightMax = v; }, v -> v + ""))
			.add(new Slider("Max CPS", "Highest clicks per second.", "RCMAC", 1, 20, () -> Settings.rightMax,
				v -> { Settings.rightMax = v; if (Settings.rightMin > v) Settings.rightMin = v; }, v -> v + ""))
			.add(new Button("RCMAC items", "Items the right click macro works with (" + Settings.rightItems.size() + ").", "RCMAC", "Edit",
				() -> open(new ItemsScreen(this, 0, true))));

		AutoTermsModule autoTerms = AutoTermsModule.instance();
		Category dungeons = new Category("Dungeons")
			.add(new Switch("AutoTerms", "Switch for the whole AutoTerms module.", "Terminals",
				() -> autoTerms.config().enabled(), v -> { autoTerms.setEnabled(v); autoTerms.config().save(); }))
			.add(new Button("AutoTerms settings", "Timings and per terminal options.", "Terminals", "Open",
				() -> open(new AutoTermsScreen(this, autoTerms))))
			.add(new Button("LeapOrder", "LeapOrder settings.", "Leaps", "Open", () -> open(new LeapOrderScreen(this))))
			.add(new Button("icantee", "icantee settings.", "Leaps", "Open", () -> open(new dev.bloom.icantee.IcanteeScreen(this))))
			.add(new Button("5s blood open", "Blood settings (-3 score here).", "Blood", "Open", () -> open(new BloodScreen(this))))
			.add(new Switch("Non-Star Mob Hider", "Hide non-starred dungeon mobs and some effect entities. Only affects rendering, nothing is sent to the server.", "Mobs",
				() -> ModulesConfig.nonStarHider, v -> { ModulesConfig.nonStarHider = v; ModulesConfig.save(); }));

		Category chat = new Category("Chat")
			.add(new Switch("Hide random chat stuff", "Master switch for the filters below.", "Chat filters", () -> Settings.hideChatEnabled, v -> Settings.hideChatEnabled = v))
			.add(new Switch("Empty lines", "Hide empty chat lines.", "Chat filters", () -> Settings.hideEmptyLines, v -> Settings.hideEmptyLines = v))
			.add(new Switch("Loot lines", "Hide loot messages.", "Chat filters", () -> Settings.hideLootLines, v -> Settings.hideLootLines = v))
			.add(new Switch("Kill combo", "Hide kill combo messages.", "Chat filters", () -> Settings.hideKillCombo, v -> Settings.hideKillCombo = v))
			.add(new Switch("Damage lines", "Hide damage messages.", "Chat filters", () -> Settings.hideDamageLines, v -> Settings.hideDamageLines = v))
			.add(new Switch("Boss talk", "Hide boss dialogue.", "Chat filters", () -> Settings.hideBossTalk, v -> Settings.hideBossTalk = v))
			.add(new Switch("Dungeon progress", "Hide dungeon progress messages.", "Chat filters", () -> Settings.hideDungeonProgress, v -> Settings.hideDungeonProgress = v))
			.add(new Switch("Misc spam", "Hide other spam.", "Chat filters", () -> Settings.hideMiscSpam, v -> Settings.hideMiscSpam = v))
			.add(new Button("mentalalalala", "Edit the mentalalalala names.", "Names", "Open", () -> open(new MentalalalalaScreen(this))));

		Category visual = new Category("Visual")
			.add(new Switch("Night Owl menu", "Replace the title screen with the clean Night Owl menu. Takes effect the next time the title screen opens.", "Main menu",
				() -> ModulesConfig.nightOwl, v -> { ModulesConfig.nightOwl = v; ModulesConfig.save(); }))
			.add(new Button("Lever Sound", "Lever Sound settings.", "Sounds", "Open", () -> open(new LeverSoundScreen(this))));

		Category zpew = new Category("zpew").describe(
			"~§6§l§nzpew",
			"",
			"~§fZero ping etherwarp, made by §6hawkzlol§f"
		)
			.add(new Button("zpew settings", "Opens the full zpew menu with all of its customization. Shoutout hawkzlol for making it.", "zpew", "Open",
				() -> open(new com.hawkslol.zpbw.gui.ClickGuiScreen())));

		return List.of(general, clickers, dungeons, chat, visual, zpew);
	}

	@Override
	protected void saveAll() {
		Settings.saveConfig();
		ModulesConfig.save();
	}

	public static Component onOff(String label, boolean on) { return Component.literal(label + ": " + (on ? "§aON" : "§cOFF")); }
}
