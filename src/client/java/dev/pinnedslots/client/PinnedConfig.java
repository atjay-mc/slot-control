package dev.pinnedslots.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Client config: the background colors of locked and frozen slots, stored in config/pinned_slots.json.
 * Format: "#RRGGBB" (50% opacity) or "#AARRGGBB".
 */
public final class PinnedConfig {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pinned_slots.json");
	public static final String DEFAULT = "#80E8B730";        // gold
	public static final String DEFAULT_FROZEN = "#8040A0FF"; // blue
	private static String hex = DEFAULT;
	private static int argb = parse(DEFAULT);
	private static String frozenHex = DEFAULT_FROZEN;
	private static int frozenArgb = parse(DEFAULT_FROZEN);

	static {
		load();
	}

	private PinnedConfig() {}

	public static int color() { return argb; }
	public static String hex() { return hex; }
	public static int frozenColor() { return frozenArgb; }
	public static String frozenHex() { return frozenHex; }

	/** Parse "#RRGGBB" / "#AARRGGBB" (the # is optional). Returns the ARGB int, or null if invalid. */
	public static Integer tryParse(String text) {
		String h = text.trim();
		if (h.startsWith("#")) h = h.substring(1);
		if (h.length() != 6 && h.length() != 8) return null;
		for (int i = 0; i < h.length(); i++) {
			if (Character.digit(h.charAt(i), 16) < 0) return null; // hex digits only: no signs or spaces
		}
		long v = Long.parseLong(h, 16);
		return (int) (h.length() == 6 ? 0x80000000L | v : v);
	}

	private static int parse(String text) { return tryParse(text); }

	private static String normalize(String text) {
		return text.trim().startsWith("#") ? text.trim() : "#" + text.trim();
	}

	/** Apply and save both colors; invalid text is ignored for that color. */
	public static void set(String lockedText, String frozenText) {
		Integer l = tryParse(lockedText), f = tryParse(frozenText);
		if (l != null) { hex = normalize(lockedText); argb = l; }
		if (f != null) { frozenHex = normalize(frozenText); frozenArgb = f; }
		save();
	}

	private static void load() {
		try {
			if (!Files.exists(FILE)) { save(); return; }
			JsonObject json = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
			if (json.has("color")) {
				Integer p = tryParse(json.get("color").getAsString());
				if (p != null) { hex = json.get("color").getAsString(); argb = p; }
			}
			if (json.has("frozenColor")) {
				Integer p = tryParse(json.get("frozenColor").getAsString());
				if (p != null) { frozenHex = json.get("frozenColor").getAsString(); frozenArgb = p; }
			}
		} catch (Exception e) {
			// Bad or unreadable file: keep the defaults.
		}
	}

	private static void save() {
		try {
			JsonObject json = new JsonObject();
			json.addProperty("color", hex);
			json.addProperty("frozenColor", frozenHex);
			Files.writeString(FILE, json.toString());
		} catch (Exception ignored) {}
	}
}
