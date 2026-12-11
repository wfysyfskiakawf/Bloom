package dev.bloom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class LeverSoundConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("Bloom");
	private static final Path FILE = DIR.resolve("leversound.json");

	public boolean enabled = true;

	public String sound = "minecraft:entity.experience_orb.pickup";
	public float volume = 0.5f;
	public float pitch = 1.0f;

	public long cooldownMs = 250;

	public float range = 5.0f;

	public boolean debug = false;

	public static LeverSoundConfig load() {
		try {
			if (Files.exists(FILE)) {
				LeverSoundConfig c = GSON.fromJson(Files.readString(FILE), LeverSoundConfig.class);
				if (c != null) return c;
			}
		} catch (Exception e) {
			BloomClient.LOGGER.warn("Could not read leversound.json, using defaults", e);
		}
		LeverSoundConfig c = new LeverSoundConfig();
		c.save();
		return c;
	}

	public void save() {
		try {
			Files.createDirectories(DIR);
			Files.writeString(FILE, GSON.toJson(this));
		} catch (Exception e) {
			BloomClient.LOGGER.warn("Could not write leversound.json", e);
		}
	}
}
