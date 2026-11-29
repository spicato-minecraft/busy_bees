package busy_bees.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import busy_bees.BusyBeeSupport;
import busy_bees.FlowerPollination;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.entity.animal.bee.Bee$ValidateFlowerGoal")
public abstract class BeeValidateFlowerGoalMixin {

	@Shadow
	@Final
	Bee this$0;

	@Inject(method = "start", at = @At("HEAD"))
	private void busyBees$dropRestingFlower(CallbackInfo ci) {
		Bee bee = this.this$0;
		BlockPos flower = bee.getSavedFlowerPos();
		if (flower == null || !bee.level().isLoaded(flower) || !FlowerPollination.hasPollen(bee.level(), flower)) {
			return;
		}
		bee.setSavedFlowerPos(null);
		((BeeFlowerSearchCooldownAccessor) bee).busyBees$setFlowerSearchCooldown(0);
	}

	@WrapOperation(
			method = "isFlower",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/animal/bee/Bee;attractsBees(Lnet/minecraft/world/level/block/state/BlockState;)Z"
			)
	)
	private boolean busyBees$nightValidate(BlockState state, Operation<Boolean> original) {
		return BusyBeeSupport.attractsBee(this.this$0.level(), this.this$0.blockPosition(), state, original.call(state));
	}

	@Inject(method = "isFlower", at = @At("RETURN"), cancellable = true)
	private void busyBees$restingFlowerIsNotATarget(BlockPos flowerPos, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValueZ() && FlowerPollination.hasPollen(this.this$0.level(), flowerPos)) {
			cir.setReturnValue(false);
		}
	}
}
