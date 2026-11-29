package busy_bees.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import busy_bees.BusyBeeData;
import busy_bees.BusyBeeSupport;
import busy_bees.FlowerPollination;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

@Mixin(targets = "net.minecraft.world.entity.animal.bee.Bee$BeePollinateGoal")
public abstract class BeePollinateGoalMixin {

	@Shadow
	@Final
	Bee this$0;

	@Shadow
	private int successfulPollinatingTicks;

	@Shadow
	private boolean pollinating;

	@Unique
	private boolean busyBees$rejectedRestingFlower;

	@ModifyArg(
			method = "findNearbyFlower",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/blockscan/OrderedBlockMatcher;filterState(Ljava/util/function/Predicate;)Lnet/minecraft/world/level/blockscan/OrderedBlockMatcher;"
			)
	)
	private Predicate<BlockState> busyBees$nightTargets(Predicate<BlockState> vanilla) {
		return state -> BusyBeeSupport.attractsBee(
				this.this$0.level(),
				this.this$0.blockPosition(),
				state,
				vanilla.test(state)
		);
	}

	@ModifyArg(
			method = "findNearbyFlower",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/level/blockscan/OrderedBlockMatcher;findFirst(Ljava/util/function/BiPredicate;)Ljava/util/Optional;"
			)
	)
	private BiPredicate<BlockPos, BlockState> busyBees$skipRestingFlowers(BiPredicate<BlockPos, BlockState> vanilla) {
		return (pos, state) -> FlowerPollination.canPollinate(this.this$0, pos) && vanilla.test(pos, state);
	}

	@Inject(
			method = "canBeeUse",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/ai/navigation/PathNavigation;moveTo(DDDD)Z"
			),
			cancellable = true
	)
	private void busyBees$noPathToTakenFlower(CallbackInfoReturnable<Boolean> cir) {
		Bee bee = this.this$0;
		BlockPos flower = bee.getSavedFlowerPos();
		if (flower != null) {
			flower = flower.immutable();
			bee.setSavedFlowerPos(flower);
		}
		if (!FlowerPollination.canPollinate(bee, flower)) {
			busyBees$dropTakenFlower();
			cir.setReturnValue(false);
			return;
		}
		FlowerPollination.claim(bee, flower);
	}

	@Inject(method = "canBeeUse", at = @At("RETURN"))
	private void busyBees$forgetTakenFlowerWhenNoneIsChosen(CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ()) {
			busyBees$dropTakenFlower();
		}
	}

	@Inject(method = "start", at = @At("HEAD"))
	private void busyBees$resetRejection(CallbackInfo ci) {
		this.busyBees$rejectedRestingFlower = false;
	}

	@Inject(method = "canBeeContinueToUse", at = @At("HEAD"), cancellable = true)
	private void busyBees$stopWorkingATakenFlower(CallbackInfoReturnable<Boolean> cir) {
		if (!FlowerPollination.canPollinate(this.this$0, this.this$0.getSavedFlowerPos())) {
			this.busyBees$rejectedRestingFlower = true;
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void busyBees$turnAwayFromRestingFlower(CallbackInfo ci) {
		if (FlowerPollination.canPollinate(this.this$0, this.this$0.getSavedFlowerPos())) {
			return;
		}
		this.successfulPollinatingTicks = 0;
		this.pollinating = false;
		this.busyBees$rejectedRestingFlower = true;
		ci.cancel();
	}

	@Inject(method = "stop", at = @At("RETURN"))
	private void busyBees$searchAgainAfterRejection(CallbackInfo ci) {
		if (!this.busyBees$rejectedRestingFlower) {
			return;
		}
		this.busyBees$rejectedRestingFlower = false;
		busyBees$dropTakenFlower();
		((BeeFlowerSearchCooldownAccessor) this.this$0).busyBees$setFlowerSearchCooldown(0);
	}

	@WrapOperation(
			method = "stop",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/world/entity/animal/bee/Bee;setHasNectar(Z)V"
			)
	)
	private void busyBees$pitcherNectar(Bee bee, boolean hasNectar, Operation<Void> original) {
		BlockPos flower = bee.getSavedFlowerPos();
		if (hasNectar && !FlowerPollination.canPollinate(bee, flower)) {
			this.busyBees$rejectedRestingFlower = true;
			return;
		}
		original.call(bee, hasNectar);
		if (!hasNectar || flower == null) {
			return;
		}
		if (BusyBeeSupport.isMaturePitcherPlant(bee.level().getBlockState(flower))) {
			((BusyBeeData) bee).busyBees$setPitcherPollen(true);
		}
		FlowerPollination.onCompletedPollination(bee.level(), flower);
		FlowerPollination.clearClaim(bee);
		bee.setSavedFlowerPos(null);
	}

	@Unique
	private boolean busyBees$dropTakenFlower() {
		Bee bee = this.this$0;
		BlockPos flower = bee.getSavedFlowerPos();
		if (FlowerPollination.canPollinate(bee, flower)) {
			return false;
		}
		bee.setSavedFlowerPos(null);
		bee.getNavigation().stop();
		return true;
	}
}
