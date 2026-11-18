package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Right-clicking armor (or any equippable item) swaps it with what you are wearing in that slot. That is refused when the slot
 * the item is held in is locked (it would leave that slot), or when the armor/offhand slot it would go into is locked and
 * holds something (that would be replaced). An empty locked slot may be filled.
 */
@Mixin(Equippable.class)
public abstract class EquippableLockMixin {
	@Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"), cancellable = true)
	private void pinned$lockedArmor(ItemStack stack, Player player, CallbackInfoReturnable<InteractionResult> cir) {
		Inventory inventory = player.getInventory();
		// the slot the item comes from: the selected hotbar slot for the main hand, the offhand slot otherwise
		int source = player.getItemInHand(InteractionHand.MAIN_HAND) == stack ? inventory.getSelectedSlot()
			: player.getItemInHand(InteractionHand.OFF_HAND) == stack ? PinStore.OFFHAND_SLOT : -1;
		if (source >= 0 && PinStore.isPinned(player, inventory, source)) {
			cir.setReturnValue(InteractionResult.FAIL);
			return;
		}
		EquipmentSlot slot = ((Equippable) (Object) this).slot();
		int target = switch (slot) {
			case FEET -> 36;
			case LEGS -> 37;
			case CHEST -> 38;
			case HEAD -> 39;
			case OFFHAND -> PinStore.OFFHAND_SLOT;
			default -> -1;
		};
		if (target >= 0 && !inventory.getItem(target).isEmpty() && PinStore.isPinned(player, inventory, target)) cir.setReturnValue(InteractionResult.FAIL);
	}
}
