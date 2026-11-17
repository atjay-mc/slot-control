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
		if (c instanceof Inventory) return idx < 36;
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

	/** Called from mod init so the attachment types are registered before any world data is loaded. */
	public static void init() {}

	/** Where the bit for (container, slot) lives. */
	private record Owner(AttachmentTarget target, int bit) {}

	private static Owner resolve(Container c, int idx) {
		if (c instanceof Inventory inv) {
			// Hotbar + main inventory only (armor/offhand are not pinnable).
			return idx >= 0 && idx < 36 ? new Owner(inv.player, idx) : null;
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
		if (o == null || !SlotRules.enabled(ContainerKind.of(o.target), kind)) return 0L;
		if (kind == 2 && frozenUnavailable(o.target)) return 0L;
		return o.target.getAttachedOrElse(kind == 0 ? PINS : kind == 1 ? BLOCKS : COUNTS, 0L);
	}

	/** Authoritative (server-side) LOCKED lookup. Safe to call for any container. */
	public static boolean isPinnedServer(Container c, int idx) {
		Owner o = resolve(c, idx);
		return o != null && SlotRules.enabled(ContainerKind.of(o.target), 0) && bit(o.target, PINS, o.bit);
	}

	/** Authoritative (server-side) BLOCKED lookup. */
	public static boolean isBlockedServer(Container c, int idx) {
		Owner o = resolve(c, idx);
		return o != null && SlotRules.enabled(ContainerKind.of(o.target), 1) && bit(o.target, BLOCKS, o.bit);
	}

	/** Side-aware LOCKED lookup for code that runs on both client and server (menus, inventory). */
	public static boolean isPinned(Player player, Container c, int idx) {
		if (!player.level().isClientSide()) {
			return isPinnedServer(c, idx);
		}
		// Creative item picker: it swaps in its own menu (id 0, not the inventory menu) whose slot numbers
		// don't match the server's, so we can't use the synced set.
		if (player.containerMenu.containerId == 0 && player.containerMenu != player.inventoryMenu) return false;
		// Fast path (in-game hotbar HUD, no screen open): the player's own menu, slot numbers are fixed.
		if (c instanceof Inventory && player.containerMenu == player.inventoryMenu && idx >= 0 && idx < 36) {
			return ClientPinState.isPinned(player.containerMenu.containerId, idx < 9 ? 36 + idx : idx);
		}
		// Client: use the pin set the server synced for the currently open menu.
		for (Slot s : player.containerMenu.slots) {
			if (s.container == c && s.getContainerSlot() == idx) {
				return ClientPinState.isPinned(player.containerMenu.containerId, s.index);
			}
		}
		return false;
	}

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
		if (o == null || mode < 0 || mode > 2 || (mode != 0 && o.target instanceof Player)) return false;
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
