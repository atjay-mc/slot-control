package dev.slotcontrol.client.mixin;

import dev.slotcontrol.PinStore;
import dev.slotcontrol.client.SlotConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Colors locked slots on the in-game HUD (behind the item). The HUD numbers the slots it draws with a seed: 1-9 are hotbar
 * slots 0-8, and 10 is the offhand item (drawn beside the hotbar, and only when it holds something).
 */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void pinned$hotbarBackground(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker delta,
			Player player, ItemStack stack, int seed, CallbackInfo ci) {
		int slot = seed >= 1 && seed <= 9 ? seed - 1 : seed == 10 ? PinStore.OFFHAND_SLOT : -1;
		if (slot >= 0 && PinStore.isPinned(player, player.getInventory(), slot)) {
			graphics.fill(x, y, x + 16, y + 16, SlotConfig.color());
		}
	}
}
