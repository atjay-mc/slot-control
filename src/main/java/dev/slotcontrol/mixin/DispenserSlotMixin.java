package dev.slotcontrol.mixin;

import dev.slotcontrol.PinStore;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Dispensers and droppers (Dropper extends Dispenser) pick a random non-empty slot to fire.
 * BLOCKED slots are never picked; LOCKED slots are never fired down to zero (the last item stays).
 */
@Mixin(DispenserBlockEntity.class)
public abstract class DispenserSlotMixin {
	@Inject(method = "getRandomSlot", at = @At("HEAD"), cancellable = true)
	private void pinned$skipPinned(RandomSource random, CallbackInfoReturnable<Integer> cir) {
		DispenserBlockEntity self = (DispenserBlockEntity) (Object) this;
		self.unpackLootTable(null);
		int chosen = -1;
		int odds = 1;
		for (int i = 0; i < self.getContainerSize(); i++) {
			ItemStack stack = self.getItem(i);
			if (stack.isEmpty()) continue;
			if (PinStore.isBlockedHolder(self, i) || PinStore.isFrozenHolder(self, i)) continue;
			if (PinStore.isPinnedHolder(self, i) && stack.getCount() <= 1) continue;
			if (random.nextInt(odds++) == 0) chosen = i; // same uniform pick as vanilla
		}
		cir.setReturnValue(chosen);
	}
}
