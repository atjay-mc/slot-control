package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import dev.slotcontrol.SlotRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hopper rule "locked slots output first" (switch "output", default off). A hopper that has locked slots first tries to
 * send one item from the surplus of a locked slot (the items above its reference item) to the container it faces. If that
 * works, that is this tick's move. If not (nothing there, full, refused) vanilla goes on as usual, so the hopper drains
 * its other slots, and pulling hoppers may take the surplus (see PinStore.lockedOutputWins).
 * require = 0: a mod such as Lithium may replace this path.
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperOutputFirstMixin {
	@Shadow
	private static Container getAttachedContainer(Level level, BlockPos pos, HopperBlockEntity hopper) {
		throw new AssertionError();
	}

	@Inject(method = "ejectItems", at = @At("HEAD"), cancellable = true, require = 0)
	private static void pinned$lockedFirst(Level level, BlockPos pos, HopperBlockEntity hopper, CallbackInfoReturnable<Boolean> cir) {
		if (!SlotRules.hopperOutputFirst()) return;
		long locked = PinStore.mask(hopper, 0);
		if (locked == 0L) return;
		Container target = getAttachedContainer(level, pos, hopper);
		if (target == null) return;
		Direction side = hopper.getBlockState().getValue(HopperBlock.FACING).getOpposite();
		for (int slot = 0; slot < hopper.getContainerSize() && slot < 64; slot++) {
			if ((locked >>> slot & 1L) == 0 || hopper.getItem(slot).getCount() <= 1) continue; // only the surplus, never the reference
			ItemStack original = hopper.getItem(slot).copy();
			ItemStack left = HopperBlockEntity.addItem(hopper, target, hopper.removeItem(slot, 1), side);
			if (left.isEmpty()) {
				target.setChanged();
				cir.setReturnValue(true);
				return;
			}
			hopper.setItem(slot, original); // not accepted: put it back, try the next locked slot, then vanilla
		}
	}
}
