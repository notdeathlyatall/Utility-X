package com.utilityx.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads and stores {@link UtilityXConfig}. Writes are coalesced: changes are
 * marked dirty and flushed once per client tick (and immediately when a screen
 * closes or the game shuts down), so dragging a slider does not spam the disk.
 */
public final class ConfigManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("UtilityX/Config");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("utilityx.json");

	private static boolean dirty;

	private ConfigManager() {
	}

	public static UtilityXConfig load() {
		UtilityXConfig config = new UtilityXConfig();
		if (Files.exists(PATH)) {
			try (BufferedReader reader = Files.newBufferedReader(PATH)) {
				UtilityXConfig loaded = GSON.fromJson(reader, UtilityXConfig.class);
				if (loaded != null) {
					config = loaded;
				}
			} catch (Exception exception) {
				LOGGER.warn("Could not read {} - falling back to defaults", PATH, exception);
			}
		}
		config.sanitise();
		return config;
	}

	/** Queues a write; the actual file write happens on the next {@link #flush()}. */
	public static void requestSave() {
		dirty = true;
	}

	public static void save(UtilityXConfig config) {
		dirty = true;
		write(config);
		dirty = false;
	}

	public static void flush(UtilityXConfig config) {
		if (!dirty) {
			return;
		}
		dirty = false;
		write(config);
	}

	private static void write(UtilityXConfig config) {
		config.sanitise();
		try {
			Path parent = PATH.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (BufferedWriter writer = Files.newBufferedWriter(PATH)) {
				GSON.toJson(config, writer);
			}
		} catch (Exception exception) {
			LOGGER.warn("Could not save {}", PATH, exception);
		}
	}
}
