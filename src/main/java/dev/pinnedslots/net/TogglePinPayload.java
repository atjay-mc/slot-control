package dev.pinnedslots.net;

import dev.pinnedslots.PinnedSlots;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S: toggle a state (mode 0 = LOCKED, 1 = BLOCKED, 2 = FROZEN); value 0 = toggle, 1 = set on, 2 = set off (used when dragging over slots) on menu slot {@code slotIndex} of menu {@code containerId}. */
public record TogglePinPayload(int containerId, int slotIndex, int mode, int value) implements CustomPacketPayload {
	public static final Type<TogglePinPayload> TYPE =
		new Type<>(Identifier.fromNamespaceAndPath(PinnedSlots.MOD_ID, "toggle_pin"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TogglePinPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, TogglePinPayload::containerId,
		ByteBufCodecs.VAR_INT, TogglePinPayload::slotIndex,
		ByteBufCodecs.VAR_INT, TogglePinPayload::mode,
		ByteBufCodecs.VAR_INT, TogglePinPayload::value,
		TogglePinPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
