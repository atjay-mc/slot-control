package dev.slotcontrol.mixin;

import dev.slotcontrol.PinItemData;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shulker boxes keep their pins on the item, inside the vanilla minecraft:custom_data component (so the item stays
 * valid if this mod is removed). Breaking/picking writes the masks (or removes a stale entry); placing reads them back.
 * The item's custom_data is read straight from the patch, not through the implicit-component getter, so other mods'
 * custom_data is NOT consumed from the block entity and survives a place/break round trip.
 */
@Mixin(BlockEntity.class)
public abstract class ShulkerPinComponentsMixin {
	@Inject(method = "collectImplicitComponents", at = @At("TAIL"))
	private void pinned$save(DataComponentMap.Builder components, CallbackInfo ci) {
		if (!((Object) this instanceof ShulkerBoxBlockEntity be)) return;
		CustomData existing = be.components().get(DataComponents.CUSTOM_DATA); // may hold a stale pin entry
		long[] m = PinItemData.masks((AttachmentTarget) be);
		CustomData merged = PinItemData.with(existing, m[0], m[1], m[2]); // removes the entry when no pins are set
		if (existing != null || merged != null) components.set(DataComponents.CUSTOM_DATA, merged);
	}

	@Inject(method = "applyComponents", at = @At("TAIL"))
	private void pinned$load(DataComponentMap prototype, DataComponentPatch patch, CallbackInfo ci) {
		if (!((Object) this instanceof ShulkerBoxBlockEntity be)) return;
		PinItemData.load((AttachmentTarget) be, PatchedDataComponentMap.fromPatch(prototype, patch).get(DataComponents.CUSTOM_DATA));
	}
}
