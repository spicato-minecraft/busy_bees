package busy_bees.gametest;

import busy_bees.FlowerPollination;
import busy_bees.mixin.BeeFlowerSearchCooldownAccessor;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

public class FlowerPollinationGameTest {

	private static final String POLLINATE_GOAL = "net.minecraft.world.entity.animal.bee.Bee$BeePollinateGoal";
	private static final String VALIDATE_FLOWER_GOAL = "net.minecraft.world.entity.animal.bee.Bee$ValidateFlowerGoal";
	private static final String KNOWN_FLOWER_GOAL = "net.minecraft.world.entity.animal.bee.Bee$BeeGoToKnownFlowerGoal";
	/** Vanilla grants nectar from {@code stop} only after more than 400 successful pollinating ticks. */
	private static final int POLLINATE_UNTIL_NECTAR = 401;

	@GameTest(maxTicks = 40)
	public void secondBeeDoesNotPollinateRestingFlower(GameTestHelper context) {
		BlockPos flowerRel = new BlockPos(2, 1, 2);
		BlockPos flower = placeFlower(context, flowerRel, Blocks.DANDELION);
		Bee first = spawnBee(context, flowerRel);
		finishPollination(context, first, flower);
		context.assertTrue(first.hasNectar(), "the first bee should finish pollinating");
		context.assertTrue(FlowerPollination.rejects(context.getLevel(), flower), "the flower should be resting");

		Bee second = spawnBee(context, flowerRel);
		finishPollination(context, second, flower);
		context.assertFalse(second.hasNectar(), "a second bee should be turned away from the resting flower");
		context.assertTrue(FlowerPollination.rejects(context.getLevel(), flower), "the rest should still belong to the flower");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void sameBeeDoesNotPollinateThatFlowerAgain(GameTestHelper context) {
		BlockPos flowerRel = new BlockPos(2, 1, 2);
		BlockPos flower = placeFlower(context, flowerRel, Blocks.DANDELION);
		Bee bee = spawnBee(context, flowerRel);
		finishPollination(context, bee, flower);
		context.assertTrue(bee.hasNectar(), "the bee should finish the first pollination");
		bee.dropOffNectar();
		context.assertFalse(bee.hasNectar(), "dropping nectar should clear the first load");

		finishPollination(context, bee, flower);
		context.assertFalse(bee.hasNectar(), "the same bee should be turned away until the flower's rest ends");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void differentFlowerCanBePollinatedWhileTheFirstRests(GameTestHelper context) {
		BlockPos firstRel = new BlockPos(2, 1, 2);
		BlockPos secondRel = new BlockPos(4, 1, 2);
		BlockPos first = placeFlower(context, firstRel, Blocks.DANDELION);
		BlockPos second = placeFlower(context, secondRel, Blocks.POPPY);
		Bee bee = spawnBee(context, firstRel);
		finishPollination(context, bee, first);
		context.assertTrue(FlowerPollination.rejects(context.getLevel(), first), "the first flower should be resting");
		context.assertFalse(FlowerPollination.rejects(context.getLevel(), second), "a different flower should still be open");

		Bee other = spawnBee(context, secondRel);
		finishPollination(context, other, second);
		context.assertTrue(other.hasNectar(), "a bee should still pollinate a flower that is not resting");
		context.assertTrue(FlowerPollination.rejects(context.getLevel(), first), "pollinating a different flower should leave the first rest in place");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void replacingTheFlowerClearsTheRest(GameTestHelper context) {
		BlockPos flowerRel = new BlockPos(2, 1, 2);
		BlockPos flower = placeFlower(context, flowerRel, Blocks.DANDELION);
		Bee bee = spawnBee(context, flowerRel);
		finishPollination(context, bee, flower);
		context.assertTrue(FlowerPollination.rejects(context.getLevel(), flower), "the flower should be resting");

		context.setBlock(flowerRel, Blocks.AIR);
		context.assertFalse(FlowerPollination.rejects(context.getLevel(), flower), "breaking the flower should clear its rest");
		context.setBlock(flowerRel, Blocks.DANDELION);
		context.assertFalse(FlowerPollination.rejects(context.getLevel(), flower), "a replacement flower should not inherit the rest");

		Bee next = spawnBee(context, flowerRel);
		finishPollination(context, next, flower);
		context.assertTrue(next.hasNectar(), "a bee should pollinate the replacement flower");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void pitcherPlantRestCoversBothHalves(GameTestHelper context) {
		BlockPos lowerRel = new BlockPos(2, 1, 2);
		ServerLevel level = context.getLevel();
		level.setRainLevel(0.0F);
		BlockPos lower = context.absolutePos(lowerRel);
		BlockPos upper = lower.above();
		// Skip shape updates so the two halves stay put; a normal update pops a half that is placed alone.
		level.setBlock(lower, Blocks.PITCHER_PLANT.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS, 0);
		level.setBlock(upper, Blocks.PITCHER_PLANT.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS, 0);
		context.assertTrue(
				level.getBlockState(lower).is(Blocks.PITCHER_PLANT),
				"the lower half should be a pitcher plant, found " + level.getBlockState(lower)
		);
		context.assertTrue(
				level.getBlockState(upper).is(Blocks.PITCHER_PLANT),
				"the upper half should be a pitcher plant, found " + level.getBlockState(upper)
		);

		Bee bee = spawnBee(context, lowerRel.above());
		finishPollination(context, bee, upper);
		context.assertTrue(bee.hasNectar(), "pollinating the upper half should finish");
		context.assertTrue(FlowerPollination.rejects(level, upper), "the upper half should be resting");
		context.assertTrue(FlowerPollination.rejects(level, lower), "the lower half of the same plant should be resting");

		Bee other = spawnBee(context, lowerRel);
		finishPollination(context, other, lower);
		context.assertFalse(other.hasNectar(), "a bee should be turned away from the other half of a resting pitcher plant");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void beeSkipsRestingFlowerAndTargetsAnother(GameTestHelper context) {
		ServerLevel level = context.getLevel();
		level.setRainLevel(0.0F);
		BlockPos restingRel = new BlockPos(2, 2, 2);
		BlockPos openRel = new BlockPos(4, 2, 2);
		context.setBlock(restingRel.below(), Blocks.DIRT);
		context.setBlock(openRel.below(), Blocks.DIRT);
		BlockPos resting = placeFlower(context, restingRel, Blocks.TORCHFLOWER);
		Bee first = spawnBee(context, restingRel);
		finishPollination(context, first, resting);
		context.assertTrue(FlowerPollination.rejects(level, resting), "the torchflower should be resting");

		Bee seeker = spawnBee(context, restingRel);
		((BeeFlowerSearchCooldownAccessor) seeker).busyBees$setFlowerSearchCooldown(0);
		Goal pollinate = pollinateGoal(seeker);
		context.assertTrue(pollinate != null, "bee should have a pollinate goal");
		context.assertFalse(pollinate.canUse(), "a resting flower should not be chosen when it is the only one");

		BlockPos open = placeFlower(context, openRel, Blocks.TORCHFLOWER);
		((BeeFlowerSearchCooldownAccessor) seeker).busyBees$setFlowerSearchCooldown(0);
		context.assertTrue(pollinate.canUse(), "the bee should target a flower that is not resting");
		context.assertTrue(
				open.equals(seeker.getSavedFlowerPos()),
				"the bee should skip the resting flower, saved " + seeker.getSavedFlowerPos()
		);
		context.assertTrue(FlowerPollination.hasPollen(level, open), "committing a path should mark the chosen flower");
		context.assertTrue(FlowerPollination.rejects(level, resting), "the flower that was already resting should stay resting");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void savedRestingFlowerIsDroppedWithoutASearchDelay(GameTestHelper context) {
		BlockPos flowerRel = new BlockPos(2, 1, 2);
		BlockPos flower = placeFlower(context, flowerRel, Blocks.DANDELION);
		Bee first = spawnBee(context, flowerRel);
		finishPollination(context, first, flower);
		context.assertTrue(FlowerPollination.rejects(context.getLevel(), flower), "the flower should be resting");

		Bee seeker = spawnBee(context, flowerRel);
		seeker.setSavedFlowerPos(flower);
		BeeFlowerSearchCooldownAccessor search = (BeeFlowerSearchCooldownAccessor) seeker;
		search.busyBees$setFlowerSearchCooldown(40);
		Goal validate = goalNamed(seeker, VALIDATE_FLOWER_GOAL);
		context.assertTrue(validate != null, "bee should have a validate-flower goal");
		validate.start();
		context.assertFalse(seeker.hasSavedFlowerPos(), "a bee that had already chosen the resting flower should drop it");
		context.assertTrue(search.busyBees$getFlowerSearchCooldown() == 0, "dropping a resting flower should not delay the next search");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void flowerIsMarkedBeforeASecondBeeCanCommitAPath(GameTestHelper context) {
		BlockPos flowerRel = new BlockPos(2, 1, 2);
		BlockPos flower = placeFlower(context, flowerRel, Blocks.DANDELION);
		Bee first = spawnBee(context, flowerRel);
		((BeeFlowerSearchCooldownAccessor) first).busyBees$setFlowerSearchCooldown(0);
		Goal firstPollinate = pollinateGoal(first);
		context.assertTrue(firstPollinate != null, "bee should have a pollinate goal");
		context.assertTrue(firstPollinate.canUse(), "the first bee should commit to the open flower");
		context.assertTrue(FlowerPollination.hasPollen(context.getLevel(), flower), "the flower should be marked before another bee paths to it");
		context.assertTrue(flower.equals(first.getSavedFlowerPos()), "the first bee should keep the flower it just claimed");

		Bee second = spawnBee(context, flowerRel);
		((BeeFlowerSearchCooldownAccessor) second).busyBees$setFlowerSearchCooldown(0);
		Goal secondPollinate = pollinateGoal(second);
		context.assertTrue(secondPollinate != null, "second bee should have a pollinate goal");
		context.assertFalse(secondPollinate.canUse(), "a second bee should not commit a path to a flower that already has pollen");
		context.assertFalse(flower.equals(second.getSavedFlowerPos()), "the second bee should not save the taken flower");
		context.assertFalse(second.getNavigation().isInProgress(), "the second bee should not have a path in progress");

		Vec3 hover = Vec3.atBottomCenterOf(flower).add(0.0, 0.6, 0.0);
		first.setPos(hover.x, hover.y, hover.z);
		firstPollinate.start();
		for (int i = 0; i < POLLINATE_UNTIL_NECTAR; i++) {
			firstPollinate.tick();
		}
		firstPollinate.stop();
		context.assertTrue(first.hasNectar(), "the bee that committed the path should still be able to finish");
		context.assertFalse(first.hasSavedFlowerPos(), "the bee that finished should forget the flower");
		context.succeed();
	}

	@GameTest(maxTicks = 40)
	public void rememberedFlowerWithPollenIsDroppedBeforeAPath(GameTestHelper context) {
		BlockPos flowerRel = new BlockPos(2, 1, 2);
		BlockPos flower = placeFlower(context, flowerRel, Blocks.DANDELION);
		Bee first = spawnBee(context, flowerRel);
		finishPollination(context, first, flower);
		context.assertTrue(FlowerPollination.hasPollen(context.getLevel(), flower), "the flower should have its pollen taken");
		context.assertFalse(first.hasSavedFlowerPos(), "the bee that finished should not keep that flower");

		Bee seeker = spawnBee(context, flowerRel);
		seeker.setSavedFlowerPos(flower);
		Goal known = goalNamed(seeker, KNOWN_FLOWER_GOAL);
		context.assertTrue(known != null, "bee should have a known-flower goal");
		context.assertFalse(known.canUse(), "a bee should not path to a flower that already has pollen");
		context.assertFalse(seeker.hasSavedFlowerPos(), "the remembered flower should be dropped before a path is set");
		context.assertFalse(seeker.getNavigation().isInProgress(), "no path should be left toward the flower");
		context.succeed();
	}

	private static BlockPos placeFlower(GameTestHelper context, BlockPos relative, Block block) {
		context.getLevel().setRainLevel(0.0F);
		context.setBlock(relative, Blocks.AIR);
		context.setBlock(relative, block);
		return context.absolutePos(relative);
	}

	private static Bee spawnBee(GameTestHelper context, BlockPos relative) {
		Bee bee = context.spawn(
				EntityTypes.BEE,
				relative.getX(),
				relative.getY() + 1,
				relative.getZ(),
				EntitySpawnReason.NATURAL
		);
		bee.setAge(0);
		return bee;
	}

	private static void finishPollination(GameTestHelper context, Bee bee, BlockPos flower) {
		Goal pollinate = pollinateGoal(bee);
		context.assertTrue(pollinate != null, "bee should have a pollinate goal");
		bee.setSavedFlowerPos(flower);
		Vec3 hover = Vec3.atBottomCenterOf(flower).add(0.0, 0.6, 0.0);
		bee.setPos(hover.x, hover.y, hover.z);
		pollinate.start();
		for (int i = 0; i < POLLINATE_UNTIL_NECTAR; i++) {
			pollinate.tick();
		}
		pollinate.stop();
	}

	private static Goal pollinateGoal(Bee bee) {
		return goalNamed(bee, POLLINATE_GOAL);
	}

	private static Goal goalNamed(Bee bee, String className) {
		for (WrappedGoal wrapped : bee.getGoalSelector().getAvailableGoals()) {
			Goal goal = wrapped.getGoal();
			if (className.equals(goal.getClass().getName())) {
				return goal;
			}
		}
		return null;
	}
}
