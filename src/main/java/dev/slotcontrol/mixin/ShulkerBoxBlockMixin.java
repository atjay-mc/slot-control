package dev.slotcontrol.mixin;

import dev.slotcontrol.PinItemData;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The shulker loot table only copies a fixed list of components (name, contents, lock, loot),
 * so the pins are added to the dropped box here (the same stamping as ShulkerPinComponentsMixin uses).
 */
@Mixin(ShulkerBoxBlock.class)
public abstract class ShulkerBoxBlockMixin {
	@Inject(method = "getDrops", at = @At("RETURN"))
	private void pinned$copyPins(BlockState state, LootParams.Builder params, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ShulkerBoxBlockEntity be)) return;
		for (ItemStack stack : cir.getReturnValue()) {
			if (stack.getItem() == state.getBlock().asItem()) PinItemData.stampItem(stack, (AttachmentTarget) be); // the box itself, not its contents
		}
	}
}
