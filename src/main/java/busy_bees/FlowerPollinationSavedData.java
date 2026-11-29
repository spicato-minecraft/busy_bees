package busy_bees;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-dimension rest for flowers a bee has finished pollinating. Keyed by block position,
 * not by bee. Saved with the world so a rest survives chunk unload and reload until it
 * expires or the flower block is replaced.
 */
public final class FlowerPollinationSavedData extends SavedData {

	public static final Codec<FlowerPollinationSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Entry.CODEC.listOf().fieldOf("flowers").forGetter(FlowerPollinationSavedData::entries)
	).apply(instance, FlowerPollinationSavedData::fromEntries));

	public static final SavedDataType<FlowerPollinationSavedData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(BusyBees.MOD_ID, "flower_pollination"),
			FlowerPollinationSavedData::new,
			CODEC,
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE
	);

	private final Map<BlockPos, Long> readyAt = new HashMap<>();

	public FlowerPollinationSavedData() {
	}

	private FlowerPollinationSavedData(Map<BlockPos, Long> readyAt) {
		this.readyAt.putAll(readyAt);
	}

	public static FlowerPollinationSavedData fromEntries(List<Entry> entries) {
		Map<BlockPos, Long> readyAt = new HashMap<>();
		for (Entry entry : entries) {
			readyAt.put(new BlockPos(entry.x(), entry.y(), entry.z()), entry.readyAt());
		}
		return new FlowerPollinationSavedData(readyAt);
	}

	public void start(List<BlockPos> positions, long gameTime, int durationTicks) {
		boolean changed = prune(gameTime);
		for (BlockPos pos : positions) {
			BlockPos key = pos.immutable();
			if (durationTicks <= 0) {
				changed |= this.readyAt.remove(key) != null;
				continue;
			}
			this.readyAt.put(key, gameTime + durationTicks);
			changed = true;
		}
		if (changed) {
			setDirty();
		}
	}

	public boolean rejects(BlockPos pos, long gameTime) {
		Long ready = this.readyAt.get(pos);
		if (ready == null) {
			return false;
		}
		if (gameTime >= ready) {
			this.readyAt.remove(pos);
			setDirty();
			return false;
		}
		return true;
	}

	public void clear(BlockPos pos) {
		if (this.readyAt.remove(pos) != null) {
			setDirty();
		}
	}

	public boolean tracks(BlockPos pos) {
		return this.readyAt.containsKey(pos);
	}

	private boolean prune(long gameTime) {
		return this.readyAt.entrySet().removeIf(entry -> gameTime >= entry.getValue());
	}

	private List<Entry> entries() {
		List<Entry> list = new ArrayList<>();
		for (Map.Entry<BlockPos, Long> entry : this.readyAt.entrySet()) {
			BlockPos pos = entry.getKey();
			list.add(new Entry(pos.getX(), pos.getY(), pos.getZ(), entry.getValue()));
		}
		list.sort(Comparator.comparingInt(Entry::x).thenComparingInt(Entry::y).thenComparingInt(Entry::z));
		return list;
	}

	public record Entry(int x, int y, int z, long readyAt) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.INT.fieldOf("x").forGetter(Entry::x),
				Codec.INT.fieldOf("y").forGetter(Entry::y),
				Codec.INT.fieldOf("z").forGetter(Entry::z),
				Codec.LONG.fieldOf("ready_at").forGetter(Entry::readyAt)
		).apply(instance, Entry::new));
	}
}
