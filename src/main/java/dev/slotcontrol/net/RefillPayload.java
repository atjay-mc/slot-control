package dev.slotcontrol.net;

import dev.slotcontrol.SlotControl;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S: middle-click (Pick Block) with a locked hotbar slot down to its last item selected: refill it from the inventory. */
public record RefillPayload() implements CustomPacketPayload {
	public static final Type<RefillPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(SlotControl.MOD_ID, "refill"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RefillPayload> CODEC = StreamCodec.unit(new RefillPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
