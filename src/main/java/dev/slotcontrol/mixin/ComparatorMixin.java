package dev.slotcontrol.mixin;

import dev.slotcontrol.ContainerKind;
import dev.slotcontrol.PinStore;
import dev.slotcontrol.SlotRules;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Comparators and pinned slots.
 *  - Containers whose comparator rule ("redstone") is on, set per kind in SlotRules (default: droppers and dispensers):
 *      * a DISABLED slot is left out of the reading completely;
 *      * a LOCKED slot only counts the items above its reference item (item count - 1);
 *      * (FROZEN is not available on these containers while the rule is on, see PinStore.toggle);
 *      * the signal is vanilla's formula over the slots that are not disabled (fill of those slots, 0-15), and it reads
 *        15 when every slot is disabled.
 *  - Every other container, and any kind with its rule off: a disabled slot counts as completely full,
 *    like a Crafter's disabled slot; locked and frozen slots read normally.
 * Containers with nothing relevant fall through to vanilla (or Lithium's) calculation untouched.
 * Low priority number = runs before Lithium's own hook on the same method.
 */
@Mixin(value = AbstractContainerMenu.class, priority = 500)
public abstract class ComparatorMixin {
	@Inject(method = "getRedstoneSignalFromContainer", at = @At("HEAD"), cancellable = true)
	private static void pinned$pinnedSlots(Container container, CallbackInfoReturnable<Integer> cir) {
		if (container == null) return;
		int size = container.getContainerSize();

		if (SlotRules.comparator(ContainerKind.of(container))) {
			long disabled = PinStore.mask(container, 1);
			long locked = PinStore.mask(container, 0);
			if (disabled == 0L && locked == 0L) return; // nothing marked: vanilla's own result
			float used = 0.0F;
			int counted = 0;
			for (int i = 0; i < size; i++) {
				if (i < 64 && (disabled >>> i & 1L) != 0) continue; // a disabled slot is not part of the reading
				counted++;
				ItemStack stack = container.getItem(i);
				int items = stack.getCount();
				if (i < 64 && (locked >>> i & 1L) != 0 && items > 0) items--; // the reference item of a locked slot doesn't count
				if (items > 0) used += (float) items / container.getMaxStackSize(stack);
			}
			cir.setReturnValue(counted == 0 ? 15 : Mth.lerpDiscrete(used / counted, 0, 15)); // same formula as vanilla
			return;
		}

		long blocked = PinStore.mask(container, 1); // one lookup; 0 for every container without disabled slots
		if (blocked == 0L) return;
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
