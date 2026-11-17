package dev.slotcontrol.mixin;

import dev.slotcontrol.ContainerKind;
import dev.slotcontrol.PinStore;
import dev.slotcontrol.SlotRules;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The crafter overrides canPlaceItem itself (its own disabled-slot and spreading rules), so the generic hook in
 * BaseContainerBlockEntityMixin never runs for it. This adds the lock rule on top: a locked slot only takes the same item
 * from hoppers. Taking items out already goes through the generic canTakeItem hook. Only Locked exists on a crafter.
 *
 * Comparator, with the crafter's comparator rule on (SlotRules, default): vanilla counts every slot that holds an item or
 * is disabled; here a locked slot that holds only its reference item is not counted, matching the placeholder rule
 * (CrafterReferenceMixin: it isn't an ingredient). With the rule off the vanilla reading is untouched.
 */
@Mixin(CrafterBlockEntity.class)
public abstract class CrafterLockMixin {
	@Inject(method = "getRedstoneSignal", at = @At("HEAD"), cancellable = true)
	private void pinned$signal(CallbackInfoReturnable<Integer> cir) {
		CrafterBlockEntity self = (CrafterBlockEntity) (Object) this;
		if (!SlotRules.comparator(ContainerKind.CRAFTER) || PinStore.mask(self, 0) == 0L) return; // nothing locked: vanilla's reading
		int count = 0;
		for (int i = 0; i < self.getContainerSize(); i++) {
			ItemStack stack = self.getItem(i);
			if (stack.isEmpty() && !self.isSlotDisabled(i)) continue; // empty and enabled: not counted
			if (!stack.isEmpty() && stack.getCount() <= 1 && PinStore.isPinnedHolder(self, i)) continue; // lone reference item
			count++;
		}
		cir.setReturnValue(count);
	}

	@Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
	private void pinned$locked(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (!PinStore.canPlace((Container) (Object) this, slot, stack)) cir.setReturnValue(false);
	}
}
