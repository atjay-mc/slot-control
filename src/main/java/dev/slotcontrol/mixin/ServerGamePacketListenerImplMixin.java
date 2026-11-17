package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** F (offhand swap, no screen open) is allowed, and the lock travels with the item: the selected slot and the offhand slot exchange their marks. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImplMixin {
	@Shadow public ServerPlayer player;

	// RETURN, not TAIL: vanilla handles the offhand swap in a branch that returns early, which TAIL would miss
	@Inject(method = "handlePlayerAction", at = @At("RETURN"))
	private void pinned$offhandSwapMovesTheLock(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
		if (packet.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND && !player.isSpectator()) {
			PinStore.swapLocks(player.getInventory(), player.getInventory().getSelectedSlot(), PinStore.OFFHAND_SLOT);
		}
	}
}
