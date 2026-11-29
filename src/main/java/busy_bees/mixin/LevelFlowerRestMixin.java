package busy_bees.mixin;

import busy_bees.FlowerPollination;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelFlowerRestMixin {

	@Inject(
			method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
			at = @At("HEAD")
	)
	private void busyBees$clearFlowerRest(
			BlockPos pos,
			BlockState state,
			int flags,
			int limit,
			CallbackInfoReturnable<Boolean> cir
	) {
		Level level = (Level) (Object) this;
		if (level instanceof ServerLevel server) {
			FlowerPollination.onBlockChanging(server, pos, state);
		}
	}
}
