package busy_bees;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A flower's pollination rest. The rest belongs to the flower block, so every bee is turned
 * away from it until the rest ends. A failed visit does not start the rest.
 */
public final class FlowerPollination {

	private FlowerPollination() {
	}

	public static void onCompletedPollination(Level level, BlockPos flower) {
		if (!(level instanceof ServerLevel server) || flower == null) {
			return;
		}
		FlowerPollinationSavedData data = server.getDataStorage().computeIfAbsent(FlowerPollinationSavedData.TYPE);
		data.start(
				restingPositions(server, flower),
				server.getGameTime(),
				BusyBeesConfig.get().flowerPollinationCooldownTicks()
		);
	}

	/**
	 * The flower's pollen has already been taken. Every bee should treat this as
	 * unavailable before it saves the flower or sets a path to it.
	 */
	public static boolean hasPollen(Level level, BlockPos flower) {
		if (rejects(level, flower)) {
			return true;
		}
		if (!(level instanceof ServerLevel server) || flower == null) {
			return false;
		}
		BlockPos other = otherHalf(flower, server.getBlockState(flower));
		return other != null && rejects(level, other);
	}

	public static boolean rejects(Level level, BlockPos flower) {
		if (!(level instanceof ServerLevel server) || flower == null) {
			return false;
		}
		FlowerPollinationSavedData data = server.getDataStorage().get(FlowerPollinationSavedData.TYPE);
		if (data == null) {
			return false;
		}
		return data.rejects(flower, server.getGameTime());
	}

	public static void onBlockChanging(ServerLevel level, BlockPos pos, BlockState newState) {
		if (level.isClientSide() || level.isDebug() || !level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
			return;
		}
		FlowerPollinationSavedData data = level.getDataStorage().get(FlowerPollinationSavedData.TYPE);
		if (data == null || !data.tracks(pos)) {
			return;
		}
		BlockState current = level.getBlockState(pos);
		if (current.getBlock() == newState.getBlock()) {
			return;
		}
		data.clear(pos);
		BlockPos other = otherHalf(pos, current);
		if (other != null) {
			data.clear(other);
		}
	}

	/**
	 * The pollinated block, plus the other half when this is one double-plant flower
	 * (pitcher plant, sunflower, lilac, peony, rose bush).
	 */
	public static List<BlockPos> restingPositions(Level level, BlockPos flower) {
		BlockPos origin = flower.immutable();
		BlockState state = level.getBlockState(origin);
		BlockPos other = otherHalf(origin, state);
		if (other == null) {
			return List.of(origin);
		}
		BlockState otherState = level.getBlockState(other);
		if (otherState.getBlock() != state.getBlock()) {
			return List.of(origin);
		}
		return List.of(origin, other);
	}

	public static @Nullable BlockPos otherHalf(BlockPos pos, BlockState state) {
		if (!(state.getBlock() instanceof DoublePlantBlock)) {
			return null;
		}
		DoubleBlockHalf half = state.getValue(DoublePlantBlock.HALF);
		BlockPos other = half == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
		return other.immutable();
	}
}
