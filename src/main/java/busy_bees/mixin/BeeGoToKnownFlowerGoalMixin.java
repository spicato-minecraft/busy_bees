package busy_bees.mixin;

import busy_bees.FlowerPollination;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A bee that already remembers a flower will path straight back to it. That path is
 * chosen here, before a new flower search, so the flower's pollen flag has to be
 * checked before the path is set.
 */
@Mixin(targets = "net.minecraft.world.entity.animal.bee.Bee$BeeGoToKnownFlowerGoal")
public abstract class BeeGoToKnownFlowerGoalMixin {

	@Shadow
	@Final
	Bee this$0;

	@Inject(method = "canBeeUse", at = @At("HEAD"), cancellable = true)
	private void busyBees$noPathToTakenFlower(CallbackInfoReturnable<Boolean> cir) {
		if (busyBees$dropTakenFlower()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void busyBees$stopPathToTakenFlower(CallbackInfo ci) {
		if (busyBees$dropTakenFlower()) {
			ci.cancel();
		}
	}

	@Unique
	private boolean busyBees$dropTakenFlower() {
		Bee bee = this.this$0;
		BlockPos flower = bee.getSavedFlowerPos();
		if (!FlowerPollination.hasPollen(bee.level(), flower)) {
			return false;
		}
		bee.setSavedFlowerPos(null);
		bee.getNavigation().stop();
		((BeeFlowerSearchCooldownAccessor) bee).busyBees$setFlowerSearchCooldown(0);
		return true;
	}
}
