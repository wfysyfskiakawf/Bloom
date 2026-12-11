package dev.bloom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class MentalalalalaConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("Bloom");
	private static final Path FILE = DIR.resolve("mentalalalala.json");

	public boolean enabled = true;

	public List<String> names = new ArrayList<>();

	public static MentalalalalaConfig load() {
		try {
			if (Files.exists(FILE)) {
				MentalalalalaConfig c = GSON.fromJson(Files.readString(FILE), MentalalalalaConfig.class);
				if (c != null) {
					if (c.names == null) c.names = new ArrayList<>();
					return c;
				}
			}
		} catch (Exception e) {
			BloomClient.LOGGER.warn("Could not read mentalalalala.json, using defaults", e);
		}
		MentalalalalaConfig c = new MentalalalalaConfig();
		c.save();
		return c;
	}

	public void save() {
		try {
			Files.createDirectories(DIR);
			Files.writeString(FILE, GSON.toJson(this));
		} catch (Exception e) {
			BloomClient.LOGGER.warn("Could not write mentalalalala.json", e);
		}
	}
}
