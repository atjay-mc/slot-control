package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.world.Container;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** Same hopper rules for a hopper minecart's own 5 slots (pulling items in, and hoppers taking items out of it). */
@Mixin(MinecartHopper.class)
public abstract class MinecartHopperMixin implements Container {
	@Override
	public boolean canTakeItem(Container into, int slot, ItemStack stack) {
		return PinStore.canTake(this, slot);
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return PinStore.canPlace(this, slot, stack);
	}
}
