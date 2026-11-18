package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slotcontrol.PinStore;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Q (drop key, no screen open) on a locked selected slot: one item is dropped while more than one is left, Ctrl+Q drops all but
 * the last item, and the last item can't be dropped (one item always stays). Only while the "keep" rule is on; off is vanilla. With the "hold" rule on, nothing can be dropped from a locked slot.
 */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
	@Shadow @Final public Player player;
	@Shadow private int selected;

	@WrapMethod(method = "removeFromSelected")
	private ItemStack pinned$keepLastItem(boolean all, Operation<ItemStack> original) {
		Inventory self = (Inventory) (Object) this;
		if (!PinStore.isPinned(player, self, selected)) return original.call(all);
		if (PinStore.holdRule(player)) return ItemStack.EMPTY; // rule "hold": nothing leaves
		if (!PinStore.keepRule(player)) return original.call(all); // rule "keep" off: vanilla
		ItemStack stack = self.getItem(selected);
		if (stack.getCount() <= 1) return ItemStack.EMPTY;
		if (!all) return original.call(false); // one item, and more than one is left
		ItemStack kept = stack.split(1); // set one item aside, drop the rest, put the one back
		try {
			return original.call(true);
		} finally {
			ItemStack now = self.getItem(selected);
			if (now.isEmpty()) self.setItem(selected, kept);
			else now.grow(1);
		}
	}
}
