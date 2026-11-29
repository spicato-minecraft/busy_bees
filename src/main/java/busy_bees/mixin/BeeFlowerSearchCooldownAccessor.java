package busy_bees.mixin;

import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Bee.class)
public interface BeeFlowerSearchCooldownAccessor {

	@Accessor("remainingCooldownBeforeLocatingNewFlower")
	void busyBees$setFlowerSearchCooldown(int ticks);

	@Accessor("remainingCooldownBeforeLocatingNewFlower")
	int busyBees$getFlowerSearchCooldown();
}
