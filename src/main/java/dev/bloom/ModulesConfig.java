package dev.bloom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public final class ModulesConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("Bloom");
	private static final Path FILE = DIR.resolve("modules.json");

	public static volatile boolean nightOwl = true;

	public static volatile boolean nonStarHider = true;

	private ModulesConfig() {}

	public static void load() {
		try {
			if (Files.exists(FILE)) {
				Data d = GSON.fromJson(Files.readString(FILE), Data.class);
				if (d != null) {
					nightOwl = d.nightOwl;
					nonStarHider = d.nonStarHider;
				}
				return;
			}
		} catch (Exception e) {
			BloomClient.LOGGER.warn("Could not read modules.json, using defaults", e);
		}
		save();
	}

	public static synchronized void save() {
		try {
			Data d = new Data();
			d.nightOwl = nightOwl;
			d.nonStarHider = nonStarHider;
			Files.createDirectories(DIR);
			Files.writeString(FILE, GSON.toJson(d));
		} catch (Exception e) {
			BloomClient.LOGGER.warn("Could not write modules.json", e);
		}
	}

	private static final class Data {
		boolean nightOwl = true;
		boolean nonStarHider = true;
	}
}
