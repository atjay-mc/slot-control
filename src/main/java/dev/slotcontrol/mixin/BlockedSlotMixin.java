package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Like the Crafter's disabled slot (CrafterSlot.mayPlace), nothing can be placed into a BLOCKED slot, by hand, by
 * shift-click or by a number-key swap: menus ask Slot.mayPlace first. ShulkerBoxSlot overrides mayPlace without calling
 * super, so it is a target too. Taking items out stays allowed. Only the server's answer matters (the client's block
 * entity has no pin data), so a rejected move is corrected by the next sync.
 */
@Mixin({Slot.class, ShulkerBoxSlot.class})
public abstract class BlockedSlotMixin {
	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void pinned$blocked(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		Slot self = (Slot) (Object) this;
		if (PinStore.isBlockedServer(self.container, self.getContainerSlot())) cir.setReturnValue(false);
	}
}
