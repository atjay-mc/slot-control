package dev.slotcontrol.mixin;

import dev.slotcontrol.ContainerKind;
import dev.slotcontrol.SlotRules;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rule "fill unfinished stacks first" (switch "stack", one switch for all containers with slots except the crafter, default on). Vanilla puts an item into the
 * FIRST slot that can take it, empty or not, so an unfinished stack further along is ignored while an earlier slot is empty.
 * With the rule on, the item is first merged into unfinished stacks of the same item (in slot order),
 * and only what is left goes the vanilla way (the first empty slot). It covers everything that inserts through
 * HopperBlockEntity.addItem: hoppers, droppers and dispensers. Locks, disabled and frozen slots still apply because
 * vanilla's own checks are used for each move. require = 0: a mod such as Lithium may replace this path.
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperFillMixin {
	@Shadow
	private static ItemStack tryMoveInItem(Container source, Container destination, ItemStack stack, int slot, Direction direction) {
		throw new AssertionError();
	}

	@Inject(
		method = "addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/item/ItemStack;",
		at = @At("HEAD"), cancellable = true, require = 0
	)
	private static void pinned$stacksFirst(Container source, Container destination, ItemStack stack, Direction direction, CallbackInfoReturnable<ItemStack> cir) {
		ContainerKind kind = ContainerKind.of(destination);
		if (kind == null || !kind.isStackFillTarget() || !SlotRules.fillStacksFirst() || stack.isEmpty()) return;
		int[] slots = destination instanceof WorldlyContainer worldly && direction != null
			? worldly.getSlotsForFace(direction)
			: java.util.stream.IntStream.range(0, destination.getContainerSize()).toArray();
		ItemStack remaining = stack;
		for (int slot : slots) { // unfinished stacks of the same item first
			if (remaining.isEmpty()) break;
			ItemStack current = destination.getItem(slot);
			if (!current.isEmpty() && ItemStack.isSameItemSameComponents(current, remaining) && current.getCount() < current.getMaxStackSize()) {
				remaining = tryMoveInItem(source, destination, remaining, slot, direction);
			}
		}
		for (int slot : slots) { // then vanilla's order for what is left
			if (remaining.isEmpty()) break;
			remaining = tryMoveInItem(source, destination, remaining, slot, direction);
		}
		cir.setReturnValue(remaining);
	}
}
