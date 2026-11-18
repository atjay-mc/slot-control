package dev.slotcontrol;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * Single source of truth for slot states. Each slot is in one of three states:
 *  - normal
 *  - LOCKED (left click):  hoppers can drain it down to 1 item, never the last; inserts only if the item matches
 *  - BLOCKED (right click): hoppers/golems can neither insert nor extract (like a crafter's disabled slot)
 * Both states are 64-bit masks stored as Fabric data attachments on the owner: the block entity
 * (chest/barrel) or the player (inventory slots 0-35, LOCKED only). They persist with the owner;
 * the player's copy is kept on death.
 */
public final class PinStore {
	public static final AttachmentType<Long> PINS = mask("pins");
	public static final AttachmentType<Long> BLOCKS = mask("blocks");
	/** FROZEN: the count is fixed. Hoppers/droppers can neither add nor remove, comparators read the real contents. */
	public static final AttachmentType<Long> COUNTS = mask("counts");

	/** Who the lock marks on a shelf belong to (a player's UUID); see claimShelf. */
	public static final AttachmentType<String> SHELF_OWNER = AttachmentRegistry.<String>create(Identifier.fromNamespaceAndPath(SlotControl.MOD_ID, "shelf_owner"),
		builder -> builder.persistent(Codec.STRING));

	private static AttachmentType<Long> mask(String name) {
		// create(id, builder) is the current form of builder().buildAndRegister(id), which is deprecated
		return AttachmentRegistry.<Long>create(Identifier.fromNamespaceAndPath(SlotControl.MOD_ID, name),
			builder -> builder.persistent(Codec.LONG).copyOnDeath().initializer(() -> 0L));
	}

	/** Bumped whenever any pin or rule changes; lets the per-tick sync skip players whose menu hasn't changed. */
	private static final java.util.concurrent.atomic.AtomicInteger VERSION = new java.util.concurrent.atomic.AtomicInteger();
	public static int version() { return VERSION.get(); }
	public static void markDirty() { VERSION.incrementAndGet(); } // may run on the client thread (rule switches) or the server thread

	private PinStore() {}

	/** Cheap type check (no attachment lookups): can this slot hold a pin state at all? */
	public static boolean supports(Container c, int idx) {
		if (idx < 0) return false;
		if (c instanceof Inventory inv) return idx < LOCKABLE_INVENTORY_SLOTS && !inv.player.isCreative(); // creative: no locks on your own inventory
		if (idx >= 64) return false;
		return c instanceof CompoundContainer || c instanceof ChestBlockEntity || c instanceof BarrelBlockEntity
			|| c instanceof HopperBlockEntity || c instanceof DispenserBlockEntity || c instanceof ShulkerBoxBlockEntity
			|| c instanceof CrafterBlockEntity || c instanceof MinecartHopper;
	}

	/**
	 * FROZEN is not available on a kind of container while its comparator rule ("redstone") is on (disabled slots and a
	 * locked slot's reference item are what shape the comparator signal there). Turn the rule off to use frozen slots
	 * on it; marks set earlier are kept but inert while the rule is on.
	 */
	private static boolean frozenUnavailable(Object holder) {
		return SlotRules.comparator(ContainerKind.of(holder));
	}

	/** True for a hopper (block or minecart) that is locked by redstone and so holds all its items. Used for a visual hint only. */
	public static boolean hopperLocked(Container c) {
		if (c instanceof HopperBlockEntity h) return !h.getBlockState().getValue(net.minecraft.world.level.block.HopperBlock.ENABLED);
		if (c instanceof MinecartHopper m) return !m.isEnabled();
		return false;
	}

	/**
	 * Hopper rule "locked slots output first": a hopper that faces a container and could put this item into it keeps the
	 * surplus of its locked slot for that output, so a hopper pulling from it (e.g. one below) must not take it.
	 * If the output can't take the item (full, refuses, or nothing there) this is false and vanilla's draining applies.
	 * {@code puller} is the container asking; when it IS the output the move is the same one, so it is allowed.
	 */
	public static boolean lockedOutputWins(Container holder, int slot, ItemStack stack, Container puller) {
		if (!(holder instanceof HopperBlockEntity hopper) || !SlotRules.hopperOutputFirst() || !isPinnedHolder(hopper, slot)) return false;
		net.minecraft.world.level.Level level = hopper.getLevel();
		if (level == null) return false;
		net.minecraft.core.Direction facing = hopper.getBlockState().getValue(net.minecraft.world.level.block.HopperBlock.FACING);
		Container target = HopperBlockEntity.getContainerAt(level, hopper.getBlockPos().relative(facing));
		if (target == null || target == puller) return false;
		return acceptsItem(target, stack, facing.getOpposite());
	}

	/** Could a hopper insert this item (at least one) into {@code target} from {@code side}? Mirrors vanilla's checks, without moving anything. */
	private static boolean acceptsItem(Container target, ItemStack stack, net.minecraft.core.Direction side) {
		net.minecraft.world.WorldlyContainer worldly = target instanceof net.minecraft.world.WorldlyContainer w ? w : null;
		int[] slots = worldly != null ? worldly.getSlotsForFace(side) : java.util.stream.IntStream.range(0, target.getContainerSize()).toArray();
		for (int i : slots) {
			if (!target.canPlaceItem(i, stack) || (worldly != null && !worldly.canPlaceItemThroughFace(i, stack, side))) continue;
			ItemStack current = target.getItem(i);
			if (current.isEmpty()) return true;
			if (current.getCount() < current.getMaxStackSize() && current.getCount() < target.getMaxStackSize()
				&& ItemStack.isSameItemSameComponents(current, stack)) return true;
		}
		return false;
	}

	/**
	 * Lock marks on a shelf's slots (bit = shelf slot). They exist only while the shelf is powered and the "swap" rule is on:
	 * they ride along when a powered shelf swaps items with the hotbar, and are removed when it is depowered, broken or the
	 * rule is turned off. Reading them is inert (a shelf has no menu and no hopper rules here).
	 */
	public static boolean shelfLock(net.minecraft.world.level.block.entity.ShelfBlockEntity shelf, int slot) {
		return slot >= 0 && slot < 64 && (shelf.getAttachedOrElse(PINS, 0L) >>> slot & 1L) != 0;
	}

	public static void setShelfLock(net.minecraft.world.level.block.entity.ShelfBlockEntity shelf, int slot, boolean on) {
		long mask = shelf.getAttachedOrElse(PINS, 0L);
		long next = on ? mask | (1L << slot) : mask & ~(1L << slot);
		if (next == mask) return;
		if (next == 0L) shelf.removeAttached(PINS);
		else shelf.setAttached(PINS, next);
		shelf.setChanged();
	}

	/** Forget every lock mark of a shelf (and who they belong to). */
	public static void clearShelfLocks(net.minecraft.world.level.block.entity.ShelfBlockEntity shelf) {
		if (shelf.getAttachedOrElse(PINS, 0L) != 0L || shelf.hasAttached(SHELF_OWNER)) {
			shelf.removeAttached(PINS);
			shelf.removeAttached(SHELF_OWNER);
			shelf.setChanged();
		}
	}

	/**
	 * The marks on a shelf belong to the player whose locks put them there. When another player swaps, the old marks are dropped
	 * first, so nobody receives a lock they didn't set (or hands one to someone else).
	 */
	public static void claimShelf(net.minecraft.world.level.block.entity.ShelfBlockEntity shelf, Player player) {
		String id = player.getStringUUID();
		String owner = shelf.getAttached(SHELF_OWNER);
		if (id.equals(owner)) return;
		if (owner != null) clearShelfLocks(shelf);
		shelf.setAttached(SHELF_OWNER, id);
	}

	/**
	 * The "keep the last item" rule as this side knows it: the server reads its rules file, the client the value the server last
	 * synced (so a client never guesses from its own local file).
	 */
	public static boolean keepRule(Player player) {
		return player.level().isClientSide() ? ClientPinState.keepLastItem() : SlotRules.keepLastItem();
	}

	/** The "hold all items" rule as this side knows it (the client uses the value the server last synced). */
	public static boolean holdRule(Player player) {
		return player.level().isClientSide() ? ClientPinState.holdAll() : SlotRules.holdAll();
	}

	/** The one last item of a stackable stack (tools and other unstackable items never count). */
	private static boolean lastItemOfStackable(ItemStack stack) {
		return stack.getCount() == 1 && stack.getMaxStackSize() > 1;
	}

	/**
	 * Rule "keep": the item in this hand is the last one of a locked, stackable stack, so placing or using it is refused (one item
	 * always stays); rule "hold": any item of a locked, stackable stack. Tools and other unstackable items are never affected.
	 */
	public static boolean keepsLastItem(Player player, net.minecraft.world.InteractionHand hand, ItemStack stack) {
		// Rule "hold": any stackable item of a locked stack is held; rule "keep": only the last one.
		if (stack.isEmpty() || stack.getMaxStackSize() <= 1) return false;
		if (!(holdRule(player) || (keepRule(player) && lastItemOfStackable(stack)))) return false;
		Inventory inventory = player.getInventory();
		int slot = hand == net.minecraft.world.InteractionHand.MAIN_HAND ? inventory.getSelectedSlot() : OFFHAND_SLOT;
		return isPinned(player, inventory, slot);
	}

	/**
	 * Would a middle-click refill do something: the selected hotbar slot is locked and down to its one last item, and the main
	 * inventory (slots 9-35) holds more of that item (a locked source slot only counts what is above its last item). Used by the
	 * client to decide whether to take over the click and by the server before it moves anything, so both always agree.
	 */
	public static boolean canRefillSelected(Player player) {
		Inventory inventory = player.getInventory();
		int selected = inventory.getSelectedSlot();
		ItemStack target = inventory.getItem(selected);
		if (!keepRule(player) || !lastItemOfStackable(target) || !isPinned(player, inventory, selected)) return false;
		for (int i = Inventory.SELECTION_SIZE; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack source = inventory.getItem(i);
			if (ItemStack.isSameItemSameComponents(source, target) && (source.getCount() > 1 || !isPinned(player, inventory, i))) return true;
		}
		return false;
	}

	/** Middle-click refill: top the locked selected slot up to a full stack from the main inventory, in slot order. */
	public static void refillSelected(Player player) {
		if (!canRefillSelected(player)) return;
		Inventory inventory = player.getInventory();
		ItemStack target = inventory.getItem(inventory.getSelectedSlot());
		int missing = target.getMaxStackSize() - target.getCount();
		for (int i = Inventory.SELECTION_SIZE; i < Inventory.INVENTORY_SIZE && missing > 0; i++) {
			ItemStack source = inventory.getItem(i);
			if (source.isEmpty() || !ItemStack.isSameItemSameComponents(source, target)) continue;
			int available = isPinned(player, inventory, i) ? source.getCount() - 1 : source.getCount();
			int moved = Math.min(missing, available);
			if (moved <= 0) continue;
			source.shrink(moved);
			target.grow(moved);
			missing -= moved;
		}
		inventory.setChanged();
		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) serverPlayer.inventoryMenu.broadcastChanges();
	}

	/** Inventory slots that can be locked: 0-35 (hotbar and main inventory), 36-39 (armor, feet to head) and 40 (offhand). */
	public static final int LOCKABLE_INVENTORY_SLOTS = 41;
	public static final int OFFHAND_SLOT = 40;

	/** After death: put the items still sitting in locked slots of the old inventory into the same slots of the new one. */
	public static void carryLockedOver(Inventory from, Inventory to) {
		for (int i = 0; i < LOCKABLE_INVENTORY_SLOTS; i++) {
			ItemStack stack = from.getItem(i);
			if (!stack.isEmpty() && to.getItem(i).isEmpty() && isPinnedServer(from, i)) to.setItem(i, stack.copy());
		}
	}

	/**
	 * The stored lock mark of a slot of a player's own inventory, whether or not locks are active at the moment (in creative they
	 * are hidden but kept, and the marks must keep following their items).
	 */
	public static boolean rawLock(Inventory inventory, int slot) {
		return slot >= 0 && slot < LOCKABLE_INVENTORY_SLOTS && bit(inventory.player, PINS, slot);
	}

	/** Set or clear the stored lock mark of one slot, active or not (used when a swap carries a mark to another slot). */
	public static void setRawLock(Inventory inventory, int slot, boolean on) {
		if (slot < 0 || slot >= LOCKABLE_INVENTORY_SLOTS) return;
		long mask = inventory.player.getAttachedOrElse(PINS, 0L);
		long next = on ? mask | (1L << slot) : mask & ~(1L << slot);
		if (next == mask) return;
		inventory.player.setAttached(PINS, next);
		markDirty();
	}

	/** Exchange the stored lock marks of two inventory slots (the lock travels with the item when the two items swap places). Server side. */
	public static void swapLocks(Inventory inventory, int a, int b) {
		boolean lockedA = rawLock(inventory, a);
		boolean lockedB = rawLock(inventory, b);
		if (lockedA == lockedB) return;
		setRawLock(inventory, a, lockedB);
		setRawLock(inventory, b, lockedA);
	}

	/**
	 * A player in creative mode has no inventory locks: they are neither shown nor enforced nor changeable there. The marks are
	 * kept, so they come back when the player is in survival or adventure again. (Not configurable.)
	 */
	private static boolean inactive(Object target) {
		return target instanceof Player player && player.isCreative();
	}

	/** Called from mod init so the attachment types are registered before any world data is loaded. */
	public static void init() {}

	/** Where the bit for (container, slot) lives. */
	private record Owner(AttachmentTarget target, int bit) {}

	private static Owner resolve(Container c, int idx) {
		if (c instanceof Inventory inv) {
			// Hotbar, main inventory, armor and offhand.
			return idx >= 0 && idx < LOCKABLE_INVENTORY_SLOTS ? new Owner(inv.player, idx) : null;
		}
		if (c instanceof CompoundContainer cc) { // double chest: two block entities
			CompoundAccess a = (CompoundAccess) cc;
			int firstSize = a.pinned$first().getContainerSize();
			return idx < firstSize ? resolve(a.pinned$first(), idx) : resolve(a.pinned$second(), idx - firstSize);
		}
		// Chest (incl. trapped), barrel, hopper, dispenser, dropper (extends dispenser) and shulker box.
		boolean supported = c instanceof ChestBlockEntity || c instanceof BarrelBlockEntity || c instanceof HopperBlockEntity
			|| c instanceof DispenserBlockEntity || c instanceof ShulkerBoxBlockEntity || c instanceof CrafterBlockEntity;
		if (supported && idx >= 0 && idx < 64) {
			return new Owner((BlockEntity) c, idx);
		}
		// Hopper minecart: an entity, which also carries data attachments.
		if (c instanceof MinecartHopper && idx >= 0 && idx < 64) {
			return new Owner((AttachmentTarget) c, idx);
		}
		return null;
	}

	private static boolean bit(AttachmentTarget t, AttachmentType<Long> type, int bit) {
		return (t.getAttachedOrElse(type, 0L) >>> bit & 1L) != 0;
	}

	/**
	 * The whole 64-bit mask (kind 0 = locked, 1 = blocked, 2 = frozen) of a container in ONE lookup, with the rule
	 * switches applied; bit i = slot i. Double chests combine both halves. Used by the per-tick sync and comparators,
	 * which would otherwise resolve the owner once per slot.
	 */
	public static long mask(Container c, int kind) {
		if (c instanceof CompoundContainer cc) {
			CompoundAccess a = (CompoundAccess) cc;
			Container first = a.pinned$first();
			return mask(first, kind) | (mask(a.pinned$second(), kind) << first.getContainerSize());
		}
		Owner o = resolve(c, 0); // the owner is the same for every slot of a simple container
		if (o == null || inactive(o.target) || !SlotRules.enabled(ContainerKind.of(o.target), kind)) return 0L;
		if (kind == 2 && frozenUnavailable(o.target)) return 0L;
		return o.target.getAttachedOrElse(kind == 0 ? PINS : kind == 1 ? BLOCKS : COUNTS, 0L);
	}

	/** Authoritative (server-side) LOCKED lookup. Safe to call for any container. */
	public static boolean isPinnedServer(Container c, int idx) {
		Owner o = resolve(c, idx);
		return o != null && !inactive(o.target) && SlotRules.enabled(ContainerKind.of(o.target), 0) && bit(o.target, PINS, o.bit);
	}

	/** Authoritative (server-side) BLOCKED lookup. */
	public static boolean isBlockedServer(Container c, int idx) {
		Owner o = resolve(c, idx);
		return o != null && SlotRules.enabled(ContainerKind.of(o.target), 1) && bit(o.target, BLOCKS, o.bit);
	}

	/** Side-aware LOCKED lookup for code that runs on both client and server (menus, inventory). */
	public static boolean isPinned(Player player, Container c, int idx) {
		return sideAware(player, c, idx, false);
	}

	/** Side-aware FROZEN lookup, like isPinned. */
	public static boolean isFrozen(Player player, Container c, int idx) {
		return sideAware(player, c, idx, true);
	}

	private static boolean sideAware(Player player, Container c, int idx, boolean frozen) {
		if (!player.level().isClientSide()) {
			return frozen ? isFrozenServer(c, idx) : isPinnedServer(c, idx);
		}
		// Creative item picker: it swaps in its own menu (id 0, not the inventory menu) whose slot numbers
		// don't match the server's, so we can't use the synced set.
		if (player.containerMenu.containerId == 0 && player.containerMenu != player.inventoryMenu) return false;
		int id = player.containerMenu.containerId;
		// Fast path (in-game hotbar HUD, no screen open): the player's own menu, slot numbers are fixed.
		if (c instanceof Inventory && player.containerMenu == player.inventoryMenu && idx >= 0 && idx < 36) {
			int menuSlot = idx < 9 ? 36 + idx : idx;
			return frozen ? ClientPinState.isFrozen(id, menuSlot) : ClientPinState.isPinned(id, menuSlot);
		}
		// Client: use the pin set the server synced for the currently open menu.
		for (Slot s : player.containerMenu.slots) {
			if (s.container == c && s.getContainerSlot() == idx) {
				return frozen ? ClientPinState.isFrozen(id, s.index) : ClientPinState.isPinned(id, s.index);
			}
		}
		return false;
	}

	/** True while a double-click "collect all" runs on this thread: it must not take from locked or frozen container slots. */
	private static final ThreadLocal<Boolean> COLLECTING = ThreadLocal.withInitial(() -> false);
	public static boolean collecting() { return COLLECTING.get(); }
	public static void setCollecting(boolean on) { COLLECTING.set(on); }

	/**
	 * Locks on the player's own inventory fully lock the slot against the player (shift-click, Q, F, pickup).
	 * Locks elsewhere do NOT restrict players taking or adding items; they only affect hoppers/droppers.
	 * (The one exception is Q/throw, which the menu mixin refuses on any locked slot.)
	 */
	public static boolean isPlayerLocked(Player player, Container c, int idx) {
		return c instanceof Inventory && isPinned(player, c, idx);
	}

	/** Authoritative (server-side) FROZEN lookup. */
	public static boolean isFrozenServer(Container c, int idx) {
		Owner o = resolve(c, idx);
		return o != null && SlotRules.enabled(ContainerKind.of(o.target), 2) && !frozenUnavailable(o.target) && bit(o.target, COUNTS, o.bit);
	}

	/**
	 * Toggle (value 0) or set on/off (1/2) a state on the server: mode 0 = LOCKED, 1 = BLOCKED, 2 = FROZEN. The states exclude each other.
	 * Returns false if unsupported (BLOCKED and FROZEN are not available on the player inventory).
	 */
	public static boolean toggle(Container c, int idx, int mode, int value) {
		Owner o = resolve(c, idx);
		if (o == null || mode < 0 || mode > 2 || (mode != 0 && o.target instanceof Player) || inactive(o.target)) return false;
		AttachmentType<?>[] types = {PINS, BLOCKS, COUNTS};
		long bit = 1L << o.bit;
		@SuppressWarnings("unchecked") AttachmentType<Long> own = (AttachmentType<Long>) types[mode];
		long ownMask = o.target.getAttachedOrElse(own, 0L);
		boolean wasOn = (ownMask & bit) != 0;
		boolean turnOn = value == 0 ? !wasOn : value == 1; // 0 toggle, 1 set on, 2 set off
		if (turnOn == wasOn) return true; // already in the wanted state (drag over a slot that is already set)
		if (turnOn && !SlotRules.enabled(ContainerKind.of(o.target), mode)) return false; // state turned off for this kind of container (clearing is always allowed)
		if (turnOn && mode == 2 && frozenUnavailable(o.target)) return false; // not while this kind's comparator rule is on
		if (turnOn && mode == 1 && !c.getItem(idx).isEmpty()) return false; // only an empty slot can be blocked (locking/freezing a filled one is fine)
		o.target.setAttached(own, turnOn ? ownMask | bit : ownMask & ~bit);
		if (turnOn) {
			for (int i = 0; i < 3; i++) {
				if (i == mode) continue;
				@SuppressWarnings("unchecked") AttachmentType<Long> other = (AttachmentType<Long>) types[i];
				o.target.setAttached(other, o.target.getAttachedOrElse(other, 0L) & ~bit);
			}
		}
		markDirty();
		if (o.target instanceof BlockEntity be) be.setChanged();
		if (o.target instanceof Player) return true; // a player's slot: nothing to wake up, and armor/offhand writes have side effects
		// Re-set the slot to itself: Lithium's hoppers cache "nothing to transfer" until the
		// inventory changes, so this wakes them up after the rules changed.
		ItemStack stack = c.getItem(idx);
		c.setItem(idx, stack);
		c.setChanged();
		return true;
	}

	/** Block-entity-direct checks (used by the hopper-facing mixin). */
	public static boolean isPinnedHolder(Object holder, int idx) {
		return idx >= 0 && idx < 64 && SlotRules.enabled(ContainerKind.of(holder), 0) && holder instanceof AttachmentTarget t && bit(t, PINS, idx);
	}

	public static boolean isBlockedHolder(Object holder, int idx) {
		return idx >= 0 && idx < 64 && SlotRules.enabled(ContainerKind.of(holder), 1) && holder instanceof AttachmentTarget t && bit(t, BLOCKS, idx);
	}

	public static boolean isFrozenHolder(Object holder, int idx) {
		return idx >= 0 && idx < 64 && SlotRules.enabled(ContainerKind.of(holder), 2) && !frozenUnavailable(holder) && holder instanceof AttachmentTarget t && bit(t, COUNTS, idx);
	}

	/** Hopper-facing rule for taking from a slot (shared by block entities and the hopper minecart). */
	public static boolean canTake(Container holder, int slot) {
		if (isBlockedHolder(holder, slot) || isFrozenHolder(holder, slot)) return false;
		return !(isPinnedHolder(holder, slot) && holder.getItem(slot).getCount() <= 1);
	}

	/** Hopper-facing rule for inserting into a slot. */
	public static boolean canPlace(Container holder, int slot, ItemStack stack) {
		if (isBlockedHolder(holder, slot) || isFrozenHolder(holder, slot)) return false;
		if (!isPinnedHolder(holder, slot)) return true;
		ItemStack current = holder.getItem(slot);
		return current.isEmpty() || ItemStack.isSameItemSameComponents(current, stack);
	}
}
