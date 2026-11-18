package dev.slotcontrol;

import dev.slotcontrol.net.PinSyncPayload;
import dev.slotcontrol.net.TogglePinPayload;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.gamerules.GameRules;

public class SlotControl implements ModInitializer {
	public static final String MOD_ID = "slot_control";
	public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(MOD_ID);

	/** What we last told each player, so we only send on change. */
	private record Sent(int containerId, BitSet pins, BitSet blocks, BitSet counts, BitSet supported, boolean hopperLocked, boolean keepLastItem, boolean holdAll) {}
	/** The menu instance and pin version we last evaluated for each player. */
	private record Seen(AbstractContainerMenu menu, int version, boolean hopperLocked, boolean creative) {}
	private static final Map<UUID, Seen> SEEN = new HashMap<>();
	private static final Map<UUID, Sent> LAST_SENT = new HashMap<>();

	@Override
	public void onInitialize() {
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> SlotCommands.register(dispatcher));
		PinStore.init(); // register attachment types early (otherwise saved pins are skipped as unknown)
		PayloadTypeRegistry.serverboundPlay().register(TogglePinPayload.TYPE, TogglePinPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.slotcontrol.net.RefillPayload.TYPE, dev.slotcontrol.net.RefillPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(dev.slotcontrol.net.RefillPayload.TYPE, (payload, context) -> PinStore.refillSelected(context.player()));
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
			if (server.getTickCount() % 100 == 0) SlotRules.reloadIfChanged(); // admin edits to the rules file apply live
			int version = PinStore.version();
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				AbstractContainerMenu menu = player.containerMenu;
				// A redstone-locked hopper holds all its items: the client draws its locked slots like frozen ones (visual only).
				// Slot 0 of a hopper menu is the hopper itself, so one cheap check per tick covers it.
				boolean hopperLocked = !menu.slots.isEmpty() && PinStore.hopperLocked(menu.slots.get(0).container);
				// Creative mode hides the locks on the player's own inventory (kept, shown again in survival): a game mode switch resyncs.
				boolean creative = player.isCreative();
				boolean keepRule = SlotRules.keepLastItem();
				boolean holdRule = SlotRules.holdAll();
				Seen seen = SEEN.get(player.getUUID());
				if (seen != null && seen.menu() == menu && seen.version() == version && seen.hopperLocked() == hopperLocked && seen.creative() == creative) continue;
				SEEN.put(player.getUUID(), new Seen(menu, version, hopperLocked, creative));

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
						&& supported.equals(prev.supported()) && hopperLocked == prev.hopperLocked() && keepRule == prev.keepLastItem() && holdRule == prev.holdAll() && (empty || prev.containerId() == menu.containerId)
					: empty;
				if (same) continue;
				LAST_SENT.put(player.getUUID(), new Sent(menu.containerId, pins, blocks, counts, supported, hopperLocked, keepRule, holdRule));
				ServerPlayNetworking.send(player, new PinSyncPayload(menu.containerId, pins, blocks, counts, supported, hopperLocked, keepRule, holdRule));
			}
		});
		// Respawn after death (keepInventory off): the locked items kept by DeathKeepMixin move to the new player, in the same slots.
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			if (alive || oldPlayer.isSpectator() || !SlotRules.deathKeepsLocked()
				|| newPlayer.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
			PinStore.carryLockedOver(oldPlayer.getInventory(), newPlayer.getInventory());
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> { LAST_SENT.remove(handler.getPlayer().getUUID()); SEEN.remove(handler.getPlayer().getUUID()); });
	}
}
