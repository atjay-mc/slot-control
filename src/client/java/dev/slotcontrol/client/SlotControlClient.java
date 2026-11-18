package dev.slotcontrol.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.slotcontrol.ClientPinState;
import dev.slotcontrol.SlotControl;
import dev.slotcontrol.net.PinSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class SlotControlClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY =
		KeyMapping.Category.register(Identifier.fromNamespaceAndPath(SlotControl.MOD_ID, "main"));

	private static final String[] NAMES = {"lock", "block", "freeze"};
	/** Per state (0 locked, 1 blocked, 2 frozen): HOLD is a key that must be held (default Left Alt / Option, may be unbound
	 *  to need no key), ACTION is what triggers it while hovering a slot: any key or mouse button (default left / right / middle click). */
	public static final KeyMapping[] HOLD = new KeyMapping[3];
	public static final KeyMapping[] ACTION = new KeyMapping[3];

	static {
		int[] defaults = {InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOUSE_BUTTON_RIGHT, InputConstants.MOUSE_BUTTON_MIDDLE};
		for (int i = 0; i < 3; i++) {
			HOLD[i] = new KeyMapping("key.slot_control." + NAMES[i], InputConstants.Type.KEYBOARD, InputConstants.KEY_LALT, CATEGORY);
			ACTION[i] = new KeyMapping("key.slot_control." + NAMES[i] + "_click", InputConstants.Type.MOUSE, defaults[i], CATEGORY);
		}
	}

	@Override
	public void onInitializeClient() {
		// Never carry marks from a previous world/server into a new connection.
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ClientPinState.clear());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientPinState.clear());
		for (int i = 0; i < 3; i++) {
			KeyMappingHelper.registerKeyMapping(HOLD[i]);
			KeyMappingHelper.registerKeyMapping(ACTION[i]);
		}
		ClientPlayNetworking.registerGlobalReceiver(PinSyncPayload.TYPE,
			(payload, context) -> ClientPinState.set(payload.containerId(), payload.pins(), payload.blocks(), payload.counts(), payload.supported(), payload.hopperLocked(), payload.keepLastItem(), payload.holdAll()));
	}

	/** Is the state's hold key down (or not needed because it is unbound)? Reads the key directly: KeyMapping.isDown() isn't updated while a screen is open. */
	public static boolean holdDown(int mode, boolean altModifierHeld) {
		KeyMapping mapping = HOLD[mode];
		if (mapping.isUnbound()) return true;
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(mapping);
		if (key.getType() != InputConstants.Type.KEYBOARD) return false; // the hold part is keyboard-only
		if (InputConstants.isKeyDown(key.getValue())) return true;
		// The event's Alt flag is the most reliable way to see Left Alt / Option on some systems, but it is set by
		// Right Alt too: accept it only for a Left Alt binding and only while Right Alt itself is not the one held.
		return altModifierHeld && key.getValue() == InputConstants.KEY_LALT && !InputConstants.isKeyDown(InputConstants.KEY_RALT);
	}

	/** Which state an input selects: its action matches and its hold key is down. States with a real hold key win over unbound ones. */
	public static int modeFor(java.util.function.Predicate<KeyMapping> actionMatches, boolean altModifierHeld) {
		for (int pass = 0; pass < 2; pass++) {
			for (int mode = 0; mode < 3; mode++) {
				if (pass == 0 && HOLD[mode].isUnbound()) continue;
				if (actionMatches.test(ACTION[mode]) && holdDown(mode, altModifierHeld)) return mode;
			}
		}
		return -1;
	}

	/** "Left Option + Right Mouse Button" style text for a state, or just the action when no hold key is set. */
	public static net.minecraft.network.chat.Component combo(int mode) {
		var action = ACTION[mode].isUnbound() ? net.minecraft.network.chat.Component.translatable("slot_control.config.unbound") : ACTION[mode].getTranslatedKeyMessage();
		if (HOLD[mode].isUnbound()) return action;
		return net.minecraft.network.chat.Component.translatable("slot_control.config.combo", HOLD[mode].getTranslatedKeyMessage(), action);
	}
}
