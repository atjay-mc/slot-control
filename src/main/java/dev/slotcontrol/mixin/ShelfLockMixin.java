package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.slotcontrol.PinStore;
import dev.slotcontrol.SlotRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shelves write straight into the player's inventory (not through a menu), so the lock on the player's own slots has to
 * be enforced here too.
 *  - Single swap (right-click an UNPOWERED shelf swaps its slot with the selected hotbar slot): does nothing when the
 *    selected slot is locked. Locks never move here.
 *  - Powered swap (right-click a powered shelf, or a chain of shelves, swaps whole rows with the hotbar):
 *      * rule "swap" OFF (default): locked hotbar slots are skipped; the shelf slot that would have traded with one keeps its
 *        item, so nothing is lost or moved;
 *      * rule ON and the shelf powered: locked slots take part and the lock mark travels with the item (marks that another player
 *        left on the shelf are dropped first, a shelf's marks belong to one player at a time): the hotbar slot's
 *        lock moves to the shelf slot and the shelf slot's lock (if any) moves to the hotbar slot (every paired slot, empty or not);
 *      * rule ON but this shelf of a chain is not powered: the locked slot is skipped as with the rule off.
 *  - The shelf's marks only live while it is powered and the rule is on: they are removed when it is depowered, broken (the
 *    block entity goes with them), or the rule is off (on the next time the shelf is touched).
 */
@Mixin(ShelfBlock.class)
public abstract class ShelfLockMixin {
	@Inject(method = "swapSingleItem", at = @At("HEAD"), cancellable = true)
	private static void pinned$singleSwap(ItemStack held, Player player, ShelfBlockEntity shelf, int shelfSlot, Inventory inventory, CallbackInfoReturnable<Boolean> cir) {
		PinStore.clearShelfLocks(shelf); // an unpowered shelf holds no marks
		if (PinStore.isPinnedServer(inventory, inventory.getSelectedSlot())) cir.setReturnValue(false);
	}

	/** Depowered (or the rule is off): the shelf forgets its marks. */
	@Inject(method = "neighborChanged", at = @At("TAIL"))
	private void pinned$depowered(BlockState state, Level level, BlockPos pos, Block neighbor, Orientation orientation, boolean movedByPiston, CallbackInfo ci) {
		if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof ShelfBlockEntity shelf)) return;
		if (!level.getBlockState(pos).getValue(ShelfBlock.POWERED) || !SlotRules.shelfLocksTravel()) PinStore.clearShelfLocks(shelf);
	}

	/** Remember which hotbar slot the loop in swapHotbar is working on. */
	@WrapOperation(
		method = "swapHotbar",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;removeItemNoUpdate(I)Lnet/minecraft/world/item/ItemStack;")
	)
	private ItemStack pinned$noteSlot(Inventory inventory, int slot, Operation<ItemStack> original, @Share("hotbarSlot") LocalIntRef current) {
		current.set(slot);
		return original.call(inventory, slot);
	}

	/** One hotbar slot against one shelf slot (the player's item was just taken out of the hotbar slot). */
	@WrapOperation(
		method = "swapHotbar",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/ShelfBlockEntity;swapItemNoUpdate(ILnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;")
	)
	private ItemStack pinned$swapPair(ShelfBlockEntity shelf, int shelfSlot, ItemStack placed, Operation<ItemStack> original,
		@Share("hotbarSlot") LocalIntRef current, @Local(argsOnly = true) Inventory inventory) {
		int hotbar = current.get();
		boolean carry = SlotRules.shelfLocksTravel() && shelf.getBlockState().getValue(ShelfBlock.POWERED);
		if (!carry) {
			PinStore.clearShelfLocks(shelf);
			// A locked hotbar slot is left alone (hand the item straight back: the slot ends up exactly as it was). In creative the
			// locks are inactive, so isPinnedServer is false there and the swap goes ahead.
			if (PinStore.isPinnedServer(inventory, hotbar)) return placed;
			return original.call(shelf, shelfSlot, placed);
		}
		// The marks use the STORED locks, so they keep following their items even while a creative player has them hidden.
		PinStore.claimShelf(shelf, inventory.player); // another player's marks are dropped first
		boolean hotbarLocked = PinStore.rawLock(inventory, hotbar);
		boolean shelfLocked = PinStore.shelfLock(shelf, shelfSlot);
		ItemStack removed = original.call(shelf, shelfSlot, placed);
		// Every pair swaps its marks, also when there is no item on either side (an empty slot can be locked too).
		PinStore.setShelfLock(shelf, shelfSlot, hotbarLocked);
		PinStore.setRawLock(inventory, hotbar, shelfLocked);
		return removed;
	}
}
