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
		return (ServerPlayer) h.makeMockServerPlayer(GameType.CREATIVE);
	}

	@GameTest(maxTicks = 20)
	public void lockedInventorySlotIsFullyLocked(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		Inventory inv = p.getInventory();
		AbstractContainerMenu menu = p.inventoryMenu;
		inv.setItem(9, stone(8));
		h.assertTrue(PinStore.toggle(inv, 9, 0, 1), "lock inventory slot 9");

		menu.clicked(9, 0, ContainerInput.QUICK_MOVE, p);
		h.assertValueEqual(inv.getItem(9).getCount(), 8, "shift-click must not move a locked slot");
		menu.clicked(9, 0, ContainerInput.THROW, p);
		h.assertValueEqual(inv.getItem(9).getCount(), 8, "Q must not drop from a locked slot");
		menu.clicked(9, 40, ContainerInput.SWAP, p);
		h.assertTrue(inv.getItem(9).getCount() == 8 && p.getOffhandItem().isEmpty(), "F (offhand swap) must not move a locked slot");
		menu.clicked(9, 0, ContainerInput.SWAP, p);
		h.assertTrue(inv.getItem(9).getCount() == 8 && inv.getItem(0).isEmpty(), "number-key swap must not move a locked slot");
		menu.clicked(9, 0, ContainerInput.PICKUP, p);
		h.assertTrue(menu.getCarried().isEmpty() && inv.getItem(9).getCount() == 8, "a locked slot can't be picked up");

		// control: once unlocked, the same shift-click moves the stack
		h.assertTrue(PinStore.toggle(inv, 9, 0, 2), "unlock");
		menu.clicked(9, 0, ContainerInput.QUICK_MOVE, p);
		h.assertTrue(inv.getItem(9).isEmpty(), "an unlocked slot moves normally");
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

	@GameTest(maxTicks = 20)
	public void lockedChestSlotIsFreeButQIsRefused(GameTestHelper h) {
		ServerPlayer p = mockPlayer(h);
		ChestBlockEntity chest = chest(h);
		ChestMenu menu = open(h, p, chest);
		chest.setItem(0, stone(5));
		chest.setItem(1, new ItemStack(Items.DIRT, 5));
		h.assertTrue(PinStore.toggle(chest, 0, 0, 1), "lock chest slot 0");

		menu.clicked(0, 0, ContainerInput.THROW, p);
		h.assertValueEqual(chest.getItem(0).getCount(), 5, "Q is refused on a locked slot in a chest");
		menu.clicked(1, 0, ContainerInput.THROW, p);
		h.assertValueEqual(chest.getItem(1).getCount(), 4, "Q still works on an unlocked slot (control)");

		menu.clicked(0, 0, ContainerInput.PICKUP, p);
		h.assertTrue(menu.getCarried().getCount() == 5 && chest.getItem(0).isEmpty(), "the player may take from a locked chest slot");
		menu.clicked(0, 0, ContainerInput.PICKUP, p);
		h.assertTrue(chest.getItem(0).getCount() == 5 && menu.getCarried().isEmpty(), "and put items back into it");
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
