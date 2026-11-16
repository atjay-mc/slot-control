package dev.pinnedslots.client.mixin;

import dev.pinnedslots.PinStore;
import dev.pinnedslots.client.PinnedConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Colors pinned hotbar slots on the in-game HUD (behind the item). seed 1-9 = hotbar slots 0-8. */
@Mixin(Hud.class)
public abstract class HudMixin {
	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void pinned$hotbarBackground(GuiGraphicsExtractor graphics, int x, int y, DeltaTracker delta,
			Player player, ItemStack stack, int seed, CallbackInfo ci) {
		if (seed >= 1 && seed <= 9 && PinStore.isPinned(player, player.getInventory(), seed - 1)) {
			graphics.fill(x, y, x + 16, y + 16, PinnedConfig.color());
		}
	}
}
