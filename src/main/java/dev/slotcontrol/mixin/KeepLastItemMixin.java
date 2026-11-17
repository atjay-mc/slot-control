package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rule "keep" (off by default): the last item of a locked, stackable stack in your hand can't be placed or used, so one item
 * always stays in the locked slot. Placing a block, throwing, eating and shooting all go through ItemStack.useOn / use. Runs on
 * client and server (the client uses the synced locks) so a refused placement isn't shown for a moment.
 */
@Mixin(ItemStack.class)
public abstract class KeepLastItemMixin {
	@Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
	private void pinned$keepOnUseOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		Player player = context.getPlayer();
		if (player != null && PinStore.keepsLastItem(player, context.getHand(), (ItemStack) (Object) this)) cir.setReturnValue(InteractionResult.FAIL);
	}

	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void pinned$keepOnUse(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (PinStore.keepsLastItem(player, hand, (ItemStack) (Object) this)) cir.setReturnValue(InteractionResult.FAIL);
	}
}
