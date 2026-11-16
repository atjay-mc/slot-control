package dev.pinnedslots;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Which slot states are enabled, stored in config/pinned_slots_rules.json. The server's copy decides:
 * a disabled state can't be set and any existing marks of it are ignored (but kept, so enabling it again restores them).
 */
public final class PinnedRules {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pinned_slots_rules.json");
	private static volatile boolean lock = true, block = true, freeze = true;

	static {
		load();
	}

	private PinnedRules() {}

	public static boolean lock() { return lock; }
	public static boolean block() { return block; }
	public static boolean freeze() { return freeze; }

	/** mode 0 = locked, 1 = blocked, 2 = frozen. */
	public static boolean enabled(int mode) {
		return mode == 0 ? lock : mode == 1 ? block : freeze;
	}

	public static void set(boolean lockOn, boolean blockOn, boolean freezeOn) {
		lock = lockOn;
		block = blockOn;
		freeze = freezeOn;
		PinStore.markDirty();
		JsonObject o = new JsonObject();
		o.addProperty("lock", lockOn);
		o.addProperty("disable", blockOn);
		o.addProperty("freeze", freezeOn);
		try {
			Files.writeString(FILE, o.toString());
			lastModified = Files.getLastModifiedTime(FILE).toMillis(); // our own write is not an outside edit
		} catch (Exception e) {
			PinnedSlots.LOGGER.warn("Could not save {}", FILE, e);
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

	/** All-or-nothing: the three values are parsed first, so a bad file never leaves a half-applied state. */
	private static void load() {
		try {
			if (!Files.exists(FILE)) { lastModified = -1; return; }
			lastModified = Files.getLastModifiedTime(FILE).toMillis();
			JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
			boolean l = !o.has("lock") || o.get("lock").getAsBoolean();
			String bk = o.has("disable") ? "disable" : "block"; // "block" is the older key name
			boolean b = !o.has(bk) || o.get(bk).getAsBoolean();
			boolean f = !o.has("freeze") || o.get("freeze").getAsBoolean();
			lock = l; block = b; freeze = f;
		} catch (Exception e) {
			PinnedSlots.LOGGER.warn("Could not read {}, keeping the current rules", FILE, e);
		}
	}
}
