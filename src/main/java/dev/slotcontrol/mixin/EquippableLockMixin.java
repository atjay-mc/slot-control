package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Right-clicking armor (or any equippable item) swaps it with what you are wearing in that slot. A locked armor or offhand
 * slot is not swapped that way: the move is refused.
 */
@Mixin(Equippable.class)
public abstract class EquippableLockMixin {
	@Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"), cancellable = true)
	private void pinned$lockedArmor(ItemStack stack, Player player, CallbackInfoReturnable<InteractionResult> cir) {
		EquipmentSlot slot = ((Equippable) (Object) this).slot();
		int index = switch (slot) {
			case FEET -> 36;
			case LEGS -> 37;
			case CHEST -> 38;
			case HEAD -> 39;
			case OFFHAND -> PinStore.OFFHAND_SLOT;
			default -> -1;
		};
		if (index >= 0 && PinStore.isPinned(player, player.getInventory(), index)) cir.setReturnValue(InteractionResult.FAIL);
	}
}
