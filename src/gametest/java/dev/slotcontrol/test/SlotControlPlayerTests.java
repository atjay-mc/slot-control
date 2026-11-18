package dev.slotcontrol.test;

import dev.slotcontrol.PinStore;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * What a player can do with pinned slots, driven through the real menu click path (AbstractContainerMenu.clicked) with a
 * mock server player. Inventory slot 9 is the first main-inventory slot (menu slot 9); hotbar slot 0 is menu slot 36.
 */
public class SlotControlPlayerTests {
	private static final BlockPos P = new BlockPos(1, 2, 1);

	private static ItemStack stone(int n) { return new ItemStack(Items.STONE, n); }

	/** A real ServerPlayer for the test level (makeMockServerPlayerInLevel is deprecated for removal). */
	private static ServerPlayer mockPlayer(GameTestHelper h) {
		return (ServerPlayer) h.makeMockServerPlayer(GameType.SURVIVAL); // locks on your own inventory don't exist in creative
	}

	@GameTest(maxTicks = 20)
	public void lockedInventorySlotKeepsItsLastItem(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		AbstractContainerMenu menu = p.inventoryMenu;
		dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.KEEP, true); // the one-item rules belong to the keep switch
		try {
		inv.setItem(9, stone(8));
		h.assertTrue(PinStore.toggle(inv, 9, 0, 1), "lock inventory slot 9");

		menu.clicked(9, 0, ContainerInput.THROW, p);
		h.assertValueEqual(inv.getItem(9).getCount(), 7, "Q drops one item while more than one is left");
		menu.clicked(9, 1, ContainerInput.QUICK_MOVE, p);
		h.assertTrue(inv.getItem(9).isEmpty(), "shift-click in the inventory screen only rearranges: the whole stack moves");
		int hotbar = 0;
		for (int i = 0; i < 9; i++) hotbar += inv.getItem(i).getCount();
		h.assertValueEqual(hotbar, 7, "to the hotbar");
		h.assertTrue(PinStore.isPinnedServer(inv, 9), "and the lock stays on the slot");
		inv.setItem(9, stone(1));
		menu.clicked(9, 0, ContainerInput.THROW, p);
		menu.clicked(9, 1, ContainerInput.THROW, p);
		h.assertValueEqual(inv.getItem(9).getCount(), 1, "the last item can't be thrown");
		int hotbarSlot0 = inv.getItem(0).getCount();
		menu.clicked(9, 0, ContainerInput.SWAP, p);
		h.assertTrue(inv.getItem(9).getCount() == 1 && inv.getItem(0).getCount() == hotbarSlot0, "number-key swap must not move a locked slot");
		menu.clicked(9, 0, ContainerInput.PICKUP, p);
		h.assertTrue(menu.getCarried().getCount() == 1 && inv.getItem(9).isEmpty(), "a click picks the last item up");
		menu.clicked(9, 0, ContainerInput.PICKUP, p);
		h.assertTrue(menu.getCarried().isEmpty() && inv.getItem(9).getCount() == 1, "and puts it back");

		// Ctrl+Q throws everything above the last item
		inv.setItem(9, stone(5));
		menu.clicked(9, 1, ContainerInput.THROW, p);
		h.assertValueEqual(inv.getItem(9).getCount(), 1, "Ctrl+Q throws all but the last item");

		// control: once unlocked, the same shift-click moves the whole stack
		inv.setItem(9, stone(4));
		h.assertTrue(PinStore.toggle(inv, 9, 0, 2), "unlock");
		menu.clicked(9, 0, ContainerInput.QUICK_MOVE, p);
		h.assertTrue(inv.getItem(9).isEmpty(), "an unlocked slot moves normally");
		h.succeed();
		} finally {
			dev.slotcontrol.SlotRules.reset();
		}
	}

	/** F (offhand swap) is allowed on locked slots and the lock travels with the item. */
	@GameTest(maxTicks = 20)
	public void offhandSwapMovesTheLockWithTheItem(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		AbstractContainerMenu menu = p.inventoryMenu;
		h.assertTrue(PinStore.supports(inv, 40) && PinStore.supports(inv, 36) && PinStore.supports(inv, 39), "armor and offhand can be locked");
		h.assertFalse(PinStore.supports(inv, 41), "but not the body armor and saddle slots");
		inv.setItem(9, stone(1));
		h.assertTrue(PinStore.toggle(inv, 9, 0, 1), "lock inventory slot 9");
		menu.clicked(9, 40, ContainerInput.SWAP, p);
		h.assertTrue(p.getOffhandItem().getCount() == 1 && inv.getItem(9).isEmpty(), "F moves the locked item to the offhand");
		h.assertTrue(PinStore.isPinnedServer(inv, 40), "and the lock went with it");
		h.assertFalse(PinStore.isPinnedServer(inv, 9), "the slot it left is no longer locked");
		menu.clicked(9, 40, ContainerInput.SWAP, p);
		h.assertTrue(inv.getItem(9).getCount() == 1 && p.getOffhandItem().isEmpty(), "F swaps it back (the empty slot takes it)");
		h.assertTrue(PinStore.isPinnedServer(inv, 9) && !PinStore.isPinnedServer(inv, 40), "and the lock is back in slot 9");
		h.succeed();
	}

	/** Rule "keep" (off by default): the last item of a locked stackable stack can't be placed or used. */
	@GameTest(maxTicks = 20)
	public void keepRuleStopsUsingTheLastItemOfALockedStack(GameTestHelper h) {
		try {
			ServerPlayer p = mockPlayer(h);
			Inventory inv = p.getInventory();
			inv.setSelectedSlot(2);
			inv.setItem(2, stone(1));
			h.assertTrue(PinStore.toggle(inv, 2, 0, 1), "lock the selected slot");
			net.minecraft.world.InteractionHand hand = net.minecraft.world.InteractionHand.MAIN_HAND;
			h.assertFalse(dev.slotcontrol.SlotRules.keepLastItem(), "off by default");
			h.assertTrue(inv.getItem(2).use(h.getLevel(), p, hand) != net.minecraft.world.InteractionResult.FAIL, "rule off: use isn't refused");
			dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.KEEP, true);
			h.assertTrue(inv.getItem(2).use(h.getLevel(), p, hand) == net.minecraft.world.InteractionResult.FAIL, "rule on: the last item of a locked stack can't be used");
			inv.setItem(2, stone(2));
			h.assertTrue(inv.getItem(2).use(h.getLevel(), p, hand) != net.minecraft.world.InteractionResult.FAIL, "with two left, one can be used");
			inv.setItem(2, new ItemStack(Items.IRON_PICKAXE));
			h.assertTrue(inv.getItem(2).use(h.getLevel(), p, hand) != net.minecraft.world.InteractionResult.FAIL, "a single tool is never affected");
			inv.setItem(2, stone(1));
			h.assertTrue(PinStore.toggle(inv, 2, 0, 2), "unlock");
			h.assertTrue(inv.getItem(2).use(h.getLevel(), p, hand) != net.minecraft.world.InteractionResult.FAIL, "an unlocked slot is not affected");
			h.succeed();
		} finally {
			dev.slotcontrol.SlotRules.reset();
		}
	}

	/** Rule "death": with it on, dropAll (death, keepInventory off) leaves locked slots (armor and offhand included) and the respawn copy carries them over. */
	@GameTest(maxTicks = 20)
	public void lockedItemsSurviveDeathWhenTheRuleIsOn(GameTestHelper h) {
		try {
			ServerPlayer p = mockPlayer(h);
			Inventory inv = p.getInventory();
			inv.setItem(1, stone(5));
			inv.setItem(2, stone(7));
			inv.setItem(38, new ItemStack(Items.IRON_CHESTPLATE));
			inv.setItem(PinStore.OFFHAND_SLOT, new ItemStack(Items.SHIELD));
			h.assertTrue(PinStore.toggle(inv, 2, 0, 1), "lock a hotbar slot");
			h.assertTrue(PinStore.toggle(inv, 38, 0, 1), "lock the chestplate");
			h.assertTrue(PinStore.toggle(inv, PinStore.OFFHAND_SLOT, 0, 1), "lock the offhand");
			h.assertFalse(dev.slotcontrol.SlotRules.deathKeepsLocked(), "off by default");
			dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.DEATH, true);
			p.setHealth(0.0F); // only a dying player keeps locked items through dropAll
			inv.dropAll();
			h.assertTrue(inv.getItem(1).isEmpty(), "an unlocked slot drops");
			h.assertTrue(inv.getItem(2).getCount() == 7, "a locked slot stays");
			h.assertTrue(inv.getItem(38).is(Items.IRON_CHESTPLATE), "a locked armor slot stays");
			h.assertTrue(inv.getItem(PinStore.OFFHAND_SLOT).is(Items.SHIELD), "a locked offhand stays");
			ServerPlayer next = mockPlayer(h);
			PinStore.carryLockedOver(inv, next.getInventory());
			h.assertTrue(next.getInventory().getItem(2).getCount() == 7 && next.getInventory().getItem(38).is(Items.IRON_CHESTPLATE)
				&& next.getInventory().getItem(1).isEmpty(), "the respawned player gets the locked items in the same slots");
			h.succeed();
		} finally {
			dev.slotcontrol.SlotRules.reset();
		}
	}

	@GameTest(maxTicks = 20)
	public void deathDropsEverythingWhenTheRuleIsOff(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		inv.setItem(2, stone(7));
		h.assertTrue(PinStore.toggle(inv, 2, 0, 1), "lock a slot");
		inv.dropAll();
		h.assertTrue(inv.getItem(2).isEmpty(), "rule off: a locked slot drops too, as in vanilla");
		h.succeed();
	}

	/** Rule "hold": a locked slot of your own inventory keeps its whole count; "keep" is inactive while it is on. */
	@GameTest(maxTicks = 20)
	public void holdRuleKeepsTheWholeCountAndSupersedesKeep(GameTestHelper h) {
		try {
			ServerPlayer p = mockPlayer(h);
			Inventory inv = p.getInventory();
			inv.setSelectedSlot(2);
			inv.setItem(2, stone(5));
			h.assertTrue(PinStore.toggle(inv, 2, 0, 1), "lock the selected slot");
			net.minecraft.world.InteractionHand hand = net.minecraft.world.InteractionHand.MAIN_HAND;
			h.assertFalse(dev.slotcontrol.SlotRules.holdAll(), "off by default");
			dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.KEEP, true);
			dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.HOLD, true);
			h.assertFalse(dev.slotcontrol.SlotRules.keepLastItem(), "keep is inactive while hold is on");
			h.assertTrue(inv.getItem(2).use(h.getLevel(), p, hand) == net.minecraft.world.InteractionResult.FAIL, "hold: even with five left nothing can be used");
			h.assertTrue(inv.removeFromSelected(false).isEmpty() && inv.removeFromSelected(true).isEmpty() && inv.getItem(2).getCount() == 5, "hold: Q and Ctrl+Q drop nothing");
			inv.setItem(2, new ItemStack(Items.IRON_PICKAXE));
			h.assertTrue(inv.getItem(2).use(h.getLevel(), p, hand) != net.minecraft.world.InteractionResult.FAIL, "a tool is never affected");
			dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.HOLD, false);
			h.assertTrue(dev.slotcontrol.SlotRules.keepLastItem(), "hold off: the remembered keep value is active again");
			h.succeed();
		} finally {
			dev.slotcontrol.SlotRules.reset();
		}
	}

	/** Middle-click refill: a locked hotbar slot down to its last item is topped up from the main inventory (rule "keep"). */
	@GameTest(maxTicks = 20)
	public void middleClickRefillsALockedSlotDownToItsLastItem(GameTestHelper h) {
		try {
			ServerPlayer p = mockPlayer(h);
			Inventory inv = p.getInventory();
			inv.setSelectedSlot(2);
			inv.setItem(2, stone(1));
			inv.setItem(10, stone(30));
			inv.setItem(11, stone(40));
			h.assertTrue(PinStore.toggle(inv, 2, 0, 1), "lock the selected hotbar slot");
			PinStore.refillSelected(p);
			h.assertValueEqual(inv.getItem(2).getCount(), 1, "rule off (default): nothing happens");
			dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.KEEP, true);
			PinStore.refillSelected(p);
			h.assertValueEqual(inv.getItem(2).getCount(), 64, "rule on: the slot is refilled to a full stack");
			h.assertTrue(inv.getItem(10).isEmpty() && inv.getItem(11).getCount() == 7, "from the inventory, in slot order");
			// with more than one item left, or an unlocked slot, nothing happens
			inv.setItem(2, stone(2));
			PinStore.refillSelected(p);
			h.assertValueEqual(inv.getItem(2).getCount(), 2, "more than one left: no refill");
			inv.setItem(2, stone(1));
			h.assertTrue(PinStore.toggle(inv, 2, 0, 2), "unlock");
			PinStore.refillSelected(p);
			h.assertValueEqual(inv.getItem(2).getCount(), 1, "an unlocked slot is not refilled");
			// a locked source keeps its last item
			h.assertTrue(PinStore.toggle(inv, 2, 0, 1), "lock again");
			inv.setItem(11, ItemStack.EMPTY);
			inv.setItem(12, stone(5));
			h.assertTrue(PinStore.toggle(inv, 12, 0, 1), "lock inventory slot 12");
			PinStore.refillSelected(p);
			h.assertTrue(inv.getItem(2).getCount() == 5 && inv.getItem(12).getCount() == 1, "a locked source slot keeps one item");
			h.succeed();
		} finally {
			dev.slotcontrol.SlotRules.reset();
		}
	}

	/** F only moves the lock when the two items really changed places. */
	@GameTest(maxTicks = 20)
	public void offhandSwapOnlyMovesTheLockWhenItemsMove(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		AbstractContainerMenu menu = p.inventoryMenu;
		// two empty slots: vanilla does nothing, so the lock stays where it is
		h.assertTrue(PinStore.toggle(inv, 9, 0, 1), "lock the empty inventory slot 9");
		menu.clicked(9, 40, ContainerInput.SWAP, p);
		h.assertTrue(PinStore.isPinnedServer(inv, 9) && !PinStore.isPinnedServer(inv, 40), "F on two empty slots moves no lock");
		// a locked chestplate slot refuses a non-armor offhand item: nothing moves, so neither does the lock
		inv.setItem(38, new ItemStack(Items.IRON_CHESTPLATE));
		h.assertTrue(PinStore.toggle(inv, 38, 0, 1), "lock the chestplate slot");
		p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, stone(1));
		menu.clicked(6, 40, ContainerInput.SWAP, p); // menu slot 6 is the chestplate slot
		h.assertTrue(inv.getItem(38).is(Items.IRON_CHESTPLATE) && PinStore.isPinnedServer(inv, 38) && !PinStore.isPinnedServer(inv, 40),
			"the armor slot refuses the stone, so the lock stays on the chestplate");
		h.succeed();
	}

	/** Creative: the hidden marks keep following their items through F. */
	@GameTest(maxTicks = 20)
	public void creativeOffhandSwapKeepsTheHiddenMarkWithItsItem(GameTestHelper h) {
		ServerPlayer creative = (ServerPlayer) h.makeMockServerPlayer(GameType.CREATIVE);
		Inventory inv = creative.getInventory();
		creative.setAttached(PinStore.PINS, 1L << 9); // a lock made in survival
		inv.setItem(9, stone(1));
		creative.inventoryMenu.clicked(9, 40, ContainerInput.SWAP, creative);
		h.assertTrue(creative.getOffhandItem().getCount() == 1 && inv.getItem(9).isEmpty(), "F moved the item");
		h.assertTrue(PinStore.rawLock(inv, 40) && !PinStore.rawLock(inv, 9), "and the hidden mark went with it");
		h.succeed();
	}

	/** Right-click equipping is refused for a locked source slot, and for a filled locked target; an empty locked target may be filled. */
	@GameTest(maxTicks = 20)
	public void equippingRespectsLockedSourceAndTarget(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		inv.setSelectedSlot(0);
		ItemStack helmet = new ItemStack(Items.IRON_HELMET);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, helmet);
		net.minecraft.world.item.equipment.Equippable equippable = helmet.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
		h.assertTrue(PinStore.toggle(inv, 0, 0, 1), "lock the hotbar slot the helmet is held in");
		h.assertTrue(equippable.swapWithEquipmentSlot(helmet, p) == net.minecraft.world.InteractionResult.FAIL, "a locked source slot is refused");
		h.assertTrue(PinStore.toggle(inv, 0, 0, 2), "unlock it");
		h.assertTrue(PinStore.toggle(inv, 39, 0, 1), "lock the (empty) helmet slot");
		h.assertTrue(equippable.swapWithEquipmentSlot(helmet, p) != net.minecraft.world.InteractionResult.FAIL, "an empty locked target may be filled");
		inv.setItem(39, new ItemStack(Items.IRON_HELMET));
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_HELMET));
		ItemStack second = p.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND);
		h.assertTrue(second.get(net.minecraft.core.component.DataComponents.EQUIPPABLE).swapWithEquipmentSlot(second, p) == net.minecraft.world.InteractionResult.FAIL,
			"a filled locked target is not replaced");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void lockedArmorShiftClickOnlyRearranges(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		AbstractContainerMenu menu = p.inventoryMenu;
		inv.setItem(39, new ItemStack(Items.IRON_HELMET));
		h.assertTrue(PinStore.toggle(inv, 39, 0, 1), "lock the helmet slot");
		menu.clicked(5, 0, ContainerInput.QUICK_MOVE, p); // menu slot 5 is the helmet slot
		h.assertTrue(inv.getItem(39).isEmpty(), "in the inventory screen a locked helmet may be shift-clicked into the inventory (it only rearranges)");
		h.assertTrue(PinStore.isPinnedServer(inv, 39), "and the lock stays on the armor slot");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void swapIntoALockedHotbarSlotIsRefused(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		inv.setItem(9, stone(4));
		h.assertTrue(PinStore.toggle(inv, 0, 0, 1), "lock hotbar slot 0");
		p.inventoryMenu.clicked(9, 0, ContainerInput.SWAP, p); // number key 1: would put the stack into hotbar slot 0
		h.assertTrue(inv.getItem(9).getCount() == 4 && inv.getItem(0).isEmpty(), "the locked hotbar slot must stay as it is");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void onlyLockIsAvailableOnTheInventory(GameTestHelper h) {
		Inventory inv = mockPlayer(h).getInventory();
		h.assertTrue(PinStore.toggle(inv, 9, 0, 1), "lock works on the inventory");
		h.assertFalse(PinStore.toggle(inv, 10, 1, 1), "disable is not available on the inventory");
		h.assertFalse(PinStore.toggle(inv, 10, 2, 1), "freeze is not available on the inventory");
		h.succeed();
	}

	private static ChestMenu open(GameTestHelper h, ServerPlayer p, ChestBlockEntity chest) {
		ChestMenu menu = ChestMenu.threeRows(7, p.getInventory(), chest);
		p.containerMenu = menu;
		return menu;
	}

	private static ChestBlockEntity chest(GameTestHelper h) {
		h.setBlock(P, Blocks.CHEST);
		return h.getBlockEntity(P, ChestBlockEntity.class);
	}

	/** A locked slot in a container: only a click takes everything; Q and shift-click leave the last item. */
	@GameTest(maxTicks = 20)
	public void lockedChestSlotKeepsItsLastItemAgainstQAndShift(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		chest.setItem(0, stone(5));
		chest.setItem(1, new ItemStack(Items.DIRT, 5));
		h.assertTrue(PinStore.toggle(chest, 0, 0, 1), "lock chest slot 0");

		menu.clicked(0, 0, ContainerInput.THROW, p);
		h.assertValueEqual(chest.getItem(0).getCount(), 4, "Q drops one item while more than one is left");
		menu.clicked(0, 1, ContainerInput.THROW, p);
		h.assertValueEqual(chest.getItem(0).getCount(), 1, "Ctrl+Q throws everything above the last item");
		menu.clicked(0, 0, ContainerInput.THROW, p);
		menu.clicked(0, 1, ContainerInput.THROW, p);
		h.assertValueEqual(chest.getItem(0).getCount(), 1, "the last item can't be thrown");
		menu.clicked(1, 0, ContainerInput.THROW, p);
		h.assertValueEqual(chest.getItem(1).getCount(), 4, "Q still works on an unlocked slot (control)");

		menu.clicked(0, 0, ContainerInput.PICKUP, p);
		h.assertTrue(menu.getCarried().getCount() == 1 && chest.getItem(0).isEmpty(), "a click may take the last item");
		menu.clicked(0, 0, ContainerInput.PICKUP, p);
		h.assertTrue(chest.getItem(0).getCount() == 1 && menu.getCarried().isEmpty(), "and put items back into it");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void lockedChestSlotShiftClickMovesOnlyTheSurplus(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		chest.setItem(0, stone(5));
		h.assertTrue(PinStore.toggle(chest, 0, 0, 1), "lock chest slot 0");
		menu.clicked(0, 0, ContainerInput.QUICK_MOVE, p);
		h.assertValueEqual(chest.getItem(0).getCount(), 1, "shift-click moved everything but the last item");
		int inInventory = 0;
		for (int i = 0; i < 36; i++) inInventory += p.getInventory().getItem(i).getCount();
		h.assertValueEqual(inInventory, 4, "and the player received the surplus");
		menu.clicked(0, 0, ContainerInput.QUICK_MOVE, p);
		h.assertValueEqual(chest.getItem(0).getCount(), 1, "the last item doesn't move");
		menu.clicked(0, 0, ContainerInput.SWAP, p);
		h.assertTrue(chest.getItem(0).getCount() == 1 && p.getInventory().getItem(0).isEmpty(), "a hotbar swap would take the whole stack: refused");
		h.succeed();
	}

	/** A frozen slot in a container: nothing leaves by Q, shift-click or swap; a click still takes it. */
	@GameTest(maxTicks = 20)
	public void frozenChestSlotGivesNothingToQShiftOrSwap(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		chest.setItem(0, stone(5));
		h.assertTrue(PinStore.toggle(chest, 0, 2, 1), "freeze chest slot 0");
		menu.clicked(0, 0, ContainerInput.THROW, p);
		menu.clicked(0, 1, ContainerInput.THROW, p);
		menu.clicked(0, 0, ContainerInput.QUICK_MOVE, p);
		menu.clicked(0, 0, ContainerInput.SWAP, p);
		h.assertValueEqual(chest.getItem(0).getCount(), 5, "Q, Ctrl+Q, shift-click and swap all take nothing");
		menu.clicked(0, 0, ContainerInput.PICKUP, p);
		h.assertTrue(menu.getCarried().getCount() == 5, "a click still takes the stack");
		h.succeed();
	}

	/** Double-click collect skips locked and frozen container slots (and locked slots of your own inventory, see above). */
	@GameTest(maxTicks = 20)
	public void doubleClickCollectSkipsLockedAndFrozenContainerSlots(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		for (int i = 1; i <= 3; i++) chest.setItem(i, stone(5));
		h.assertTrue(PinStore.toggle(chest, 1, 0, 1), "lock chest slot 1");
		h.assertTrue(PinStore.toggle(chest, 2, 2, 1), "freeze chest slot 2");
		menu.setCarried(stone(1));
		menu.clicked(40, 0, ContainerInput.PICKUP_ALL, p); // an empty inventory slot, as a double-click would
		h.assertValueEqual(chest.getItem(1).getCount(), 5, "the locked slot is not collected from");
		h.assertValueEqual(chest.getItem(2).getCount(), 5, "the frozen slot is not collected from");
		h.assertTrue(chest.getItem(3).isEmpty() && menu.getCarried().getCount() == 6, "the plain slot was collected (control)");
		h.succeed();
	}

	/** Shift + double-click or shift-drag "moves them all": the client sends one shift-click per matching slot, so a locked one keeps its last item. */
	@GameTest(maxTicks = 20)
	public void shiftMovingAllMatchingItemsKeepsTheLastItemOfLockedSlots(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		dev.slotcontrol.SlotRules.set(dev.slotcontrol.ContainerKind.PLAYER, dev.slotcontrol.SlotRules.KEEP, true); // the one-item rules belong to the keep switch
		try {
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		Inventory inv = p.getInventory();
		for (int i = 9; i <= 11; i++) inv.setItem(i, stone(8)); // menu slots 27-29
		h.assertTrue(PinStore.toggle(inv, 9, 0, 1) && PinStore.toggle(inv, 11, 0, 1), "lock inventory slots 9 and 11");
		for (int menuSlot = 27; menuSlot <= 29; menuSlot++) menu.clicked(menuSlot, 0, ContainerInput.QUICK_MOVE, p);
		h.assertValueEqual(inv.getItem(9).getCount(), 1, "the first locked slot keeps its last item");
		h.assertTrue(inv.getItem(10).isEmpty(), "the unlocked slot between them moved completely");
		h.assertValueEqual(inv.getItem(11).getCount(), 1, "the second locked slot keeps its last item");
		int moved = 0;
		for (int i = 0; i < chest.getContainerSize(); i++) moved += chest.getItem(i).getCount();
		h.assertValueEqual(moved, 22, "7 + 8 + 7 items went into the chest");
		h.succeed();
		} finally {
			dev.slotcontrol.SlotRules.reset();
		}
	}

	/** Double-click (collect all matching items onto the cursor) must not pull from a locked slot. */
	@GameTest(maxTicks = 20)
	public void doubleClickCollectSkipsLockedSlots(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		Inventory inv = p.getInventory();
		inv.setItem(9, stone(8));  // menu slot 27, locked
		inv.setItem(10, stone(8)); // menu slot 28
		h.assertTrue(PinStore.toggle(inv, 9, 0, 1), "lock inventory slot 9");
		menu.setCarried(stone(1));
		menu.clicked(40, 0, ContainerInput.PICKUP_ALL, p);
		h.assertValueEqual(inv.getItem(9).getCount(), 8, "the locked slot is not collected");
		h.assertTrue(inv.getItem(10).isEmpty() && menu.getCarried().getCount() == 9, "the unlocked slot was collected (control)");
		h.succeed();
	}

	@GameTest(maxTicks = 20)
	public void disabledChestSlotRefusesPlayerPlacement(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		h.assertTrue(PinStore.toggle(chest, 0, 1, 1), "disable chest slot 0");

		menu.setCarried(stone(3));
		menu.clicked(0, 0, ContainerInput.PICKUP, p);
		h.assertTrue(chest.getItem(0).isEmpty() && menu.getCarried().getCount() == 3, "clicking a held stack onto a disabled slot places nothing");
		menu.setCarried(ItemStack.EMPTY);

		p.getInventory().setItem(9, stone(2)); // menu slot 27
		menu.clicked(27, 0, ContainerInput.QUICK_MOVE, p);
		h.assertTrue(chest.getItem(0).isEmpty(), "shift-click skips the disabled slot");
		h.assertTrue(chest.getItem(1).getCount() == 2, "and uses the next free slot");

		chest.setItem(0, new ItemStack(Items.DIRT, 4)); // already inside (put there directly)
		menu.clicked(0, 0, ContainerInput.PICKUP, p);
		h.assertTrue(menu.getCarried().getCount() == 4 && chest.getItem(0).isEmpty(), "taking items out of a disabled slot is allowed");
		h.succeed();
	}
}
