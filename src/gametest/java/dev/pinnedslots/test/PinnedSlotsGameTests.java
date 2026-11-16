package dev.pinnedslots.test;

import dev.pinnedslots.PinItemData;
import dev.pinnedslots.PinStore;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Server-side rule tests for Pinned Slots. States: mode 0 = locked, 1 = disabled, 2 = frozen (see PinStore.toggle).
 * Run with `./gradlew runGameTest`. Each test builds a tiny setup in the empty 8x8x8 test structure.
 */
public class PinnedSlotsGameTests {
	private static final BlockPos SOURCE = new BlockPos(1, 3, 1), HOPPER = new BlockPos(1, 2, 1), DEST = new BlockPos(1, 1, 1);

	private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
		helper.setBlock(pos, Blocks.CHEST);
		return helper.getBlockEntity(pos, ChestBlockEntity.class);
	}

	/** chest (5 stone in slot 0) -> hopper -> empty chest; slot 0 gets `mode` set first. After the hopper has had time to
	 *  work, the source must hold `expectedSource` stone and the destination `expectedDest`. */
	private static void hopperRun(GameTestHelper helper, int mode, boolean fillBeforeMark, int expectedSource, int expectedDest) {
		ChestBlockEntity source = chest(helper, SOURCE);
		helper.setBlock(HOPPER, Blocks.HOPPER); // faces down by default
		ChestBlockEntity dest = chest(helper, DEST);
		if (fillBeforeMark) {
			source.setItem(0, new ItemStack(Items.STONE, 5));
			helper.assertTrue(PinStore.toggle(source, 0, mode, 1), "setting state " + mode + " on a filled slot");
		} else {
			helper.assertTrue(PinStore.toggle(source, 0, mode, 1), "setting state " + mode + " on an empty slot");
			source.setItem(0, new ItemStack(Items.STONE, 5)); // put the items in directly (a disabled slot refuses players)
		}
		helper.runAtTickTime(150, () -> {
			helper.assertValueEqual(source.getItem(0).getCount(), expectedSource, "stone left in the source slot");
			helper.assertValueEqual(dest.countItem(Items.STONE), expectedDest, "stone that reached the destination");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void lockedSlotKeepsLastItemUnderHopper(GameTestHelper helper) {
		hopperRun(helper, 0, true, 1, 4);
	}

	@GameTest(maxTicks = 200)
	public void frozenSlotIsNotDrainedByHopper(GameTestHelper helper) {
		hopperRun(helper, 2, true, 5, 0);
	}

	@GameTest(maxTicks = 200)
	public void disabledSlotIsNotDrainedByHopper(GameTestHelper helper) {
		hopperRun(helper, 1, false, 5, 0);
	}

	@GameTest(maxTicks = 200)
	public void unmarkedSlotIsFullyDrainedControl(GameTestHelper helper) {
		// Control for the three tests above: with no state set, the same setup really does move every item.
		ChestBlockEntity source = chest(helper, SOURCE);
		helper.setBlock(HOPPER, Blocks.HOPPER);
		ChestBlockEntity dest = chest(helper, DEST);
		source.setItem(0, new ItemStack(Items.STONE, 5));
		helper.runAtTickTime(150, () -> {
			helper.assertValueEqual(source.getItem(0).getCount(), 0, "stone left in the source slot");
			helper.assertValueEqual(dest.countItem(Items.STONE), 5, "stone that reached the destination");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 20)
	public void nothingCanBePlacedIntoADisabledSlot(GameTestHelper helper) {
		ChestBlockEntity c = chest(helper, SOURCE);
		ItemStack stone = new ItemStack(Items.STONE);
		helper.assertTrue(PinStore.toggle(c, 0, 1, 1), "disable an empty slot");
		helper.assertFalse(new Slot(c, 0, 0, 0).mayPlace(stone), "Slot.mayPlace on a disabled slot");
		helper.assertFalse(PinStore.canPlace(c, 0, stone), "hopper insert into a disabled slot");
		helper.assertTrue(new Slot(c, 1, 0, 0).mayPlace(stone), "a normal slot still accepts items");
		helper.assertTrue(PinStore.toggle(c, 0, 1, 2), "clear the disabled state");
		helper.assertTrue(new Slot(c, 0, 0, 0).mayPlace(stone), "accepts items again once cleared");
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void onlyAnEmptySlotCanBeDisabled(GameTestHelper helper) {
		ChestBlockEntity c = chest(helper, SOURCE);
		c.setItem(0, new ItemStack(Items.STONE, 3));
		helper.assertFalse(PinStore.toggle(c, 0, 1, 1), "disabling a filled slot must be refused");
		helper.assertFalse(PinStore.isBlockedServer(c, 0), "the slot must not be disabled");
		helper.assertTrue(PinStore.toggle(c, 0, 0, 1), "locking a filled slot is allowed");
		helper.assertTrue(PinStore.toggle(c, 0, 2, 1), "freezing a filled slot is allowed");
		helper.assertTrue(PinStore.isFrozenServer(c, 0), "frozen replaced locked");
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void lockedSlotHopperRules(GameTestHelper helper) {
		ChestBlockEntity c = chest(helper, SOURCE);
		c.setItem(0, new ItemStack(Items.STONE, 2));
		helper.assertTrue(PinStore.toggle(c, 0, 0, 1), "lock");
		helper.assertTrue(PinStore.canTake(c, 0), "a locked slot with 2 items can be drained by one");
		c.setItem(0, new ItemStack(Items.STONE, 1));
		helper.assertFalse(PinStore.canTake(c, 0), "the last item of a locked slot stays");
		helper.assertTrue(PinStore.canPlace(c, 0, new ItemStack(Items.STONE)), "a locked slot accepts matching items");
		helper.assertFalse(PinStore.canPlace(c, 0, new ItemStack(Items.DIRT)), "a locked slot refuses other items");
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void comparatorReadsDisabledSlotsAsFull(GameTestHelper helper) {
		ChestBlockEntity c = chest(helper, SOURCE);
		helper.assertValueEqual(AbstractContainerMenu.getRedstoneSignalFromContainer(c), 0, "empty chest signal");
		for (int i = 0; i < c.getContainerSize(); i++) {
			helper.assertTrue(PinStore.toggle(c, i, 1, 1), "disable slot " + i);
		}
		helper.assertValueEqual(AbstractContainerMenu.getRedstoneSignalFromContainer(c), 15, "signal with every slot disabled");
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void shulkerItemDataRoundTrips(GameTestHelper helper) {
		CustomData data = PinItemData.with(null, 5L, 6L, 7L);
		helper.assertTrue(data != null, "masks produce custom_data");
		long[] read = PinItemData.read(data);
		helper.assertTrue(read[0] == 5L && read[1] == 6L && read[2] == 7L, "masks read back unchanged");
		// Another mod's custom_data on the same item must survive, and clearing the masks must remove only our entry.
		CompoundTag other = new CompoundTag();
		other.putInt("other_mod", 42);
		CustomData merged = PinItemData.with(CustomData.of(other), 1L, 0L, 0L);
		helper.assertTrue(merged != null && merged.copyTag().getIntOr("other_mod", 0) == 42, "other custom_data kept");
		CustomData cleared = PinItemData.with(merged, 0L, 0L, 0L);
		helper.assertTrue(cleared != null && cleared.copyTag().getIntOr("other_mod", 0) == 42
			&& !cleared.copyTag().contains("pinned_slots"), "our entry removed, the other data kept");
		helper.assertTrue(PinItemData.with(null, 0L, 0L, 0L) == null, "nothing set and no other data gives no component");
		helper.succeed();
	}
}
