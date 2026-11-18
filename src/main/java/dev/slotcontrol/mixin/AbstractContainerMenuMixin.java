package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slotcontrol.PinStore;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * A marked slot can only be emptied by a deliberate click (pick the stack up); every other way of taking items out is
 * restricted. Runs on client and server (the client uses the synced marks) so there is no visual desync.
 *  - LOCKED, in your own inventory (hotbar, inventory, armor, offhand) or in a container (in your own inventory the one-item rules below
 *    apply only while the "keep" rule is on; off, shift-click, Q and Ctrl+Q are vanilla): shift-click and Ctrl+Q move or throw
 *    everything above the last item (one item always stays), Q drops one item while more than one is left, number-key swaps are
 *    refused since they take the whole stack, and a click picks the stack up. In your own inventory F (offhand swap) is
 *    allowed and the lock moves with the item to/from the offhand slot; on a container slot F is refused.
 *    With the "hold" rule on, none of that leaves a locked slot of your own inventory at all.
 *    Exception: shift-click in your own inventory screen (no container open) moves the whole stack, since it only rearranges
 *    your own slots; with a container open, shift-click keeps the last item as above.
 *  - A container, FROZEN: shift-click, Q and swaps take nothing.
 * Double-click "collect all" skips locked slots (own inventory included) and frozen container slots (SlotMixin checks PinStore.collecting()).
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {
	@Shadow @Final public NonNullList<Slot> slots;

	@WrapMethod(method = "clicked")
	private void pinned$guardClick(int slotIndex, int button, ContainerInput input, Player player, Operation<Void> original) {
		if ((Object) this != player.containerMenu) { original.call(slotIndex, button, input, player); return; }
		// Number-key swaps (buttons 0-8) also move items: the clicked slot's item goes to a hotbar slot and back.
		if (input == ContainerInput.SWAP && button >= 0 && button < 9
			&& PinStore.isPlayerLocked(player, player.getInventory(), button)) return; // that hotbar slot is locked
		// F (offhand swap) on a slot of your own inventory, armor and offhand included: allowed, and the lock travels with the
		// item (the two slots exchange their marks).
		if (input == ContainerInput.SWAP && button == 40 && slotIndex >= 0 && slotIndex < slots.size()
			&& slots.get(slotIndex).container instanceof Inventory inventory
			&& slots.get(slotIndex).getContainerSlot() != PinStore.OFFHAND_SLOT) {
			Slot clicked = slots.get(slotIndex);
			int idx = clicked.getContainerSlot();
			ItemStack slotBefore = clicked.getItem().copy();
			ItemStack offhandBefore = inventory.getItem(PinStore.OFFHAND_SLOT).copy();
			original.call(slotIndex, button, input, player);
			// Only if the two items really changed places (vanilla does nothing for two empty slots, or when a slot refuses the item).
			if (!player.level().isClientSide() && (!slotBefore.isEmpty() || !offhandBefore.isEmpty())
				&& ItemStack.matches(clicked.getItem(), offhandBefore) && ItemStack.matches(inventory.getItem(PinStore.OFFHAND_SLOT), slotBefore)) {
				PinStore.swapLocks(inventory, idx, PinStore.OFFHAND_SLOT);
			}
			return;
		}
		// F on a container slot would also take the item out of a locked offhand
		if (input == ContainerInput.SWAP && button == 40 && PinStore.isPlayerLocked(player, player.getInventory(), PinStore.OFFHAND_SLOT)) return;
		boolean swap = input == ContainerInput.SWAP && (button == 40 || (button >= 0 && button < 9));
		boolean takesOut = input == ContainerInput.QUICK_MOVE || input == ContainerInput.THROW || swap;
		if (takesOut && slotIndex >= 0 && slotIndex < slots.size()) {
			Slot slot = slots.get(slotIndex);
			if (slot.hasItem()) {
				int idx = slot.getContainerSlot();
				if (PinStore.isFrozen(player, slot.container, idx)) return;            // frozen: nothing leaves
				if (PinStore.isPinned(player, slot.container, idx)) {                  // locked (own inventory or a container): the last item stays
					// Shift-click in your own inventory screen (no container open) only rearranges your slots (hotbar, inventory, armor):
					// nothing leaves, so the whole stack may move.
					if (input == ContainerInput.QUICK_MOVE && (Object) this == player.inventoryMenu && slot.container instanceof Inventory) {
						original.call(slotIndex, button, input, player);
						return;
					}
					// Rule "hold": in your own inventory a locked slot keeps its whole count, so nothing leaves it (number-key swaps, Q,
					// Ctrl+Q and shift-click with a container open do nothing).
					if (slot.container instanceof Inventory && PinStore.holdRule(player)) return;
					// Rule "keep" off: in your own inventory, shift-click, Q and Ctrl+Q are vanilla (number-key swaps stay refused).
					if (!swap && slot.container instanceof Inventory && !PinStore.keepRule(player)) {
						original.call(slotIndex, button, input, player);
						return;
					}
					if (swap || slot.getItem().getCount() <= 1) return;
					boolean wholeStack = input == ContainerInput.QUICK_MOVE || (input == ContainerInput.THROW && button != 0);
					if (wholeStack) {
						ItemStack kept = slot.remove(1); // set one item aside, run the click on the rest, put it back
						try {
							original.call(slotIndex, button, input, player);
						} finally {
							ItemStack now = slot.getItem();
							if (now.isEmpty()) slot.set(kept);
							else { now.grow(1); slot.setChanged(); }
						}
						return;
					}
				}
			}
		}
		if (input == ContainerInput.PICKUP_ALL) {
			PinStore.setCollecting(true);
			try {
				original.call(slotIndex, button, input, player);
			} finally {
				PinStore.setCollecting(false);
			}
			return;
		}
		original.call(slotIndex, button, input, player);
	}
}
