package dev.slotcontrol.client.mixin;

import dev.slotcontrol.PinStore;
import dev.slotcontrol.SlotRules;
import dev.slotcontrol.net.RefillPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Middle-click (Pick Block). With the "keep" rule on and a LOCKED hotbar slot selected that is down to its one last item,
 * it refills that slot from the inventory instead of picking the block you point at (you don't need to point at anything).
 * Only when the main inventory really has more of that item; otherwise vanilla's pick block runs as usual.
 */
@Mixin(Minecraft.class)
public abstract class PickBlockMixin {
	@Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
	private void pinned$refillLockedSlot(CallbackInfo ci) {
		LocalPlayer player = ((Minecraft) (Object) this).player;
		if (player == null || !SlotRules.keepLastItem() || !ClientPlayNetworking.canSend(RefillPayload.TYPE)) return;
		Inventory inventory = player.getInventory();
		int selected = inventory.getSelectedSlot();
		ItemStack held = inventory.getItem(selected);
		if (held.getCount() != 1 || held.getMaxStackSize() <= 1 || !PinStore.isPinned(player, inventory, selected)) return;
		for (int i = Inventory.SELECTION_SIZE; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = inventory.getItem(i);
			if (ItemStack.isSameItemSameComponents(stack, held) && (stack.getCount() > 1 || !PinStore.isPinned(player, inventory, i))) {
				ClientPlayNetworking.send(new RefillPayload());
				ci.cancel();
				return;
			}
		}
	}
}
