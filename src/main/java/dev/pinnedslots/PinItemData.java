package dev.pinnedslots;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/**
 * Shulker-box pins on the ITEM live inside the vanilla minecraft:custom_data component under "pinned_slots".
 * No custom data component type is registered, so removing the mod never makes vanilla drop or corrupt the item.
 */
public final class PinItemData {
	private static final String KEY = "pinned_slots";
	public static final String PINS = "pins", BLOCKS = "blocks", COUNTS = "counts";

	private PinItemData() {}

	/** The three masks stored in the item's custom_data (locked, blocked, frozen); copies the tag once. */
	public static long[] read(@Nullable CustomData data) {
		if (data == null) return new long[3];
		CompoundTag t = data.copyTag().getCompoundOrEmpty(KEY);
		return new long[] {t.getLongOr(PINS, 0L), t.getLongOr(BLOCKS, 0L), t.getLongOr(COUNTS, 0L)};
	}

	/** {@code base} with the three masks written (or the entry removed if all are zero). Null if the result is empty. */
	public static @Nullable CustomData with(@Nullable CustomData base, long pins, long blocks, long counts) {
		CompoundTag root = base == null ? new CompoundTag() : base.copyTag();
		if (pins == 0L && blocks == 0L && counts == 0L) {
			root.remove(KEY);
		} else {
			CompoundTag t = new CompoundTag();
			t.putLong(PINS, pins);
			t.putLong(BLOCKS, blocks);
			t.putLong(COUNTS, counts);
			root.put(KEY, t);
		}
		return root.isEmpty() ? null : CustomData.of(root);
	}

	/** The target's three masks: locked, blocked, frozen. */
	public static long[] masks(AttachmentTarget t) {
		return new long[] {t.getAttachedOrElse(PinStore.PINS, 0L), t.getAttachedOrElse(PinStore.BLOCKS, 0L), t.getAttachedOrElse(PinStore.COUNTS, 0L)};
	}

	public static boolean anySet(long[] m) {
		return m[0] != 0L || m[1] != 0L || m[2] != 0L;
	}

	/** Write the target's masks into the item's custom_data (only if any are set). */
	public static void stampItem(ItemStack stack, AttachmentTarget t) {
		long[] m = masks(t);
		if (!anySet(m)) return;
		CustomData merged = with(stack.get(DataComponents.CUSTOM_DATA), m[0], m[1], m[2]);
		if (merged != null) stack.set(DataComponents.CUSTOM_DATA, merged);
	}

	/** Read the masks from item custom_data into the target (a placed shulker); no-op if the item carries none. */
	public static void load(AttachmentTarget t, @Nullable CustomData data) {
		long[] m = read(data);
		if (!anySet(m)) return;
		t.setAttached(PinStore.PINS, m[0]);
		t.setAttached(PinStore.BLOCKS, m[1]);
		t.setAttached(PinStore.COUNTS, m[2]);
	}
}
