package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slotcontrol.PinStore;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * F (offhand swap, no screen open) is allowed, and the lock travels with the item: the selected slot and the offhand slot
 * exchange their marks, but only if the two items really changed places (the swap does nothing for two empty hands).
 * The whole handler is wrapped because vanilla handles this action in a branch that returns early.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Shadow public ServerPlayer player;

	@WrapMethod(method = "handlePlayerAction")
	private void pinned$offhandSwapMovesTheLock(ServerboundPlayerActionPacket packet, Operation<Void> original) {
		boolean swap = packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND && !player.isSpectator();
		Inventory inventory = player.getInventory();
		int selected = inventory.getSelectedSlot();
		ItemStack selectedBefore = swap ? inventory.getItem(selected).copy() : ItemStack.EMPTY;
		ItemStack offhandBefore = swap ? inventory.getItem(PinStore.OFFHAND_SLOT).copy() : ItemStack.EMPTY;
		original.call(packet);
		if (swap && (!selectedBefore.isEmpty() || !offhandBefore.isEmpty())
			&& ItemStack.matches(inventory.getItem(selected), offhandBefore) && ItemStack.matches(inventory.getItem(PinStore.OFFHAND_SLOT), selectedBefore)) {
			PinStore.swapLocks(inventory, selected, PinStore.OFFHAND_SLOT);
		}
	}
}
