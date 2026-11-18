package dev.slotcontrol;

import java.util.BitSet;

/** Client-side copy of the locked/blocked menu slots for the currently open menu (filled by the sync packet). */
public final class ClientPinState {
	private static int containerId = -1;
	private static BitSet pins = new BitSet();
	private static BitSet blocks = new BitSet();
	private static BitSet counts = new BitSet();
	private static BitSet supported = new BitSet();
	private static boolean hopperLocked;
	private static boolean keepLastItem;
	private static boolean holdAll;

	private ClientPinState() {}

	public static void set(int id, BitSet lockedSlots, BitSet blockedSlots, BitSet frozenSlots, BitSet pinnableSlots, boolean lockedHopper, boolean keepRule, boolean holdRule) {
		containerId = id;
		pins = lockedSlots;
		blocks = blockedSlots;
		counts = frozenSlots;
		supported = pinnableSlots;
		hopperLocked = lockedHopper;
		keepLastItem = keepRule;
		holdAll = holdRule;
	}

	/** Reset (disconnect / join): nothing from a previous world or server may linger. */
	public static void clear() {
		set(-1, new BitSet(), new BitSet(), new BitSet(), new BitSet(), false, false, false);
	}

	/** True if the server says this menu slot can be pinned (chest, barrel, ..., player inventory). */
	public static boolean isSupported(int menuContainerId, int menuSlotIndex) {
		return menuContainerId == containerId && supported.get(menuSlotIndex);
	}

	/** True if the synced state has no marked slots at all (lets per-frame drawing exit early). */
	public static boolean none() {
		return pins.isEmpty() && blocks.isEmpty() && counts.isEmpty();
	}

	/** True if the open menu is a hopper locked by redstone: its locked slots are drawn in the frozen colour (visual only). */
	public static boolean isHopperLocked(int menuContainerId) {
		return menuContainerId == containerId && hopperLocked;
	}

	/** The server's "keep the last item" rule, as last synced. */
	public static boolean keepLastItem() {
		return keepLastItem;
	}

	/** The server's "locked slots keep all items" rule, as last synced. */
	public static boolean holdAll() {
		return holdAll;
	}

	public static boolean isPinned(int menuContainerId, int menuSlotIndex) {
		return menuContainerId == containerId && pins.get(menuSlotIndex);
	}

	public static boolean isBlocked(int menuContainerId, int menuSlotIndex) {
		return menuContainerId == containerId && blocks.get(menuSlotIndex);
	}

	public static boolean isFrozen(int menuContainerId, int menuSlotIndex) {
		return menuContainerId == containerId && counts.get(menuSlotIndex);
	}
}
