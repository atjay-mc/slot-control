package dev.slotcontrol.client.mixin;

import dev.slotcontrol.PinStore;
import dev.slotcontrol.net.RefillPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Middle-click (Pick Block). With the "keep" rule on (as the server synced it) and a LOCKED hotbar slot selected that is down to
 * its one last item, it refills that slot from the inventory instead of picking the block you point at (you don't need to point
 * at anything). Only when the main inventory really has more of that item (PinStore.canRefillSelected, the same check the
 * server makes); otherwise vanilla's pick block runs as usual.
 */
@Mixin(Minecraft.class)
public abstract class PickBlockMixin {
	@Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
	private void pinned$refillLockedSlot(CallbackInfo ci) {
		LocalPlayer player = ((Minecraft) (Object) this).player;
		if (player != null && ClientPlayNetworking.canSend(RefillPayload.TYPE) && PinStore.canRefillSelected(player)) {
			ClientPlayNetworking.send(new RefillPayload());
			ci.cancel();
		}
	}
}
