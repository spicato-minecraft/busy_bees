package busy_bees;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BusyBeesConfig {

	/**
	 * Starting length for {@link #flowerPollinationCooldownTicks}. 600 ticks is 30 seconds.
	 * The flower-rest proposal left the duration open, so this is only the config default.
	 */
	public static final int DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS = 600;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static BusyBeesConfig current = defaults();

	private final int flowerPollinationCooldownTicks;

	private BusyBeesConfig(int flowerPollinationCooldownTicks) {
		this.flowerPollinationCooldownTicks = flowerPollinationCooldownTicks;
	}

	public static BusyBeesConfig defaults() {
		return new BusyBeesConfig(DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS);
	}

	public static BusyBeesConfig get() {
		return current;
	}

	public int flowerPollinationCooldownTicks() {
		return flowerPollinationCooldownTicks;
	}

	public static BusyBeesConfig load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("busy_bees.json");
		BusyBeesConfig config;
		try {
			if (Files.exists(path)) {
				config = parse(Files.readString(path));
			} else {
				config = defaults();
				write(path, config);
			}
		} catch (Exception e) {
			BusyBees.LOGGER.warn("Failed to load config, using defaults: {}", e.getMessage());
			config = defaults();
		}
		current = config;
		BusyBees.LOGGER.info(
				"Loaded flower pollination cooldown: {} ticks",
				config.flowerPollinationCooldownTicks
		);
		return config;
	}

	public static BusyBeesConfig parse(String json) {
		JsonObject root = JsonParser.parseString(json).getAsJsonObject();
		int ticks = DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS;
		if (root.has("flower_pollination_cooldown_ticks") && !root.get("flower_pollination_cooldown_ticks").isJsonNull()) {
			ticks = root.get("flower_pollination_cooldown_ticks").getAsInt();
		}
		if (ticks < 0) {
			ticks = 0;
		}
		return new BusyBeesConfig(ticks);
	}

	private static void write(Path path, BusyBeesConfig config) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, GSON.toJson(config.toJson()));
	}

	JsonObject toJson() {
		JsonObject root = new JsonObject();
		root.addProperty(
				"comment",
				"Starting default, not a locked duration. Ticks a flower rests after one completed pollination. 600 is 30 seconds. 0 disables the rest."
		);
		root.addProperty("flower_pollination_cooldown_ticks", flowerPollinationCooldownTicks);
		return root;
	}
}
