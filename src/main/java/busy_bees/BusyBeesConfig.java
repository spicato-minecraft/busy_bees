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
	 * Half a Minecraft day. The overworld day is {@link #MINECRAFT_DAY_TICKS} long, so this
	 * is 12000 ticks (10 minutes). A bee that comes home with nectar stays in the hive at
	 * least 2400 ticks, and the overnight stay lasts about 10900 ticks. The earlier
	 * 600-tick default ended while the bee was still inside, so the same flower was open
	 * again on the next trip out.
	 */
	public static final int MINECRAFT_DAY_TICKS = 24_000;
	public static final int DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS = MINECRAFT_DAY_TICKS / 2;

	/**
	 * Config files written before the half-day default. Replaced on load when the file
	 * still has this value and the comment that shipped with it.
	 */
	static final int SUPERSEDED_DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS = 600;
	static final String SUPERSEDED_DEFAULT_COMMENT =
			"Starting default, not a locked duration. Ticks a flower rests after one completed pollination. 600 is 30 seconds. 0 disables the rest.";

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
				String text = Files.readString(path);
				JsonObject root = JsonParser.parseString(text).getAsJsonObject();
				config = fromJson(root);
				if (storedCooldownTicks(root) != config.flowerPollinationCooldownTicks()) {
					write(path, config);
				}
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
		return fromJson(JsonParser.parseString(json).getAsJsonObject());
	}

	private static BusyBeesConfig fromJson(JsonObject root) {
		int ticks = DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS;
		boolean present = root.has("flower_pollination_cooldown_ticks")
				&& !root.get("flower_pollination_cooldown_ticks").isJsonNull();
		if (present) {
			ticks = root.get("flower_pollination_cooldown_ticks").getAsInt();
		}
		if (ticks < 0) {
			ticks = 0;
		}
		if (present && ticks == SUPERSEDED_DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS && hasSupersededDefaultComment(root)) {
			ticks = DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS;
		}
		return new BusyBeesConfig(ticks);
	}

	private static int storedCooldownTicks(JsonObject root) {
		if (!root.has("flower_pollination_cooldown_ticks") || root.get("flower_pollination_cooldown_ticks").isJsonNull()) {
			return DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS;
		}
		int ticks = root.get("flower_pollination_cooldown_ticks").getAsInt();
		return Math.max(ticks, 0);
	}

	private static boolean hasSupersededDefaultComment(JsonObject root) {
		if (!root.has("comment") || !root.get("comment").isJsonPrimitive()) {
			return false;
		}
		return SUPERSEDED_DEFAULT_COMMENT.equals(root.get("comment").getAsString());
	}

	private static void write(Path path, BusyBeesConfig config) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, GSON.toJson(config.toJson()));
	}

	JsonObject toJson() {
		JsonObject root = new JsonObject();
		root.addProperty(
				"comment",
				"Ticks a flower rests after one completed pollination. 12000 is half a Minecraft day (24000 ticks), so a bee does not return to that flower after roosting. 0 disables the rest."
		);
		root.addProperty("flower_pollination_cooldown_ticks", flowerPollinationCooldownTicks);
		return root;
	}
}
