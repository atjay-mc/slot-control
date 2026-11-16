package dev.pinnedslots;

import dev.pinnedslots.net.PinSyncPayload;
import dev.pinnedslots.net.TogglePinPayload;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

public class PinnedSlots implements ModInitializer {
	public static final String MOD_ID = "pinned_slots";
	public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(MOD_ID);

	/** What we last told each player, so we only send on change. */
	private record Sent(int containerId, BitSet pins, BitSet blocks, BitSet counts, BitSet supported) {}
	/** The menu instance and pin version we last evaluated for each player. */
	private record Seen(AbstractContainerMenu menu, int version) {}
	private static final Map<UUID, Seen> SEEN = new HashMap<>();
	private static final Map<UUID, Sent> LAST_SENT = new HashMap<>();

	@Override
	public void onInitialize() {
		PinStore.init(); // register attachment types early (otherwise saved pins are skipped as unknown)
		PayloadTypeRegistry.serverboundPlay().register(TogglePinPayload.TYPE, TogglePinPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PinSyncPayload.TYPE, PinSyncPayload.CODEC);

		// Toggle request: validate against the menu the player really has open.
		ServerPlayNetworking.registerGlobalReceiver(TogglePinPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			// Same rule as the Crafter's slot toggle: whoever has the container open can change it (the state belongs to the
			// block and is shared by everyone), except spectators.
			if (player.isSpectator()) return;
			AbstractContainerMenu menu = player.containerMenu;
			if (menu.containerId != payload.containerId() || !menu.stillValid(player)) return;
			if (payload.slotIndex() < 0 || payload.slotIndex() >= menu.slots.size()) return;
			Slot slot = menu.slots.get(payload.slotIndex());
			PinStore.toggle(slot.container, slot.getContainerSlot(), payload.mode(), payload.value()); // ignores unsupported slots
		});

		// Sync: send the pinned-slot set of each player's open menu when it may have changed. Pins only change through
		// PinStore.toggle / the rule switches (PinStore.version) or when the player opens another menu, so a player whose
		// menu and the version are unchanged costs nothing. This also covers pins toggled by other players.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 100 == 0) PinnedRules.reloadIfChanged(); // admin edits to the rules file apply live
			int version = PinStore.version();
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				AbstractContainerMenu menu = player.containerMenu;
				Seen seen = SEEN.get(player.getUUID());
				if (seen != null && seen.menu() == menu && seen.version() == version) continue;
				SEEN.put(player.getUUID(), new Seen(menu, version));

				BitSet pins = new BitSet();
				BitSet blocks = new BitSet();
				BitSet counts = new BitSet();
				BitSet supported = new BitSet();
				// One mask lookup per distinct container, then plain bit tests per slot.
				Map<Container, long[]> masks = new IdentityHashMap<>(4);
				for (Slot slot : menu.slots) {
					int bit = slot.getContainerSlot();
					if (!PinStore.supports(slot.container, bit)) continue;
					supported.set(slot.index);
					long[] m = masks.computeIfAbsent(slot.container, c -> new long[] {PinStore.mask(c, 0), PinStore.mask(c, 1), PinStore.mask(c, 2)});
					if ((m[0] >>> bit & 1L) != 0) pins.set(slot.index);
					if ((m[1] >>> bit & 1L) != 0) blocks.set(slot.index);
					if ((m[2] >>> bit & 1L) != 0) counts.set(slot.index);
				}
				// Always send for a menu that has pinnable slots (so the client learns which they are); nothing to say otherwise.
				boolean empty = supported.isEmpty();
				Sent prev = LAST_SENT.get(player.getUUID());
				boolean same = prev != null
					? pins.equals(prev.pins()) && blocks.equals(prev.blocks()) && counts.equals(prev.counts())
						&& supported.equals(prev.supported()) && (empty || prev.containerId() == menu.containerId)
					: empty;
				if (same) continue;
				LAST_SENT.put(player.getUUID(), new Sent(menu.containerId, pins, blocks, counts, supported));
				ServerPlayNetworking.send(player, new PinSyncPayload(menu.containerId, pins, blocks, counts, supported));
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> { LAST_SENT.remove(handler.getPlayer().getUUID()); SEEN.remove(handler.getPlayer().getUUID()); });
	}
}
