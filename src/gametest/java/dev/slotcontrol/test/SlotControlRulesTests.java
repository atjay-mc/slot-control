package dev.slotcontrol.test;

import dev.slotcontrol.ContainerKind;
import dev.slotcontrol.PinStore;
import dev.slotcontrol.SlotRules;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/** The per-container switches (SlotRules), the comparator rule per kind, and the /slotcontrol command. */
public class SlotControlRulesTests {
	private static final BlockPos P = new BlockPos(1, 2, 1);

	@GameTest(maxTicks = 20)
	public void containerKindsAreRecognised(GameTestHelper h) {
		h.setBlock(P, Blocks.CHEST);
		h.assertTrue(ContainerKind.of(h.getBlockEntity(P, ChestBlockEntity.class)) == ContainerKind.CHEST, "chest");
		h.setBlock(P, Blocks.TRAPPED_CHEST);
		h.assertTrue(ContainerKind.of(h.getBlockEntity(P, ChestBlockEntity.class)) == ContainerKind.CHEST, "trapped chest counts as chest");
		h.setBlock(P, Blocks.BARREL);
		h.assertTrue(ContainerKind.of(h.getBlockEntity(P, BarrelBlockEntity.class)) == ContainerKind.BARREL, "barrel");
		h.setBlock(P, Blocks.HOPPER);
		h.assertTrue(ContainerKind.of(h.getBlockEntity(P, HopperBlockEntity.class)) == ContainerKind.HOPPER, "hopper");
		h.setBlock(P, Blocks.DROPPER);
		h.assertTrue(ContainerKind.of(h.getBlockEntity(P, DropperBlockEntity.class)) == ContainerKind.DROPPER, "dropper is not a dispenser");
		h.setBlock(P, Blocks.DISPENSER);
		h.assertTrue(ContainerKind.of(h.getBlockEntity(P, DispenserBlockEntity.class)) == ContainerKind.DISPENSER, "dispenser");
		h.setBlock(P, Blocks.SHULKER_BOX);
		h.assertTrue(ContainerKind.of(h.getBlockEntity(P, ShulkerBoxBlockEntity.class)) == ContainerKind.SHULKER_BOX, "shulker box");
		MinecartHopper cart = h.spawn(EntityTypes.HOPPER_MINECART, new BlockPos(2, 2, 2));
		h.assertTrue(ContainerKind.of(cart) == ContainerKind.HOPPER, "hopper minecart counts as hopper");
		h.assertTrue(ContainerKind.of(new net.minecraft.world.SimpleContainer(3)) == null, "anything else has no kind");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void switchesAreSeparatePerContainer(GameTestHelper h) {
		try {
			h.setBlock(P, Blocks.BARREL);
			h.setBlock(new BlockPos(3, 2, 1), Blocks.CHEST);
			BarrelBlockEntity barrel = h.getBlockEntity(P, BarrelBlockEntity.class);
			ChestBlockEntity chest = h.getBlockEntity(new BlockPos(3, 2, 1), ChestBlockEntity.class);
			h.assertTrue(PinStore.toggle(barrel, 0, 0, 1), "barrel lock on by default");
			SlotRules.set(ContainerKind.BARREL, SlotRules.LOCK, false);
			h.assertFalse(PinStore.isPinnedServer(barrel, 0), "a barrel's marks are ignored once barrel locking is off");
			h.assertFalse(PinStore.toggle(barrel, 1, 0, 1), "barrels can't be locked any more");
			h.assertTrue(PinStore.toggle(chest, 0, 0, 1), "chests still can");
			SlotRules.set(ContainerKind.CHEST, SlotRules.FREEZE, false);
			h.assertFalse(PinStore.toggle(chest, 1, 2, 1), "chest freezing off");
			h.assertTrue(PinStore.toggle(barrel, 2, 2, 1), "barrel freezing unaffected");
			h.assertTrue(PinStore.toggle(chest, 1, 1, 1), "chest disabling unaffected");
			SlotRules.set(ContainerKind.BARREL, SlotRules.LOCK, true);
			h.assertTrue(PinStore.isPinnedServer(barrel, 0), "turning it back on restores the kept mark");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	@GameTest(maxTicks = 20)
	public void playerInventoryOnlyHasLock(GameTestHelper h) {
		try {
			h.assertTrue(SlotRules.enabled(ContainerKind.PLAYER, 0), "lock is on for the player inventory");
			h.assertFalse(SlotRules.enabled(ContainerKind.PLAYER, 1), "disabled slots don't exist there");
			h.assertFalse(SlotRules.enabled(ContainerKind.PLAYER, 2), "frozen slots don't exist there");
			h.assertFalse(SlotRules.set(ContainerKind.PLAYER, SlotRules.REDSTONE, true), "no comparator rule for the player inventory");
			SlotRules.set(ContainerKind.PLAYER, SlotRules.LOCK, false);
			h.assertFalse(SlotRules.enabled(ContainerKind.PLAYER, 0), "lock can be turned off for it");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	/** Crafters are not handled any more: a lock an older version saved on one is ignored, so hoppers take from it as in vanilla. */
	@GameTest(maxTicks = 20)
	public void oldMarksOnACrafterAreIgnored(GameTestHelper h) {
		h.setBlock(P, Blocks.CRAFTER);
		CrafterBlockEntity crafter = h.getBlockEntity(P, CrafterBlockEntity.class);
		crafter.setItem(0, new ItemStack(Items.STONE, 1));
		crafter.setAttached(PinStore.PINS, 1L); // a lock on slot 0, as the old version stored it
		h.assertTrue(ContainerKind.of(crafter) == null, "a crafter is not a handled kind");
		h.assertFalse(PinStore.isPinnedHolder(crafter, 0), "the old lock is ignored");
		h.assertTrue(PinStore.canTake(crafter, 0), "a hopper can take the last item, as in vanilla");
		h.succeed();
	}

	/** A hopper with a locked slot sends the surplus to the container it faces first, and hoppers pulling from it can't take it meanwhile. */
	@GameTest(maxTicks = 20)
	public void lockedHopperSendsItsSurplusToTheOutputFirst(GameTestHelper h) {
		try {
			h.assertFalse(SlotRules.hopperOutputFirst(), "off by default");
			SlotRules.set(ContainerKind.HOPPER, SlotRules.OUTPUT, true);
			BlockPos a = new BlockPos(2, 3, 1); // faces east into a chest; another hopper sits below it and would pull from it
			BlockPos chestPos = a.east();
			h.setBlock(a, Blocks.HOPPER.defaultBlockState().setValue(net.minecraft.world.level.block.HopperBlock.FACING, net.minecraft.core.Direction.EAST));
			h.setBlock(chestPos, Blocks.CHEST);
			h.setBlock(a.below(), Blocks.HOPPER);
			HopperBlockEntity hopper = h.getBlockEntity(a, HopperBlockEntity.class);
			HopperBlockEntity below = h.getBlockEntity(a.below(), HopperBlockEntity.class);
			ChestBlockEntity chest = h.getBlockEntity(chestPos, ChestBlockEntity.class);
			hopper.setItem(0, new ItemStack(Items.DIRT, 2));  // unlocked: vanilla rules
			hopper.setItem(1, new ItemStack(Items.STONE, 3)); // locked: reference + 2 surplus
			h.assertTrue(PinStore.toggle(hopper, 1, 0, 1), "lock slot 1");
			ItemStack stone = new ItemStack(Items.STONE);
			h.assertFalse(hopper.canTakeItem(below, 1, stone), "the hopper below can't pull the locked surplus while the output takes it");
			h.assertTrue(hopper.canTakeItem(below, 0, new ItemStack(Items.DIRT)), "unlocked slots drain as in vanilla");
			// the output moves the surplus first, even though slot 0 comes before slot 1
			net.minecraft.world.level.block.state.BlockState state = hopper.getBlockState();
			HopperBlockEntity.pushItemsTick(h.getLevel(), h.absolutePos(a), state, hopper);
			int stoneInChest = 0, dirtInChest = 0;
			for (int i = 0; i < chest.getContainerSize(); i++) {
				if (chest.getItem(i).is(Items.STONE)) stoneInChest += chest.getItem(i).getCount();
				if (chest.getItem(i).is(Items.DIRT)) dirtInChest += chest.getItem(i).getCount();
			}
			h.assertValueEqual(stoneInChest, 1, "one surplus stone went to the output first");
			h.assertValueEqual(dirtInChest, 0, "the unlocked dirt waits (vanilla would have moved it first)");
			h.assertValueEqual(hopper.getItem(1).getCount(), 2, "the locked slot keeps its reference and the rest");
			// output full: the surplus drains to whoever pulls
			for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.DIRT, 64));
			h.assertTrue(hopper.canTakeItem(below, 1, stone), "a full output no longer reserves the surplus");
			// nothing to output into: also drains
			h.setBlock(chestPos, Blocks.AIR);
			h.assertTrue(hopper.canTakeItem(below, 1, stone), "no output container: vanilla draining");
			// switch off
			h.setBlock(chestPos, Blocks.CHEST);
			h.assertFalse(hopper.canTakeItem(below, 1, stone), "output first again with a free chest");
			SlotRules.set(ContainerKind.HOPPER, SlotRules.OUTPUT, false);
			h.assertTrue(hopper.canTakeItem(below, 1, stone), "switch off (the default): vanilla");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	/** Shelf swaps and locks: left alone by default; with the rule on, a powered shelf moves the lock together with the item. */
	@GameTest(maxTicks = 20)
	public void poweredShelfSwapMovesLocksOnlyWhenEnabled(GameTestHelper h) {
		try {
			h.assertFalse(SlotRules.shelfLocksTravel(), "off by default");
			h.assertTrue(ContainerKind.SHELF.has(SlotRules.SWAP) && !ContainerKind.SHELF.has(SlotRules.LOCK), "shelves only have the swap switch");
			h.setBlock(P, Blocks.OAK_SHELF.defaultBlockState().setValue(net.minecraft.world.level.block.ShelfBlock.POWERED, true));
			net.minecraft.world.level.block.entity.ShelfBlockEntity shelf = h.getBlockEntity(P, net.minecraft.world.level.block.entity.ShelfBlockEntity.class);
			net.minecraft.world.entity.player.Player player = h.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
			net.minecraft.world.entity.player.Inventory inv = player.getInventory();
			// a single shelf pairs its slots 0-2 with hotbar slots 6-8
			inv.setItem(6, new ItemStack(Items.STONE));
			h.assertTrue(PinStore.toggle(inv, 6, 0, 1), "lock hotbar slot 6");
			shelf.setItem(0, new ItemStack(Items.DIRT));
			swapHotbar(h, inv);
			h.assertTrue(inv.getItem(6).is(Items.STONE) && shelf.getItem(0).is(Items.DIRT), "rule off: a locked hotbar slot is left alone");
			SlotRules.set(ContainerKind.SHELF, SlotRules.SWAP, true);
			swapHotbar(h, inv);
			h.assertTrue(inv.getItem(6).is(Items.DIRT) && shelf.getItem(0).is(Items.STONE), "rule on and powered: the items swap");
			h.assertFalse(PinStore.isPinnedServer(inv, 6), "the lock left the hotbar slot");
			h.assertTrue(PinStore.shelfLock(shelf, 0), "and sits on the shelf slot with its item");
			swapHotbar(h, inv);
			h.assertTrue(inv.getItem(6).is(Items.STONE) && PinStore.isPinnedServer(inv, 6), "swapped back: the item returns locked");
			h.assertFalse(PinStore.shelfLock(shelf, 0), "and the shelf slot has no lock any more");
			// an empty locked slot swaps its lock too (hotbar slot 7 and shelf slot 1 hold no items)
			SlotRules.set(ContainerKind.SHELF, SlotRules.SWAP, true);
			h.assertTrue(PinStore.toggle(inv, 7, 0, 1), "lock the empty hotbar slot 7");
			swapHotbar(h, inv);
			h.assertFalse(PinStore.isPinnedServer(inv, 7), "the empty slot's lock left the hotbar");
			h.assertTrue(PinStore.shelfLock(shelf, 1), "and went onto the empty shelf slot");
			PinStore.setShelfLock(shelf, 1, false);
			PinStore.setShelfLock(shelf, 0, false);
			// switching the rule off forgets marks held on the shelf
			PinStore.setShelfLock(shelf, 2, true);
			SlotRules.set(ContainerKind.SHELF, SlotRules.SWAP, false);
			swapHotbar(h, inv);
			h.assertFalse(PinStore.shelfLock(shelf, 2), "rule off: shelf marks are lost");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	/** The marks on a shelf belong to one player: another player's swap drops them first. */
	@GameTest(maxTicks = 20)
	public void shelfMarksBelongToTheirPlayer(GameTestHelper h) {
		h.setBlock(P, Blocks.OAK_SHELF);
		net.minecraft.world.level.block.entity.ShelfBlockEntity shelf = h.getBlockEntity(P, net.minecraft.world.level.block.entity.ShelfBlockEntity.class);
		net.minecraft.world.entity.player.Player a = h.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		net.minecraft.world.entity.player.Player b = h.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		PinStore.claimShelf(shelf, a);
		PinStore.setShelfLock(shelf, 0, true);
		PinStore.claimShelf(shelf, a);
		h.assertTrue(PinStore.shelfLock(shelf, 0), "the owner keeps the marks");
		PinStore.claimShelf(shelf, b);
		h.assertFalse(PinStore.shelfLock(shelf, 0), "another player's swap drops them");
		h.succeed();
	}

	private static void swapHotbar(GameTestHelper h, net.minecraft.world.entity.player.Inventory inventory) {
		try { // ShelfBlock.swapHotbar is private (what a right-click on a powered shelf does)
			java.lang.reflect.Method m = net.minecraft.world.level.block.ShelfBlock.class.getDeclaredMethod("swapHotbar",
				net.minecraft.world.level.Level.class, BlockPos.class, net.minecraft.world.entity.player.Inventory.class);
			m.setAccessible(true);
			m.invoke(Blocks.OAK_SHELF, h.getLevel(), h.absolutePos(P), inventory);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException("swapHotbar failed", e);
		}
	}

	/** Rule "fill unfinished stacks first" (one switch, on by default): an unfinished stack further along is topped up before an earlier empty slot is used. */
	@GameTest(maxTicks = 20)
	public void unfinishedStacksAreFilledBeforeEmptySlots(GameTestHelper h) {
		try {
			h.assertTrue(SlotRules.fillStacksFirst(), "on by default");
			h.setBlock(P, Blocks.CHEST);
			ChestBlockEntity chest = h.getBlockEntity(P, ChestBlockEntity.class);
			net.minecraft.world.SimpleContainer source = new net.minecraft.world.SimpleContainer(1);
			chest.setItem(3, new ItemStack(Items.STONE, 62)); // unfinished stack, slots 0-2 empty
			HopperBlockEntity.addItem(source, chest, new ItemStack(Items.STONE, 1), net.minecraft.core.Direction.UP);
			h.assertValueEqual(chest.getItem(3).getCount(), 63, "on: the unfinished stack is topped up first");
			h.assertTrue(chest.getItem(0).isEmpty(), "and the empty slot stays empty");
			ItemStack left = HopperBlockEntity.addItem(source, chest, new ItemStack(Items.STONE, 5), net.minecraft.core.Direction.UP);
			h.assertTrue(left.isEmpty(), "everything fits");
			h.assertValueEqual(chest.getItem(3).getCount(), 64, "the stack is completed");
			h.assertValueEqual(chest.getItem(0).getCount(), 4, "and the rest goes to the first empty slot");
			// the one switch covers every kind of container
			h.setBlock(new BlockPos(3, 2, 1), Blocks.BARREL);
			BarrelBlockEntity barrel = h.getBlockEntity(new BlockPos(3, 2, 1), BarrelBlockEntity.class);
			barrel.setItem(3, new ItemStack(Items.STONE, 10));
			HopperBlockEntity.addItem(source, barrel, new ItemStack(Items.STONE, 1), net.minecraft.core.Direction.UP);
			h.assertValueEqual(barrel.getItem(3).getCount(), 11, "a barrel follows the same switch");
			// off: vanilla order
			SlotRules.set(ContainerKind.CONTAINERS, SlotRules.STACK, false);
			barrel.setItem(3, new ItemStack(Items.STONE, 10));
			barrel.setItem(0, ItemStack.EMPTY);
			HopperBlockEntity.addItem(source, barrel, new ItemStack(Items.STONE, 1), net.minecraft.core.Direction.UP);
			h.assertValueEqual(barrel.getItem(0).getCount(), 1, "off (vanilla): the first empty slot is used");
			h.assertValueEqual(barrel.getItem(3).getCount(), 10, "and the unfinished stack is left alone");
			h.assertTrue(ContainerKind.CONTAINERS.has(SlotRules.STACK) && !ContainerKind.CHEST.has(SlotRules.STACK), "the switch lives on the all-containers entry only");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	@GameTest(maxTicks = 20)
	public void dropperAndDispenserHaveTheirOwnComparatorRule(GameTestHelper h) {
		try {
			h.setBlock(P, Blocks.DROPPER);
			h.setBlock(new BlockPos(3, 2, 1), Blocks.DISPENSER);
			DropperBlockEntity dropper = h.getBlockEntity(P, DropperBlockEntity.class);
			DispenserBlockEntity dispenser = h.getBlockEntity(new BlockPos(3, 2, 1), DispenserBlockEntity.class);
			h.assertFalse(PinStore.toggle(dropper, 0, 2, 1), "frozen is unavailable on a dropper by default");
			h.assertFalse(PinStore.toggle(dispenser, 0, 2, 1), "frozen is unavailable on a dispenser by default");
			SlotRules.set(ContainerKind.DROPPER, SlotRules.REDSTONE, false);
			h.assertTrue(PinStore.toggle(dropper, 0, 2, 1), "turning the dropper's rule off allows frozen there");
			h.assertFalse(PinStore.toggle(dispenser, 0, 2, 1), "the dispenser's rule is separate and still on");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	@GameTest(maxTicks = 20)
	public void comparatorRuleCanBeTurnedOnForAChest(GameTestHelper h) {
		try {
			h.setBlock(P, Blocks.CHEST);
			ChestBlockEntity chest = h.getBlockEntity(P, ChestBlockEntity.class);
			h.assertTrue(PinStore.toggle(chest, 0, 1, 1), "disable the empty slot 0");
			chest.setItem(1, new ItemStack(Items.STONE, 64));
			// default for a chest: a disabled slot counts as full
			h.assertValueEqual(AbstractContainerMenu.getRedstoneSignalFromContainer(chest), Mth.lerpDiscrete(2.0F / 27.0F, 0, 15), "chest default: disabled counts as full");
			SlotRules.set(ContainerKind.CHEST, SlotRules.REDSTONE, true);
			h.assertValueEqual(AbstractContainerMenu.getRedstoneSignalFromContainer(chest), Mth.lerpDiscrete(1.0F / 26.0F, 0, 15), "rule on: the disabled slot is left out");
			h.assertFalse(PinStore.toggle(chest, 2, 2, 1), "rule on: frozen is unavailable on chests too");
			// a double chest follows the same rule through both halves
			h.setBlock(new BlockPos(3, 2, 1), Blocks.CHEST);
			h.assertTrue(ContainerKind.of(new CompoundContainer(chest, h.getBlockEntity(new BlockPos(3, 2, 1), ChestBlockEntity.class))) == ContainerKind.CHEST, "a double chest is a chest");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	@GameTest(maxTicks = 20)
	public void commandChangesTheRules(GameTestHelper h) {
		try {
			var server = h.getLevel().getServer();
			var dispatcher = server.getCommands().getDispatcher();
			var source = server.createCommandSourceStack();
			run(dispatcher, source, "slotcontrol lock chest off");
			h.assertFalse(SlotRules.enabled(ContainerKind.CHEST, 0), "lock chest off");
			h.assertTrue(SlotRules.enabled(ContainerKind.BARREL, 0), "other kinds untouched");
			run(dispatcher, source, "slotcontrol freeze all off");
			for (ContainerKind k : ContainerKind.values()) h.assertFalse(SlotRules.enabled(k, 2), "freeze all off: " + k.id);
			run(dispatcher, source, "slotcontrol redstone hopper on");
			h.assertTrue(SlotRules.comparator(ContainerKind.HOPPER), "redstone hopper on");
			run(dispatcher, source, "slotcontrol redstone all off");
			h.assertFalse(SlotRules.comparator(ContainerKind.DROPPER), "redstone all off");
			run(dispatcher, source, "slotcontrol");
			run(dispatcher, source, "slotcontrol lock chest");
			boolean refused = false;
			try {
				dispatcher.execute("slotcontrol freeze player off", source); // the player inventory has no frozen slots
			} catch (com.mojang.brigadier.exceptions.CommandSyntaxException expected) {
				refused = true;
			}
			h.assertTrue(refused, "there is no 'freeze player'");
			run(dispatcher, source, "slotcontrol reset");
			h.assertTrue(SlotRules.enabled(ContainerKind.CHEST, 0) && SlotRules.enabled(ContainerKind.CHEST, 2), "reset restores the defaults");
			h.assertTrue(SlotRules.comparator(ContainerKind.DROPPER) && !SlotRules.comparator(ContainerKind.CHEST), "reset restores the comparator defaults");
			h.succeed();
		} finally {
			SlotRules.reset();
		}
	}

	private static void run(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> d, net.minecraft.commands.CommandSourceStack s, String command) {
		try {
			d.execute(command, s);
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new RuntimeException("command failed: " + command, e);
		}
	}
}
