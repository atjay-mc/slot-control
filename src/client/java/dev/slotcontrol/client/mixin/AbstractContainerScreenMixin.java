package dev.slotcontrol.client.mixin;

import dev.slotcontrol.ClientPinState;
import dev.slotcontrol.client.SlotConfig;
import dev.slotcontrol.client.SlotControlClient;
import dev.slotcontrol.net.TogglePinPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CrafterSlot;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pin key + left-click locks a slot (colored background); pin key + right-click blocks it (crafter-style). */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin<T extends AbstractContainerMenu> {
	/** Crafter's "disabled slot" sprite, used for BLOCKED slots. */
	private static final Identifier DISABLED_SPRITE = Identifier.withDefaultNamespace("container/crafter/disabled_slot");

	@Shadow @Final protected T menu;
	@Shadow protected @Nullable Slot hoveredSlot;
	@Shadow private @Nullable Slot getHoveredSlot(double x, double y) { throw new AssertionError(); } // body replaced by Mixin

	// Drag-painting (like vanilla's drag-to-distribute): while the pin key + mouse button are held, every slot the
	// cursor passes over gets the same state as the first one. -1 = not painting.
	private int pinned$dragMode = -1;
	private int pinned$heldKey = -1;
	private int pinned$dragButton;
	private int pinned$dragValue;
	private final java.util.Set<Slot> pinned$dragVisited = new java.util.HashSet<>();

	@Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
	private void pinned$paintOnDrag(MouseButtonEvent event, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
		if (pinned$dragMode < 0) return;
		// A drag with a different button than the one that started the paint means the release was missed (alt-tab, released
		// outside the window): stop painting and let vanilla handle this drag. (Minecraft only sends drag events while a
		// button is held, so there is nothing else to check; MouseHandler.isLeftPressed() & co. are NOT updated while a
		// screen is open, so they can't be used here.)
		if (event.button() != pinned$dragButton) {
			pinned$stopPaint();
			return;
		}
		Slot slot = getHoveredSlot(event.x(), event.y());
		if (slot != null && pinned$dragVisited.add(slot)) {
			int index = pinned$serverIndex(slot);
			if (index >= 0) {
				ClientPlayNetworking.send(new TogglePinPayload(
					Minecraft.getInstance().player.containerMenu.containerId, index, pinned$dragMode, pinned$dragValue));
			}
		}
		cir.setReturnValue(true); // swallow: no vanilla drag-split while painting
	}

	@Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
	private void pinned$endPaint(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (pinned$dragMode < 0) return;
		pinned$stopPaint();
		cir.setReturnValue(true); // swallow: the release must not act as a normal click
	}

	/** Also stop when the screen closes mid-drag. */
	@Inject(method = "removed", at = @At("HEAD"))
	private void pinned$onRemoved(CallbackInfo ci) {
		pinned$stopPaint();
	}

	private void pinned$stopPaint() {
		pinned$dragMode = -1;
		pinned$dragVisited.clear();
	}

	/**
	 * The slot index in the SERVER's open menu for this on-screen slot, or -1 if pins don't apply to it.
	 * Normal screens: the screen's menu is the player's open menu, so the slot index is used as is.
	 * Creative screen: it replaces player.containerMenu with its own ItemPickerMenu (id 0), so its slot numbers mean
	 * nothing to the server. Only the player's real inventory slots map (to the server's inventory menu); the item
	 * grid never does.
	 */
	private int pinned$serverIndex(Slot slot) {
		Player player = Minecraft.getInstance().player;
		if (player == null) return -1;
		if (!(menu instanceof CreativeModeInventoryScreen.ItemPickerMenu)) {
			return player.containerMenu == menu ? slot.index : -1;
		}
		if (!(slot.container instanceof Inventory)) return -1; // the item grid and the destroy slot
		if (slot.getClass() == Slot.class) { // plain hotbar slot shown under the item tabs: inventory index 0-8
			int idx = slot.getContainerSlot();
			return idx < 9 ? 36 + idx : idx; // hotbar is slots 36-44 in the server's inventory menu
		}
		return slot.getContainerSlot(); // inventory-tab wrapper: this value is already the inventory menu index
	}

	/** "Locked" / "Blocked" / "Frozen" tooltip line for a pinned slot, or null. */
	private net.minecraft.network.chat.Component pinned$stateLine(Slot slot) {
		int index = pinned$serverIndex(slot);
		if (index < 0) return null;
		int id = Minecraft.getInstance().player.containerMenu.containerId;
		String key = ClientPinState.isBlocked(id, index) ? "blocked" : ClientPinState.isFrozen(id, index) ? "frozen"
			: ClientPinState.isPinned(id, index) ? "locked" : null;
		return key == null ? null : net.minecraft.network.chat.Component.translatable("slot_control.tooltip." + key);
	}

	/** Item tooltip: add the state line under the item's own lines. */
	@Inject(method = "getTooltipFromContainerItem", at = @At("RETURN"), cancellable = true)
	private void pinned$addTooltipLine(net.minecraft.world.item.ItemStack stack,
			CallbackInfoReturnable<java.util.List<net.minecraft.network.chat.Component>> cir) {
		if (hoveredSlot == null) return;
		net.minecraft.network.chat.Component line = pinned$stateLine(hoveredSlot);
		if (line == null) return;
		java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>(cir.getReturnValue());
		lines.add(line);
		cir.setReturnValue(lines);
	}

	/** Empty pinned slots have no item tooltip, so show the state line on its own. */
	@Inject(method = "extractTooltip", at = @At("HEAD"))
	private void pinned$emptySlotTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
		if (hoveredSlot == null || hoveredSlot.hasItem()) return;
		net.minecraft.network.chat.Component line = pinned$stateLine(hoveredSlot);
		if (line != null) graphics.setTooltipForNextFrame(line, mouseX, mouseY);
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void pinned$toggleOnClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		// Each state's click binding (any mouse button, set in Controls) picks the state while its hold key is down.
		pinned$stopPaint(); // any new click ends a paint whose release was missed
		int mode = SlotControlClient.modeFor(a -> a.matchesMouse(event), event.hasAltDown());
		if (mode >= 0 && pinned$apply(mode, true)) {
			pinned$dragButton = event.button();
			cir.setReturnValue(true);
		}
	}

	/** Keyboard keys can be the action too (no drag-painting for those). Held keys repeat; only the first press counts. */
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void pinned$toggleOnKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (pinned$heldKey >= 0 && !com.mojang.blaze3d.platform.InputConstants.isKeyDown(pinned$heldKey)) pinned$heldKey = -1;
		if (event.key() == pinned$heldKey) { // auto-repeat of a key we already used: swallow it
			cir.setReturnValue(true);
			return;
		}
		int mode = SlotControlClient.modeFor(a -> a.matches(event), event.hasAltDown());
		if (mode >= 0 && pinned$apply(mode, false)) {
			pinned$heldKey = event.key();
			cir.setReturnValue(true);
		}
	}

	/** Toggle the hovered slot to a state; true if it was handled (the input is then swallowed). */
	private boolean pinned$apply(int mode, boolean startDrag) {
		if (hoveredSlot == null) return false;
		int index = pinned$serverIndex(hoveredSlot);
		if (index < 0) return false;
		int id = Minecraft.getInstance().player.containerMenu.containerId;
		// Let the input through (vanilla / other mods) unless the server said this slot can hold this state.
		if (!ClientPinState.isSupported(id, index) || (mode != 0 && (hoveredSlot.container instanceof Inventory || hoveredSlot instanceof CrafterSlot))) return false; // those only have locked slots
		boolean wasOn = mode == 0 ? ClientPinState.isPinned(id, index)
			: mode == 1 ? ClientPinState.isBlocked(id, index) : ClientPinState.isFrozen(id, index);
		if (mode == 1 && !wasOn && hoveredSlot.hasItem()) return true; // a slot holding items can't be blocked: swallow the click, send nothing
		ClientPlayNetworking.send(new TogglePinPayload(id, index, mode, 0));
		if (startDrag) { // slots dragged over next get the state this click just produced
			pinned$dragMode = mode;
			pinned$dragValue = wasOn ? 2 : 1;
			pinned$dragVisited.clear();
			pinned$dragVisited.add(hoveredSlot);
		}
		return true;
	}

	@Inject(method = "extractSlot", at = @At("HEAD"))
	private void pinned$drawBackground(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		if (ClientPinState.none()) return; // nothing marked: skip the per-slot lookups every frame
		int index = pinned$serverIndex(slot);
		if (index < 0) return;
		int id = Minecraft.getInstance().player.containerMenu.containerId;
		if (ClientPinState.isBlocked(id, index)) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, DISABLED_SPRITE, slot.x - 1, slot.y - 1, 18, 18);
		} else if (ClientPinState.isFrozen(id, index)) {
			graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, SlotConfig.frozenColor());
		} else if (ClientPinState.isPinned(id, index)) {
			// A hopper locked by redstone holds every item like a frozen slot does: show its locked slots in the frozen colour (visual only).
			int color = ClientPinState.isHopperLocked(id) ? SlotConfig.frozenColor() : SlotConfig.color();
			graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, color);
		}
	}
}
