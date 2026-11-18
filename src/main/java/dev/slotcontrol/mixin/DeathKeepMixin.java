package dev.slotcontrol.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.slotcontrol.PinStore;
import dev.slotcontrol.SlotRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Death with keepInventory off (only a dying player: other callers of dropAll are left alone) drops the whole inventory (Inventory.dropAll). With the "death" rule on, the items in locked slots
 * are set aside first and put back afterwards, so only the unlocked ones drop. SlotControl then carries them to the respawned
 * player (ServerPlayerEvents.COPY_FROM). Locks that are not active (creative, armor with the armor switch off) don't count.
 */
@Mixin(Inventory.class)
public abstract class DeathKeepMixin {
	@WrapMethod(method = "dropAll")
	private void pinned$keepLocked(Operation<Void> original) {
		Inventory inventory = (Inventory) (Object) this;
		if (!(inventory.player instanceof ServerPlayer) || !inventory.player.isDeadOrDying() || !SlotRules.deathKeepsLocked()) { original.call(); return; }
		ItemStack[] kept = new ItemStack[PinStore.LOCKABLE_INVENTORY_SLOTS];
		for (int i = 0; i < kept.length; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && PinStore.isPinnedServer(inventory, i)) {
				kept[i] = stack;
				inventory.setItem(i, ItemStack.EMPTY);
			}
		}
		try {
			original.call();
		} finally {
			for (int i = 0; i < kept.length; i++) if (kept[i] != null) inventory.setItem(i, kept[i]);
		}
	}
}
