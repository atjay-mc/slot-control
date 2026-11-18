package dev.slotcontrol;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The rules, stored in config/slot_control_rules.json. Switch indexes: lock, disable, freeze, redstone, output, swap, stack, keep, death, hold.
 * Every real container kind (ContainerKind) has its own slot-state and comparator switches, and a few switches live on one kind or
 * on a rule group: output (hopper), keep (player), swap (shelf group), stack (the all-containers group). Per container:
 *  - lock / disable / freeze: whether that slot state can be used on that kind. A turned-off state can't be set and any
 *    existing marks of it are ignored (but kept, so turning it on again restores them);
 *  - redstone: the comparator rule. On: disabled slots are left out of the comparator signal (15 if all are disabled),
 *    a locked slot only counts the items above its reference item, and frozen slots are not available. Off: disabled slots
 *    count as full like a Crafter's, locked and frozen read normally. Default: on for droppers, dispensers and crafters, off elsewhere. On a crafter the rule is about locked reference items
 *    only (a lone reference item isn't counted in its signal); frozen and disabled aren't part of it there.
 * The server's copy decides. The player inventory and the crafter only have the lock switch (the player also has keep, death and hold).
 * Edit the file, use Mod Menu, or use /slotcontrol; the file is re-read while the server runs.
 */
public final class SlotRules {
	/** Switch indexes: the first three are also the slot states (0 = locked, 1 = disabled, 2 = frozen). */
	public static final int LOCK = 0, DISABLE = 1, FREEZE = 2, REDSTONE = 3, OUTPUT = 4, SWAP = 5, STACK = 6, KEEP = 7, DEATH = 8, HOLD = 9;
	public static final String[] NAMES = {"lock", "disable", "freeze", "redstone", "output", "swap", "stack", "keep", "death", "hold"};

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("slot_control_rules.json");
	private static volatile boolean[][] rules = defaults(); // [kind][switch]; replaced as a whole, never edited in place

	static {
		load();
	}

	private SlotRules() {}

	private static boolean[][] defaults() {
		boolean[][] r = new boolean[ContainerKind.values().length][NAMES.length];
		for (ContainerKind k : ContainerKind.values()) {
			r[k.ordinal()][LOCK] = true;
			r[k.ordinal()][DISABLE] = k.supportsState(DISABLE);
			r[k.ordinal()][FREEZE] = k.supportsState(FREEZE);
			r[k.ordinal()][REDSTONE] = k == ContainerKind.DROPPER || k == ContainerKind.DISPENSER || k == ContainerKind.CRAFTER;
			r[k.ordinal()][OUTPUT] = false; // hoppers: locked slots output first is opt-in
			r[k.ordinal()][STACK] = k.hasStackRule(); // fill unfinished stacks first: on by default
		}
		return r;
	}

	/** The default switches, [kind][switch] (a fresh copy), for the settings screen's "Reset all". */
	public static boolean[][] defaultValues() {
		return defaults();
	}

	/** Is the slot state (0 = locked, 1 = disabled, 2 = frozen) on for this kind? Unknown kinds are not restricted. */
	public static boolean enabled(ContainerKind kind, int mode) {
		if (kind == null) return true;
		return kind.supportsState(mode) && rules[kind.ordinal()][mode];
	}

	/**
	 * Your own inventory: the last item of a locked slot (stackable items only) can't be placed or used (default off), so one
	 * item always stays as a reference. Single tools and weapons are not affected.
	 */
	public static boolean keepLastItem() {
		return rules[ContainerKind.PLAYER.ordinal()][KEEP] && !holdAll(); // hold supersedes keep: keep is inactive (but remembered) while hold is on
	}

	/**
	 * Your own inventory: a locked slot keeps its whole count, like a frozen container slot (default off). Q, Ctrl+Q, number-key
	 * swaps and shift-click with a container open take nothing, and a stackable stack in hand can't be placed or used at all.
	 * Rearranging inside your own inventory screen is still fine. While on, "keep" has no effect.
	 */
	public static boolean holdAll() {
		return rules[ContainerKind.PLAYER.ordinal()][HOLD];
	}

	/**
	 * Your own inventory: when you die with the keepInventory game rule OFF, the items in locked slots (hotbar, inventory, armor
	 * and offhand) stay with you and everything else drops as usual (default off). With keepInventory ON this has no effect.
	 */
	public static boolean deathKeepsLocked() {
		return rules[ContainerKind.PLAYER.ordinal()][DEATH];
	}

	/**
	 * Hoppers and droppers put an item into an unfinished stack of the same item before an empty slot (default on). One switch
	 * for every container with slots except the crafter; it is stored under "containers".
	 */
	public static boolean fillStacksFirst() {
		return rules[ContainerKind.CONTAINERS.ordinal()][STACK];
	}

	/** Shelves: locks travel with items through powered shelf swaps (default off: locked hotbar slots are left alone). */
	public static boolean shelfLocksTravel() {
		return rules[ContainerKind.SHELF.ordinal()][SWAP];
	}

	/** Hoppers: a hopper with locked slots sends the surplus of those slots to the container it faces first (default off). */
	public static boolean hopperOutputFirst() {
		return rules[ContainerKind.HOPPER.ordinal()][OUTPUT];
	}

	/** Is the comparator rule on for this kind? */
	public static boolean comparator(ContainerKind kind) {
		return kind != null && kind.hasComparatorRule() && rules[kind.ordinal()][REDSTONE];
	}

	/** The raw value of a switch (false for ones the kind doesn't have). */
	public static boolean get(ContainerKind kind, int index) {
		if (!kind.has(index)) return false;
		return rules[kind.ordinal()][index];
	}

	/** A copy of all switches, [kind][switch], for the settings screen. */
	public static boolean[][] snapshot() {
		boolean[][] copy = new boolean[rules.length][];
		for (int i = 0; i < rules.length; i++) copy[i] = rules[i].clone();
		return copy;
	}

	/** Replace all switches and save. */
	public static void apply(boolean[][] values) {
		boolean[][] next = defaults();
		for (ContainerKind k : ContainerKind.values()) {
			for (int s = 0; s < NAMES.length; s++) {
				if (k.has(s)) next[k.ordinal()][s] = values[k.ordinal()][s];
			}
		}
		commit(next);
	}

	/** Back to the defaults, saved. */
	public static void reset() {
		commit(defaults());
	}

	/** Set one switch of one kind and save. Returns false if the kind doesn't have that switch. */
	public static boolean set(ContainerKind kind, int index, boolean value) {
		if (!kind.has(index)) return false;
		boolean[][] next = snapshot();
		next[kind.ordinal()][index] = value;
		commit(next);
		return true;
	}

	/** Set one switch on every kind that has it, and save. */
	public static void setAll(int index, boolean value) {
		boolean[][] next = snapshot();
		for (ContainerKind k : ContainerKind.values()) {
			if (k.has(index)) next[k.ordinal()][index] = value;
		}
		commit(next);
	}

	/** Shorthand for tests: the three slot states for every kind, comparator rule untouched. */
	public static void set(boolean lockOn, boolean blockOn, boolean freezeOn) {
		boolean[][] next = snapshot();
		for (ContainerKind k : ContainerKind.values()) {
			next[k.ordinal()][LOCK] = lockOn;
			if (k.supportsState(DISABLE)) next[k.ordinal()][DISABLE] = blockOn;
			if (k.supportsState(FREEZE)) next[k.ordinal()][FREEZE] = freezeOn;
		}
		commit(next);
	}

	/** Shorthand for tests and the old single switch: as above, and the comparator rule for droppers and dispensers only. */
	public static void set(boolean lockOn, boolean blockOn, boolean freezeOn, boolean dropperDispenserRedstone) {
		set(lockOn, blockOn, freezeOn);
		set(ContainerKind.DROPPER, REDSTONE, dropperDispenserRedstone);
		set(ContainerKind.DISPENSER, REDSTONE, dropperDispenserRedstone);
	}

	private static void commit(boolean[][] next) {
		rules = next;
		PinStore.markDirty();
		save();
	}

	private static void save() {
		JsonObject o = new JsonObject();
		for (ContainerKind k : ContainerKind.values()) {
			JsonObject kind = new JsonObject();
			for (int s = 0; s < NAMES.length; s++) {
				if (k.has(s)) kind.addProperty(NAMES[s], rules[k.ordinal()][s]);
			}
			o.add(k.id, kind);
		}
		try {
			Files.writeString(FILE, new GsonBuilder().setPrettyPrinting().create().toJson(o));
			lastModified = Files.getLastModifiedTime(FILE).toMillis(); // our own write is not an outside edit
		} catch (Exception e) {
			SlotControl.LOGGER.warn("Could not save {}", FILE, e);
		}
	}

	private static long lastModified = -1;

	/** Re-read the file if it changed on disk (server admins edit it while the server runs). Cheap: one stat call. */
	public static void reloadIfChanged() {
		try {
			long m = Files.exists(FILE) ? Files.getLastModifiedTime(FILE).toMillis() : -1;
			if (m == lastModified) return;
			load();
			PinStore.markDirty(); // clients must be told which states are on now
		} catch (Exception ignored) {}
	}

	/**
	 * All-or-nothing: everything is parsed first, so a bad file never leaves a half-applied state. A switch missing from the file
	 * keeps its default. The first version of the file had four flat keys (lock, disable, freeze, comparatorIgnoresDisabled);
	 * they are still understood and apply to every kind (the comparator one to droppers and dispensers).
	 */
	private static void load() {
		try {
			if (!Files.exists(FILE)) { lastModified = -1; return; }
			lastModified = Files.getLastModifiedTime(FILE).toMillis();
			JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
			boolean[][] next = defaults();
			for (ContainerKind k : ContainerKind.values()) {
				for (int s = 0; s < NAMES.length; s++) {
					boolean has = k.has(s);
					if (!has) continue;
					JsonElement flat = flat(o, s);
					if (flat != null && (s != REDSTONE || defaults()[k.ordinal()][REDSTONE])) next[k.ordinal()][s] = flat.getAsBoolean();
					if (o.has(k.id) && o.get(k.id).getAsJsonObject().has(NAMES[s])) next[k.ordinal()][s] = o.get(k.id).getAsJsonObject().get(NAMES[s]).getAsBoolean();
				}
			}
			rules = next;
		} catch (Exception e) {
			SlotControl.LOGGER.warn("Could not read {}, keeping the current rules", FILE, e);
		}
	}

	/** A value from the old flat file format, or null. */
	private static JsonElement flat(JsonObject o, int s) {
		return switch (s) {
			case LOCK -> o.get("lock");
			case DISABLE -> o.has("disable") ? o.get("disable") : o.get("block"); // "block" is the oldest key name
			case FREEZE -> o.get("freeze");
			case REDSTONE -> o.get("comparatorIgnoresDisabled");
			default -> null; // newer switches have no flat key
		};
	}
}
