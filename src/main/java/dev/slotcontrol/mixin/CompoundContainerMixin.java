package dev.slotcontrol.mixin;

import dev.slotcontrol.CompoundAccess;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Double chests: vanilla's CompoundContainer forwards canPlaceItem to its halves but not
 * canTakeItem, so forward it here so the per-chest pin rule (see BaseContainerBlockEntityMixin) applies.
 */
@Mixin(CompoundContainer.class)
public abstract class CompoundContainerMixin implements Container, CompoundAccess {
	@Shadow @Final private Container container1;
	@Shadow @Final private Container container2;

	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack stack) {
		int firstSize = container1.getContainerSize();
		return slot >= firstSize
			? container2.canTakeItem(into, slot - firstSize, stack)
			: container1.canTakeItem(into, slot, stack);
	}

	@Override public Container pinned$first() { return container1; }
	@Override public Container pinned$second() { return container2; }
}
