package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slotcontrol.PinStore;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Shift-click, Q and F (offhand swap) on a pinned player-inventory slot do nothing: the item is locked in place.
 * Runs on client and server (the client uses the synced pin set) so there is no visual desync.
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
		boolean leaves = input == ContainerInput.QUICK_MOVE || input == ContainerInput.THROW
			|| (input == ContainerInput.SWAP && (button == 40 || (button >= 0 && button < 9)));
		if (leaves && slotIndex >= 0 && slotIndex < slots.size()) {
			Slot slot = slots.get(slotIndex);
			if (slot.hasItem() && PinStore.isPlayerLocked(player, slot.container, slot.getContainerSlot())) return;
			// Q (throw) is also refused on locked slots in any container, not just the player's inventory.
			if (input == ContainerInput.THROW && slot.hasItem()
				&& PinStore.isPinned(player, slot.container, slot.getContainerSlot())) return;
		}
		original.call(slotIndex, button, input, player);
	}
}
