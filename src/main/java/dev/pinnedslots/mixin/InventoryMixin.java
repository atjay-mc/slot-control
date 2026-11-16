package dev.pinnedslots.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.pinnedslots.PinStore;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Q (drop key, no screen open): a pinned selected slot drops nothing. */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
	@Shadow @Final public Player player;
	@Shadow private int selected;

	@WrapMethod(method = "removeFromSelected")
	private ItemStack pinned$noDrop(boolean all, Operation<ItemStack> original) {
		if (PinStore.isPinned(player, (Inventory) (Object) this, selected)) return ItemStack.EMPTY;
		return original.call(all);
	}
}
