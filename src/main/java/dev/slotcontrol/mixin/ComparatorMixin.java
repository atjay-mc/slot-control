package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Comparators: a BLOCKED slot counts as completely full, like a Crafter's disabled slot.
 * Containers without blocked slots fall through to vanilla (or Lithium's) calculation untouched.
 * Low priority number = runs before Lithium's own hook on the same method.
 */
@Mixin(value = AbstractContainerMenu.class, priority = 500)
public abstract class ComparatorMixin {
	@Inject(method = "getRedstoneSignalFromContainer", at = @At("HEAD"), cancellable = true)
	private static void pinned$blockedCountsAsFull(Container container, CallbackInfoReturnable<Integer> cir) {
		if (container == null) return;
		long blocked = PinStore.mask(container, 1); // one lookup; 0 for every container without blocked slots
		if (blocked == 0L) return;
		int size = container.getContainerSize();

		float total = 0.0F;
		for (int i = 0; i < size; i++) {
			if (i < 64 && (blocked >>> i & 1L) != 0) {
				total += 1.0F;
			} else {
				ItemStack stack = container.getItem(i);
				if (!stack.isEmpty()) total += (float) stack.getCount() / container.getMaxStackSize(stack);
			}
		}
		cir.setReturnValue(Mth.lerpDiscrete(total / size, 0, 15));
	}
}
