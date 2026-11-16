package dev.pinnedslots.test;

import dev.pinnedslots.PinStore;
import dev.pinnedslots.PinnedRules;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * The same rule checks for every supported container, plus toggle semantics, the rules switches, comparators and
 * dropper/dispenser firing. States: mode 0 = locked, 1 = disabled, 2 = frozen (PinStore.toggle).
 */
public class PinnedSlotsContainerTests {
	private static final BlockPos P = new BlockPos(1, 2, 1);

	private static ItemStack stone(int n) { return new ItemStack(Items.STONE, n); }

	/** Locked, frozen and disabled behaviour of slots 0 and 1 of any pinnable container. */
	private static void checkRules(GameTestHelper h, Container c, String name) {
		// --- locked: the last item stays, only matching items go in
		c.setItem(0, stone(2));
		h.assertTrue(PinStore.supports(c, 0), name + ": slot is supported");
		h.assertTrue(PinStore.toggle(c, 0, 0, 1), name + ": lock");
		h.assertTrue(PinStore.isPinnedServer(c, 0), name + ": lock is stored");
		h.assertTrue(PinStore.canTake(c, 0), name + ": 2 items in a locked slot can be taken from");
		c.setItem(0, stone(1));
		h.assertFalse(PinStore.canTake(c, 0), name + ": the last item of a locked slot stays");
		h.assertTrue(PinStore.canPlace(c, 0, stone(1)), name + ": a locked slot accepts the same item");
		h.assertFalse(PinStore.canPlace(c, 0, new ItemStack(Items.DIRT)), name + ": a locked slot refuses a different item");
		h.assertTrue(PinStore.mask(c, 0) == 1L, name + ": locked mask has only bit 0");
		// --- frozen replaces locked: nothing in, nothing out
		h.assertTrue(PinStore.toggle(c, 0, 2, 1), name + ": freeze");
		h.assertTrue(PinStore.isFrozenServer(c, 0) && !PinStore.isPinnedServer(c, 0), name + ": frozen replaces locked");
		h.assertFalse(PinStore.canTake(c, 0), name + ": frozen slot can't be taken from");
		h.assertFalse(PinStore.canPlace(c, 0, stone(1)), name + ": frozen slot can't be added to");
		h.assertTrue(PinStore.toggle(c, 0, 2, 2), name + ": clear frozen");
		h.assertTrue(PinStore.canTake(c, 0), name + ": normal again after clearing");
		// --- disabled: only an empty slot can be disabled; then nothing in, nothing out
		h.assertFalse(PinStore.toggle(c, 0, 1, 1), name + ": a filled slot can't be disabled");
		c.setItem(1, net.minecraft.world.item.ItemStack.EMPTY);
		h.assertTrue(PinStore.toggle(c, 1, 1, 1), name + ": disable an empty slot");
		c.setItem(1, stone(3)); // put items in directly, as a hopper or command could
		h.assertFalse(PinStore.canTake(c, 1), name + ": disabled slot can't be taken from by hoppers");
		h.assertFalse(PinStore.canPlace(c, 1, stone(1)), name + ": disabled slot can't be added to");
		h.assertTrue(PinStore.mask(c, 1) == 2L, name + ": disabled mask has only bit 1");
		h.assertTrue(PinStore.toggle(c, 1, 1, 2), name + ": clear disabled");
		h.assertTrue(PinStore.mask(c, 1) == 0L && PinStore.mask(c, 0) == 0L && PinStore.mask(c, 2) == 0L, name + ": all masks empty again");
	}

