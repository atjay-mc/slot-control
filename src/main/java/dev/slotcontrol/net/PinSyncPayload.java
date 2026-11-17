package dev.slotcontrol.net;

import dev.slotcontrol.SlotControl;
import java.util.BitSet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** S2C: the locked, blocked and frozen menu-slot indices for menu {@code containerId}, plus which slots can be pinned at all. */
public record PinSyncPayload(int containerId, BitSet pins, BitSet blocks, BitSet counts, BitSet supported) implements CustomPacketPayload {
	public static final Type<PinSyncPayload> TYPE =
		new Type<>(Identifier.fromNamespaceAndPath(SlotControl.MOD_ID, "pin_sync"));
	private static final StreamCodec<RegistryFriendlyByteBuf, BitSet> BITS =
		StreamCodec.of((buf, v) -> buf.writeBitSet(v), buf -> buf.readBitSet());
	public static final StreamCodec<RegistryFriendlyByteBuf, PinSyncPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, PinSyncPayload::containerId,
		BITS, PinSyncPayload::pins,
		BITS, PinSyncPayload::blocks,
		BITS, PinSyncPayload::counts,
		BITS, PinSyncPayload::supported,
		PinSyncPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
