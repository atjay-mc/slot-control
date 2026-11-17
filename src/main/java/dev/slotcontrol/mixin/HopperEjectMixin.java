package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.slotcontrol.PinStore;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A hopper pushing items OUT of its own slots does not ask canTakeItem in vanilla, so the pinned-slot rules
 * for the hopper's own inventory are applied here: a BLOCKED slot is never emptied, a LOCKED slot keeps its last item.
 * (require = 0: a mod such as Lithium may replace this path; then only the pull/insert rules apply to the hopper.)
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperEjectMixin {
	@WrapOperation(
		method = "ejectItems",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;getItem(I)Lnet/minecraft/world/item/ItemStack;"),
		require = 0, // Lithium may replace this path; the pull/insert rules still apply then
		expect = 1   // but on vanilla a missing match is reported by Mixin instead of failing silently
	)
	private static ItemStack pinned$keepPinned(HopperBlockEntity self, int slot, Operation<ItemStack> original) {
		ItemStack stack = original.call(self, slot);
		if (PinStore.isBlockedHolder(self, slot) || PinStore.isFrozenHolder(self, slot)) return ItemStack.EMPTY;
		if (PinStore.isPinnedHolder(self, slot) && stack.getCount() <= 1) return ItemStack.EMPTY;
		return stack;
	}
}
