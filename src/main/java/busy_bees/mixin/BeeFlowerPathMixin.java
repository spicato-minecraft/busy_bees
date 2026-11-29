package busy_bees.mixin;

import busy_bees.FlowerPollination;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remembered flowers are not pathed from the goal's {@code canBeeUse}. The path is
 * committed here, in {@code navigation.moveTo}, after a random point toward the flower
 * is chosen. The pollen flag has to be checked before that call.
 */
@Mixin(Bee.class)
public abstract class BeeFlowerPathMixin {

	@Inject(
			method = "pathfindRandomlyTowards",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(DDDD)Z"
			),
			cancellable = true
	)
	private void busyBees$noCommittedPathToTakenFlower(BlockPos targetPos, CallbackInfo ci) {
		Bee bee = (Bee) (Object) this;
		if (!FlowerPollination.canPollinate(bee, targetPos)) {
			bee.setSavedFlowerPos(null);
			bee.getNavigation().stop();
			((BeeFlowerSearchCooldownAccessor) bee).busyBees$setFlowerSearchCooldown(0);
			ci.cancel();
			return;
		}
		FlowerPollination.claim(bee, targetPos);
	}
}
