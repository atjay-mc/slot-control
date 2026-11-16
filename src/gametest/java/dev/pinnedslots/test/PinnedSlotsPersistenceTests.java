package dev.pinnedslots.test;

import dev.pinnedslots.PinItemData;
import dev.pinnedslots.PinStore;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/** Pins saved with the world, and shulker-box pins travelling on the dropped / placed item. */
public class PinnedSlotsPersistenceTests {
	private static final BlockPos P = new BlockPos(1, 2, 1), Q = new BlockPos(4, 2, 1);

	@GameTest(maxTicks = 20)
	public void chestPinsSurviveSaveAndLoad(GameTestHelper h) {
		h.setBlock(P, Blocks.CHEST);
		ChestBlockEntity chest = h.getBlockEntity(P, ChestBlockEntity.class);
		chest.setItem(0, new ItemStack(Items.STONE, 3));
		h.assertTrue(PinStore.toggle(chest, 0, 0, 1), "lock slot 0");
		h.assertTrue(PinStore.toggle(chest, 1, 1, 1), "disable slot 1");
		h.assertTrue(PinStore.toggle(chest, 2, 2, 1), "freeze slot 2");

		CompoundTag saved = chest.saveWithFullMetadata(h.getLevel().registryAccess());
		BlockEntity loaded = BlockEntity.loadStatic(h.absolutePos(P), h.getBlockState(P), saved, h.getLevel().registryAccess());
		h.assertTrue(loaded instanceof ChestBlockEntity, "the saved chest loads back as a chest");
		h.assertTrue(PinStore.isPinnedServer((ChestBlockEntity) loaded, 0), "locked slot persisted");
		h.assertTrue(PinStore.isBlockedServer((ChestBlockEntity) loaded, 1), "disabled slot persisted");
		h.assertTrue(PinStore.isFrozenServer((ChestBlockEntity) loaded, 2), "frozen slot persisted");
		h.assertFalse(PinStore.isPinnedServer((ChestBlockEntity) loaded, 3), "other slots stay normal");
		h.succeed();
	}

	private static ItemStack dropOf(GameTestHelper h, ShulkerBoxBlockEntity be) {
		List<ItemStack> drops = Block.getDrops(h.getBlockState(P), h.getLevel(), h.absolutePos(P), be);
		for (ItemStack s : drops) if (s.is(Items.SHULKER_BOX)) return s;
		h.fail("the broken shulker box dropped no shulker box item");
		return ItemStack.EMPTY;
	}

	@GameTest(maxTicks = 20)
	public void shulkerPinsTravelWithTheItem(GameTestHelper h) {
		h.setBlock(P, Blocks.SHULKER_BOX);
		ShulkerBoxBlockEntity be = h.getBlockEntity(P, ShulkerBoxBlockEntity.class);
		h.assertTrue(PinStore.toggle(be, 0, 0, 1), "lock slot 0");
		h.assertTrue(PinStore.toggle(be, 1, 2, 1), "freeze slot 1");
		h.assertTrue(PinStore.toggle(be, 2, 1, 1), "disable slot 2");

		ItemStack item = dropOf(h, be);
		long[] masks = PinItemData.read(item.get(DataComponents.CUSTOM_DATA));
		h.assertTrue(masks[0] == 1L && masks[2] == 2L && masks[1] == 4L, "the dropped item carries locked=bit0, frozen=bit1, disabled=bit2");

		h.setBlock(Q, Blocks.SHULKER_BOX);
		ShulkerBoxBlockEntity placed = h.getBlockEntity(Q, ShulkerBoxBlockEntity.class);
		h.assertFalse(PinStore.isPinnedServer(placed, 0), "a fresh box has no pins");
		placed.applyComponentsFromItemStack(item);
		h.assertTrue(PinStore.isPinnedServer(placed, 0), "locked slot restored when placed");
		h.assertTrue(PinStore.isFrozenServer(placed, 1), "frozen slot restored when placed");
		h.assertTrue(PinStore.isBlockedServer(placed, 2), "disabled slot restored when placed");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void unpinnedShulkerDropsCleanItem(GameTestHelper h) {
		h.setBlock(P, Blocks.SHULKER_BOX);
		ShulkerBoxBlockEntity be = h.getBlockEntity(P, ShulkerBoxBlockEntity.class);
		ItemStack plain = dropOf(h, be);
		long[] none = PinItemData.read(plain.get(DataComponents.CUSTOM_DATA));
		h.assertTrue(none[0] == 0L && none[1] == 0L && none[2] == 0L, "a box with no pins drops an item without pin data");

		// pin then fully unpin: no stale entry may stay on the dropped item (it would stop empty boxes from stacking)
		h.assertTrue(PinStore.toggle(be, 0, 0, 1), "lock");
		h.assertTrue(PinStore.toggle(be, 0, 0, 2), "unlock");
		ItemStack after = dropOf(h, be);
		h.assertTrue(after.get(DataComponents.CUSTOM_DATA) == null || !after.get(DataComponents.CUSTOM_DATA).copyTag().contains("pinned_slots"),
			"no stale pinned_slots entry after unpinning");
		h.succeed();
	}
}
