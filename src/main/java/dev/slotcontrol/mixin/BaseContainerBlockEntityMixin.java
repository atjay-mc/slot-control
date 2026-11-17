package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Hopper rules. Vanilla AND Lithium hoppers both ask the container canTakeItem (extract) /
 * canPlaceItem (insert) before moving anything, so hooking these two Container methods works with
 * and without Lithium. Players are never restricted here. The rules themselves are in PinStore:
 *  - LOCKED:  hoppers drain the slot down to 1 item, never the last; insert only if the item matches
 *  - BLOCKED: hoppers can neither insert nor extract (comparators read it as full)
 *  - FROZEN:  same for hoppers, but comparators read the real contents
 * A hopper with a locked slot sends that slot's surplus to the container it faces first: while that output can take the
 * item, hoppers pulling from it (below it, say) are refused it (PinStore.lockedOutputWins, switch "output").
 */
@Mixin(BaseContainerBlockEntity.class)
public abstract class BaseContainerBlockEntityMixin implements Container {
	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack stack) {
		return PinStore.canTake(this, slot) && !PinStore.lockedOutputWins(this, slot, stack, into);
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return PinStore.canPlace(this, slot, stack);
	}
}
