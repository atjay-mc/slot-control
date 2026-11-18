package dev.slotcontrol.net;

import dev.slotcontrol.SlotControl;
import java.util.BitSet;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * S2C: the locked, blocked and frozen menu-slot indices for menu {@code containerId}, plus which slots can be pinned at all,
 * whether the container is a hopper that is locked by redstone (a purely visual hint: its locked slots are then drawn like frozen ones),
 * and the server's "keep the last item" and "hold all items" rules, which the client needs to predict placing and refilling the same way the server does.
 */
public record PinSyncPayload(int containerId, BitSet pins, BitSet blocks, BitSet counts, BitSet supported, boolean hopperLocked, boolean keepLastItem, boolean holdAll) implements CustomPacketPayload {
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
		ByteBufCodecs.BOOL, PinSyncPayload::hopperLocked,
		ByteBufCodecs.BOOL, PinSyncPayload::keepLastItem,
		ByteBufCodecs.BOOL, PinSyncPayload::holdAll,
		PinSyncPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
