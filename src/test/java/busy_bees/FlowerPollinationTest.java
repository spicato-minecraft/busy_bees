package busy_bees;

import com.mojang.serialization.DynamicOps;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlowerPollinationTest {

	@BeforeAll
	static void bootstrapMinecraft() {
		MinecraftTestBootstrap.init();
	}

	@Test
	void restIsKeyedByFlowerPositionNotByBee() {
		FlowerPollinationSavedData data = new FlowerPollinationSavedData();
		BlockPos flowerA = new BlockPos(1, 2, 3);
		BlockPos flowerB = new BlockPos(4, 2, 3);
		data.start(List.of(flowerA), 1_000L, 600);

		assertTrue(data.rejects(flowerA, 1_000L));
		assertTrue(data.rejects(flowerA, 1_599L));
		assertFalse(data.rejects(flowerA, 1_600L));
		assertFalse(data.rejects(flowerB, 1_000L));
	}

	@Test
	void zeroDurationDoesNotRestTheFlower() {
		FlowerPollinationSavedData data = new FlowerPollinationSavedData();
		BlockPos flower = new BlockPos(1, 2, 3);
		data.start(List.of(flower), 1_000L, 0);
		assertFalse(data.rejects(flower, 1_000L));
	}

	@Test
	void clearingAPositionEndsTheRest() {
		FlowerPollinationSavedData data = new FlowerPollinationSavedData();
		BlockPos flowerA = new BlockPos(1, 2, 3);
		BlockPos flowerB = new BlockPos(4, 2, 3);
		data.start(List.of(flowerA, flowerB), 2_000L, 600);
		data.clear(flowerA);
		assertFalse(data.rejects(flowerA, 2_000L));
		assertTrue(data.rejects(flowerB, 2_000L));
	}

	@Test
	void savedRestRoundTrips() {
		FlowerPollinationSavedData data = new FlowerPollinationSavedData();
		BlockPos flower = new BlockPos(1, 2, 3);
		data.start(List.of(flower), 50L, 600);
		DynamicOps<Tag> ops = NbtOps.INSTANCE;
		Tag tag = FlowerPollinationSavedData.CODEC.encodeStart(ops, data).getOrThrow();
		FlowerPollinationSavedData loaded = FlowerPollinationSavedData.CODEC.parse(ops, tag).getOrThrow();
		assertTrue(loaded.rejects(flower, 50L));
		assertFalse(loaded.rejects(flower, 650L));
		assertFalse(loaded.rejects(flower.east(), 50L));
	}

	@Test
	void doublePlantHalfPointsAtTheOtherBlock() {
		BlockPos pos = new BlockPos(0, 10, 0);
		var upper = Blocks.PITCHER_PLANT.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
		var lower = Blocks.PITCHER_PLANT.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER);
		assertEquals(pos.below(), FlowerPollination.otherHalf(pos, upper));
		assertEquals(pos.above(), FlowerPollination.otherHalf(pos, lower));
		assertNull(FlowerPollination.otherHalf(pos, Blocks.DANDELION.defaultBlockState()));
		assertNull(FlowerPollination.otherHalf(pos, Blocks.TORCHFLOWER.defaultBlockState()));
	}

	@Test
	void missingConfigUsesTheStartingDefault() {
		assertEquals(
				BusyBeesConfig.DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS,
				BusyBeesConfig.parse("{}").flowerPollinationCooldownTicks()
		);
		assertEquals(12_000, BusyBeesConfig.DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS);
		assertEquals(BusyBeesConfig.MINECRAFT_DAY_TICKS / 2, BusyBeesConfig.DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS);
		assertEquals(40, BusyBeesConfig.parse("{\"flower_pollination_cooldown_ticks\":40}").flowerPollinationCooldownTicks());
		assertEquals(0, BusyBeesConfig.parse("{\"flower_pollination_cooldown_ticks\":0}").flowerPollinationCooldownTicks());
		assertEquals(0, BusyBeesConfig.parse("{\"flower_pollination_cooldown_ticks\":-5}").flowerPollinationCooldownTicks());
		assertEquals(600, BusyBeesConfig.parse("{\"flower_pollination_cooldown_ticks\":600}").flowerPollinationCooldownTicks());
	}

	@Test
	void previousThirtySecondDefaultIsReplacedWithHalfADay() {
		String json = """
				{
				  "comment": "%s",
				  "flower_pollination_cooldown_ticks": 600
				}
				""".formatted(BusyBeesConfig.SUPERSEDED_DEFAULT_COMMENT);
		assertEquals(
				BusyBeesConfig.DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS,
				BusyBeesConfig.parse(json).flowerPollinationCooldownTicks()
		);
	}

	@Test
	void defaultRestOutlastsAHiveStay() {
		FlowerPollinationSavedData data = new FlowerPollinationSavedData();
		BlockPos flower = new BlockPos(1, 2, 3);
		int rest = BusyBeesConfig.DEFAULT_FLOWER_POLLINATION_COOLDOWN_TICKS;
		data.start(List.of(flower), 0L, rest);
		assertTrue(data.rejects(flower, 2_400L), "still resting after the nectar stay in a hive");
		assertTrue(data.rejects(flower, 10_918L), "still resting after an overnight stay");
		assertTrue(data.rejects(flower, rest - 1L));
		assertFalse(data.rejects(flower, rest));
	}
}