	@GameTest(maxTicks = 20)
	public void chestRules(GameTestHelper h) {
		h.setBlock(P, Blocks.CHEST);
		checkRules(h, h.getBlockEntity(P, ChestBlockEntity.class), "chest");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void barrelRules(GameTestHelper h) {
		h.setBlock(P, Blocks.BARREL);
		checkRules(h, h.getBlockEntity(P, BarrelBlockEntity.class), "barrel");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void hopperRules(GameTestHelper h) {
		h.setBlock(P, Blocks.HOPPER);
		checkRules(h, h.getBlockEntity(P, HopperBlockEntity.class), "hopper");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void dropperRules(GameTestHelper h) {
		h.setBlock(P, Blocks.DROPPER);
		checkRules(h, h.getBlockEntity(P, DropperBlockEntity.class), "dropper");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void dispenserRules(GameTestHelper h) {
		h.setBlock(P, Blocks.DISPENSER);
		checkRules(h, h.getBlockEntity(P, DispenserBlockEntity.class), "dispenser");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void placedShulkerBoxRules(GameTestHelper h) {
		h.setBlock(P, Blocks.SHULKER_BOX);
		checkRules(h, h.getBlockEntity(P, ShulkerBoxBlockEntity.class), "shulker box");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void hopperMinecartRules(GameTestHelper h) {
		MinecartHopper cart = h.spawn(EntityTypes.HOPPER_MINECART, P);
		checkRules(h, cart, "hopper minecart");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void doubleChestPinsTheRightHalf(GameTestHelper h) {
		ChestBlockEntity first = chest(h, new BlockPos(1, 2, 1)), second = chest(h, new BlockPos(3, 2, 1));
		CompoundContainer both = new CompoundContainer(first, second);
		h.assertTrue(PinStore.toggle(both, 30, 0, 1), "lock slot 30 of the combined container");
		h.assertTrue(PinStore.isPinnedServer(second, 3), "slot 30 is slot 3 of the second half");
		h.assertFalse(PinStore.isPinnedServer(first, 3), "the first half is untouched");
		h.assertTrue(PinStore.toggle(both, 4, 2, 1), "freeze slot 4 of the combined container");
		h.assertTrue(PinStore.isFrozenServer(first, 4) && !PinStore.isFrozenServer(second, 4), "slot 4 is in the first half");
		h.succeed();
	}

	private static ChestBlockEntity chest(GameTestHelper h, BlockPos pos) {
		h.setBlock(pos, Blocks.CHEST);
		return h.getBlockEntity(pos, ChestBlockEntity.class);
	}

	@GameTest(maxTicks = 20)
	public void toggleSemantics(GameTestHelper h) {
		ChestBlockEntity c = chest(h, P);
		h.assertTrue(PinStore.toggle(c, 0, 0, 1), "set on");
		h.assertTrue(PinStore.toggle(c, 0, 0, 1), "set on again is a no-op that still succeeds");
		h.assertTrue(PinStore.isPinnedServer(c, 0), "still locked");
		h.assertTrue(PinStore.toggle(c, 0, 0, 0), "value 0 toggles");
		h.assertFalse(PinStore.isPinnedServer(c, 0), "toggled off");
		h.assertTrue(PinStore.toggle(c, 0, 0, 2), "set off when already off succeeds");
		// states exclude each other (slot 1 is empty so it can be disabled)
		h.assertTrue(PinStore.toggle(c, 1, 0, 1), "lock slot 1");
		h.assertTrue(PinStore.toggle(c, 1, 1, 1), "disable replaces lock");
		h.assertTrue(PinStore.isBlockedServer(c, 1) && !PinStore.isPinnedServer(c, 1), "only disabled");
		h.assertTrue(PinStore.toggle(c, 1, 2, 1), "freeze replaces disabled");
		h.assertTrue(PinStore.isFrozenServer(c, 1) && !PinStore.isBlockedServer(c, 1), "only frozen");
		h.assertFalse(PinStore.toggle(c, 0, 3, 1), "unknown state is refused");
		h.assertFalse(PinStore.toggle(c, 0, -1, 1), "negative state is refused");
		h.assertFalse(PinStore.supports(new SimpleContainer(9), 0), "a plain container is not pinnable");
		h.assertFalse(PinStore.toggle(new SimpleContainer(9), 0, 0, 1), "toggling an unsupported container is refused");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void rulesSwitchesTurnStatesOff(GameTestHelper h) {
		try {
			ChestBlockEntity c = chest(h, P);
			c.setItem(0, stone(1));
			h.assertTrue(PinStore.toggle(c, 0, 0, 1), "lock while the rule is on");
			h.assertFalse(PinStore.canTake(c, 0), "locked slot keeps its last item");
			PinnedRules.set(false, true, true);
			h.assertTrue(PinStore.canTake(c, 0), "with the lock rule off the mark is ignored");
			h.assertFalse(PinStore.isPinnedServer(c, 0), "and reads as not locked");
			h.assertFalse(PinStore.toggle(c, 1, 0, 1), "a state that is turned off can't be set");
			PinnedRules.set(true, true, true);
			h.assertFalse(PinStore.canTake(c, 0), "turning the rule back on restores the kept mark");
			PinnedRules.set(true, false, false);
			h.assertFalse(PinStore.toggle(c, 1, 1, 1), "disable rule off");
			h.assertFalse(PinStore.toggle(c, 1, 2, 1), "freeze rule off");
			h.assertTrue(PinStore.toggle(c, 0, 0, 2), "clearing is always allowed");
			h.succeed();
		} finally {
			PinnedRules.set(true, true, true);
		}
	}

	@GameTest(maxTicks = 20)
	public void comparatorRules(GameTestHelper h) {
		ChestBlockEntity c = chest(h, P);
		c.setItem(0, stone(64));
		int vanilla = AbstractContainerMenu.getRedstoneSignalFromContainer(c);
		h.assertTrue(PinStore.toggle(c, 0, 0, 1), "lock");
		h.assertValueEqual(AbstractContainerMenu.getRedstoneSignalFromContainer(c), vanilla, "locked slots read normally");
		h.assertTrue(PinStore.toggle(c, 0, 2, 1), "freeze");
		h.assertValueEqual(AbstractContainerMenu.getRedstoneSignalFromContainer(c), vanilla, "frozen slots read their real contents");
		h.assertTrue(PinStore.toggle(c, 1, 1, 1), "disable an empty slot");
		h.assertTrue(AbstractContainerMenu.getRedstoneSignalFromContainer(c) > vanilla, "a disabled slot reads as full, raising the signal");
		h.succeed();
	}

	/** Droppers and dispensers share getRandomSlot: disabled, frozen and the last item of a locked slot are never picked. */
	private static void checkFiring(GameTestHelper h, net.minecraft.world.level.block.entity.DispenserBlockEntity d, String name) {
		RandomSource random = RandomSource.create();
		h.assertTrue(PinStore.toggle(d, 0, 1, 1), name + ": disable slot 0");
		d.setItem(0, stone(5));
		h.assertTrue(PinStore.toggle(d, 1, 2, 1), name + ": freeze slot 1");
		d.setItem(1, stone(5));
		h.assertTrue(PinStore.toggle(d, 2, 0, 1), name + ": lock slot 2");
		d.setItem(2, stone(1));
		for (int i = 0; i < 20; i++) {
			h.assertValueEqual(d.getRandomSlot(random), -1, name + ": nothing may fire (disabled, frozen, last locked item)");
		}
		d.setItem(3, new ItemStack(Items.DIRT, 2)); // a normal slot
		for (int i = 0; i < 20; i++) {
			h.assertValueEqual(d.getRandomSlot(random), 3, name + ": only the normal slot fires");
		}
		d.setItem(2, stone(2)); // locked slot with more than one item may fire
		boolean sawLocked = false;
		for (int i = 0; i < 100 && !sawLocked; i++) sawLocked = d.getRandomSlot(random) == 2;
		h.assertTrue(sawLocked, name + ": a locked slot with 2 items can fire");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void dropperFiringRules(GameTestHelper h) {
		h.setBlock(P, Blocks.DROPPER);
		checkFiring(h, h.getBlockEntity(P, DropperBlockEntity.class), "dropper");
	}

	@GameTest(maxTicks = 20)
	public void dispenserFiringRules(GameTestHelper h) {
		h.setBlock(P, Blocks.DISPENSER);
		checkFiring(h, h.getBlockEntity(P, DispenserBlockEntity.class), "dispenser");
	}
}
