package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A deliberate click can always pick a stack up, locked or not. What is refused is the automatic collection: a double-click
 * "collect all" skips locked slots of your own inventory and locked and frozen slots of other containers. (Shift-click, Q and
 * swaps are handled in AbstractContainerMenuMixin.)
 * Menus ask Slot.mayPickup before removing anything. Runs on client and server for no visual desync.
 */
@Mixin(Slot.class)
public abstract class SlotMixin {
	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void pinned$lock(Player player, CallbackInfoReturnable<Boolean> cir) {
		Slot self = (Slot) (Object) this;
		// Only slots of the player's real open menu (creative item-picker slots are wrappers with unrelated indices).
		var slots = player.containerMenu.slots;
		if (self.index >= 0 && self.index < slots.size() && slots.get(self.index) == self) {
			// double-click "collect all": locked slots (own inventory included) and frozen container slots are not collected from
			if (PinStore.collecting() && (PinStore.isPinned(player, self.container, self.getContainerSlot())
				|| PinStore.isFrozen(player, self.container, self.getContainerSlot()))) cir.setReturnValue(false);
		}
	}
}
