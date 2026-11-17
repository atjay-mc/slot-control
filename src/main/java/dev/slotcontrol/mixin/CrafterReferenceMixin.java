package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.slotcontrol.PinStore;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A LOCKED crafter slot is a recipe placeholder: its last item is a reference that stays in the slot (hoppers only refill it
 * with the same item, see CrafterLockMixin), and only the items above the reference are real ingredients.
 *
 * Ready check: a crafter that has locked slots only crafts when EVERY locked slot holds at least 2 items (the reference
 * plus one to use). Otherwise the crafter finds no recipe and does nothing (the usual "failed" feedback). This stops a
 * half-filled placeholder pattern from matching a different, smaller recipe while hoppers are still filling the other
 * slots. A crafter without locked slots is vanilla. Because every locked slot has at least 2 items when a craft happens,
 * vanilla's "take one item from each slot" always leaves the reference behind, and nothing is duplicated.
 */
@Mixin(CrafterBlock.class)
public abstract class CrafterReferenceMixin {
	@WrapOperation(
		method = "dispenseFrom",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/CrafterBlockEntity;asCraftInput()Lnet/minecraft/world/item/crafting/CraftingInput;")
	)
	private CraftingInput pinned$readyCheck(CrafterBlockEntity crafter, Operation<CraftingInput> original) {
		return lockedSlotsReady(crafter) ? original.call(crafter) : CraftingInput.EMPTY;
	}

	/** True if no slot is locked, or every locked slot holds a reference item plus at least one more. */
	@Unique
	private static boolean lockedSlotsReady(CrafterBlockEntity crafter) {
		long locked = PinStore.mask(crafter, 0);
		for (int i = 0; i < crafter.getContainerSize() && i < 64; i++) {
			if ((locked >>> i & 1L) != 0 && crafter.getItem(i).getCount() < 2) return false;
		}
		return true;
	}
}
