package dev.slotcontrol.client;

import dev.slotcontrol.ContainerKind;
import dev.slotcontrol.SlotRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Settings screen (opened from Mod Menu), one page with seven sections: Slots (the three slot states with a sample, and a
 * table of ON/OFF switches per container kind), Appearance (slot colours), Redstone (the comparator rule per container kind), Hopper (locked slots output first), Filling (unfinished stacks first), Inventory (locked slots keep their last item, survive death, keep all items) and Shelf (locks travel with powered shelf swaps).
 * Text is word-wrapped and rows grow with their text. The middle of the page scrolls with the mouse wheel when it does
 * not fit (small windows, large GUI scales), between a header and a Done footer like the vanilla Controls screen.
 */
public class SlotConfigScreen extends Screen {
	private static final Identifier DISABLED_SPRITE = Identifier.withDefaultNamespace("container/crafter/disabled_slot");
	private static final Identifier LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
	private static final Identifier INWORLD_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
	private static final int LABEL = 0xFFFFFFFF, DETAIL = 0xFFB0B0B0, GOOD = 0xFF55FF55, BAD = 0xFFFF5555, SECTION = 0xFFFFD060;
	private static final int LINE = 10, HEADER = 32, FOOTER = 36, BUTTON_H = 20, SWITCH_W = 52, ROW_GAP = 6, SECTION_H = 18, SCROLL_STEP = 14;
	private static final String[] STATES = {"lock", "block", "freeze"}; // the three slot states
	private static final ContainerKind[] KINDS = ContainerKind.values();

	private final Screen parent;
	private Button done, reset;
	private EditBox lockedBox, frozenBox;
	private String lockedValue = SlotConfig.hex(), frozenValue = SlotConfig.frozenHex(); // typed colours, kept across resizes
	/** The switches, [container kind][locked, disabled, frozen, comparator rule]. Saved on close. */
	private final boolean[][] on = SlotRules.snapshot();
	/** In a world on someone else's server the rule switches belong to that server: shown read-only. */
	private boolean remote;
	private int x, w;                          // content column
	private final int[] rowY = new int[3];     // top of each state row, in content coordinates (scroll 0)
	private Button keepButton;
	private int keepHeadY, holdRowY, keepRowY, deathRowY, fillHeadY, fillRowY, shelfHeadY, shelfRowY, hopperHeadY, hopperRowY, hintY, slotsHeadY, notesTop, slotsTableY, redstoneHeadY, redstoneRowY, redstoneInfoY, redstoneTableY, appearanceHeadY;

	// Scrolling: widgets in the middle are not rendered by Screen but by us, clipped to the band between header and footer.
	private final List<AbstractWidget> scrolled = new ArrayList<>();
	private final List<Integer> baseY = new ArrayList<>();
	private double scroll;
	private int maxScroll;

	public SlotConfigScreen(Screen parent) {
		super(Component.translatable("slot_control.config.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		remote = minecraft.level != null && !minecraft.hasSingleplayerServer();
		w = Math.min(width - 32, 440);
		x = (width - w) / 2;

		// init() runs again on a window resize: keep what was typed in the colour boxes.
		if (lockedBox != null) { lockedValue = lockedBox.getValue(); frozenValue = frozenBox.getValue(); }
		scrolled.clear();
		baseY.clear();

		// Vertical layout, top to bottom, in content coordinates. Each block's height comes from its wrapped text.
		int y = HEADER + 10;

		// --- Slots
		slotsHeadY = y;
		y += SECTION_H;
		int textW = textWidth(); // text column: right of the sample slot
		for (int i = 0; i < 3; i++) {
			rowY[i] = y;
			int descLines = font.split(Component.translatable("slot_control.config." + STATES[i] + ".desc"), textW).size();
			y += Math.max(18, 12 + descLines * LINE) + ROW_GAP + 4;
		}
		notesTop = y;
		y += font.split(Component.translatable("slot_control.config.clear"), w).size() * LINE + 8;
		slotsTableY = y; // column captions, then one row per container kind with a switch for each slot state
		y += 14;
		for (int k = 0; k < KINDS.length; k++) {
			if (!KINDS[k].hasAnyState()) continue; // shelves have their own section below
			for (int sw = 0; sw < 3; sw++) {
				if (KINDS[k].supportsState(sw)) toggle(k, sw, sw, 3, y);
			}
			y += BUTTON_H + 4;
		}
		y += 10;

		// --- Appearance
		appearanceHeadY = y;
		y += SECTION_H;
		lockedBox = colorBox(y, lockedValue, "slot_control.config.color.lock");
		frozenBox = colorBox(y + BUTTON_H + ROW_GAP, frozenValue, "slot_control.config.color.freeze");
		hintY = y + 2 * BUTTON_H + ROW_GAP + 4; // under the second colour box
		y = hintY + font.split(Component.translatable("slot_control.config.hint"), w).size() * LINE + 14;

		// --- Redstone
		redstoneHeadY = y;
		y += SECTION_H;
		redstoneRowY = y;
		y += 12 + font.split(Component.translatable("slot_control.config.comparator.desc"), w).size() * LINE + 6;
		redstoneInfoY = y;
		y += (font.split(Component.translatable("slot_control.config.redstone.on"), w).size()
			+ font.split(Component.translatable("slot_control.config.redstone.off"), w).size()) * LINE + 6 + 8;
		redstoneTableY = y;
		for (int k = 0; k < KINDS.length; k++) {
			if (!KINDS[k].hasComparatorRule()) continue;
			toggle(k, SlotRules.REDSTONE, 0, 1, y);
			y += BUTTON_H + 4;
		}
		y += 10;

		// --- Hopper (the "locked slots output first" switch)
		hopperHeadY = y;
		y += SECTION_H;
		hopperRowY = y;
		toggle(ContainerKind.HOPPER.ordinal(), SlotRules.OUTPUT, 0, 1, y);
		y += Math.max(BUTTON_H, 12 + font.split(Component.translatable("slot_control.config.output.desc"), w - SWITCH_W - 8).size() * LINE) + 10;

		// --- Filling (the "fill unfinished stacks first" switch, one per kind of container)
		fillHeadY = y;
		y += SECTION_H;
		fillRowY = y;
		toggle(ContainerKind.CONTAINERS.ordinal(), SlotRules.STACK, 0, 1, y);
		y += Math.max(BUTTON_H, 12 + font.split(Component.translatable("slot_control.config.fill.desc"), w - SWITCH_W - 8).size() * LINE) + 10;

		// --- Inventory (the "locked slots keep their last item" switch)
		keepHeadY = y;
		y += SECTION_H;
		holdRowY = y;
		keepButton = null; // the hold switch's callback refreshes the keep switch once it exists
		toggle(ContainerKind.PLAYER.ordinal(), SlotRules.HOLD, 0, 1, y);
		y += Math.max(BUTTON_H, 12 + font.split(Component.translatable("slot_control.config.hold.desc"), w - SWITCH_W - 8).size() * LINE) + 10;
		keepRowY = y;
		keepButton = toggle(ContainerKind.PLAYER.ordinal(), SlotRules.KEEP, 0, 1, y);
		keepButton.active = !remote && !on[ContainerKind.PLAYER.ordinal()][SlotRules.HOLD];
		y += Math.max(BUTTON_H, 12 + font.split(Component.translatable("slot_control.config.keep.desc"), w - SWITCH_W - 8).size() * LINE) + 10;
		deathRowY = y;
		toggle(ContainerKind.PLAYER.ordinal(), SlotRules.DEATH, 0, 1, y);
		y += Math.max(BUTTON_H, 12 + font.split(Component.translatable("slot_control.config.death.desc"), w - SWITCH_W - 8).size() * LINE) + 10;

		// --- Shelf (the "locks travel with powered shelf swaps" switch)
		shelfHeadY = y;
		y += SECTION_H;
		shelfRowY = y;
		toggle(ContainerKind.SHELF.ordinal(), SlotRules.SWAP, 0, 1, y);
		y += Math.max(BUTTON_H, 12 + font.split(Component.translatable("slot_control.config.swap.desc"), w - SWITCH_W - 8).size() * LINE) + 10;

		maxScroll = Math.max(0, y - (height - FOOTER));
		scroll = Math.min(scroll, maxScroll);
		applyScroll();

		// Footer: Reset all (the colours and, unless the rules belong to a remote server, every switch) next to Done.
		int footerY = height - FOOTER + (FOOTER - BUTTON_H) / 2;
		reset = addRenderableWidget(Button.builder(Component.translatable("slot_control.config.reset"), b -> {
			lockedBox.setValue(SlotConfig.DEFAULT);
			frozenBox.setValue(SlotConfig.DEFAULT_FROZEN);
			if (!remote) {
				boolean[][] defaults = SlotRules.defaultValues();
				for (int k = 0; k < on.length; k++) System.arraycopy(defaults[k], 0, on[k], 0, on[k].length);
			}
			rebuildWidgets(); // redraw the switches; the colour boxes keep the values set above
		}).bounds(width / 2 - 102, footerY, 100, BUTTON_H).build());
		done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
			.bounds(width / 2 + 2, footerY, 100, BUTTON_H).build());
	}

	/** Register a widget of the scrolling middle: it gets input from Screen but is rendered by us (clipped). */
	private <T extends AbstractWidget> T addScrolled(T widget) {
		addWidget(widget);
		scrolled.add(widget);
		baseY.add(widget.getY());
		return widget;
	}

	/** An ON/OFF switch for one container kind, in column col of cols (right-aligned); read-only on a remote server. */
	private Button toggle(int kind, int sw, int col, int cols, int contentY) {
		Button button = addScrolled(Button.builder(stateLabel(kind, sw), b -> {
			on[kind][sw] = !on[kind][sw];
			b.setMessage(stateLabel(kind, sw));
			if (keepButton != null) keepButton.active = !remote && !on[ContainerKind.PLAYER.ordinal()][SlotRules.HOLD]; // hold supersedes keep
		}).bounds(columnX(col, cols), contentY, SWITCH_W, BUTTON_H).build());
		button.active = !remote;
		return button;
	}

	private int columnX(int col, int cols) {
		return x + w - (cols - col) * (SWITCH_W + 4) + 4;
	}

	private EditBox colorBox(int contentY, String value, String labelKey) {
		EditBox box = new EditBox(font, x + 130, contentY, 100, BUTTON_H, Component.translatable(labelKey));
		box.setMaxLength(9);
		box.setValue(value);
		return addScrolled(box);
	}

	private void applyScroll() {
		for (int i = 0; i < scrolled.size(); i++) scrolled.get(i).setY(baseY.get(i) - (int) scroll);
	}

	private int sy(int contentY) {
		return contentY - (int) scroll;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (maxScroll <= 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
		scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * SCROLL_STEP));
		applyScroll();
		return true;
	}

	/** Clicks over the header and the footer must not reach widgets scrolled underneath them. */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.y() < HEADER || event.y() > height - FOOTER) return done.mouseClicked(event, doubleClick) || reset.mouseClicked(event, doubleClick);
		return super.mouseClicked(event, doubleClick);
	}

	/** Text column width of a state row: right of the sample slot. */
	private int textWidth() {
		return w - 26;
	}

	private Component stateLabel(int kind, int sw) {
		return Component.translatable(on[kind][sw] ? "slot_control.config.on" : "slot_control.config.off");
	}

	private Component kindName(ContainerKind kind) {
		return Component.translatable("slot_control.config.container." + kind.id);
	}

	/** Draws word-wrapped text inside the column; returns the y below it. */
	private int wrapped(GuiGraphicsExtractor g, Component text, int tx, int ty, int maxWidth, int color) {
		List<FormattedCharSequence> lines = font.split(text, maxWidth);
		for (FormattedCharSequence line : lines) {
			g.text(font, line, tx, ty, color);
			ty += LINE;
		}
		return ty;
	}

	/** Section title with a thin rule under it. */
	private void section(GuiGraphicsExtractor g, String key, int contentY) {
		int y = sy(contentY);
		g.text(font, Component.translatable("slot_control.config.section." + key), x, y, SECTION);
		g.fill(x, y + 11, x + w, y + 12, 0x60FFFFFF);
	}

	/** One guide row: a sample slot on the left, the name and a wrapped description beside it. */
	private void row(GuiGraphicsExtractor g, int contentY, int state) {
		int y = sy(contentY);
		g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B); // slot background
		g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF373737);
		if (state == 0) g.fill(x + 1, y + 1, x + 17, y + 17, SlotConfig.color());
		if (state == 1) g.blitSprite(RenderPipelines.GUI_TEXTURED, DISABLED_SPRITE, x, y, 18, 18);
		if (state == 2) g.fill(x + 1, y + 1, x + 17, y + 17, SlotConfig.frozenColor());
		g.text(font, Component.translatable("slot_control.config." + STATES[state] + ".name"), x + 26, y + 1, LABEL);
		wrapped(g, Component.translatable("slot_control.config." + STATES[state] + ".desc"), x + 26, y + 12, textWidth(), DETAIL);
	}

	/** One color row: caption on the left, live preview swatch and validity after the box. */
	private void colorField(GuiGraphicsExtractor g, EditBox box, String labelKey) {
		int y = box.getY();
		g.text(font, Component.translatable(labelKey), x, y + 6, LABEL);
		Integer typed = SlotConfig.tryParse(box.getValue());
		int sx = box.getX() + box.getWidth() + 4;
		g.fill(sx, y, sx + BUTTON_H, y + BUTTON_H, 0xFF000000);
		g.fill(sx + 1, y + 1, sx + BUTTON_H - 1, y + BUTTON_H - 1, typed != null ? typed : 0xFF000000);
		g.text(font, Component.translatable(typed != null ? "slot_control.config.valid" : "slot_control.config.invalid"),
			sx + BUTTON_H + 8, y + 6, typed != null ? GOOD : BAD);
	}

	/** Same look as the Controls screen: the normal menu background in the header/footer, the darker tiled list texture between them, and the vanilla separators. */
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		boolean menu = minecraft.level == null;
		Identifier list = menu ? LIST_BACKGROUND : INWORLD_LIST_BACKGROUND;
		Identifier head = menu ? HEADER_SEPARATOR : INWORLD_HEADER_SEPARATOR;
		Identifier foot = menu ? FOOTER_SEPARATOR : INWORLD_FOOTER_SEPARATOR;
		int top = HEADER, bottom = height - FOOTER;
		g.blit(RenderPipelines.GUI_TEXTURED, list, 0, top, 0.0F, 0.0F, width, bottom - top, 32, 32);
		g.blit(RenderPipelines.GUI_TEXTURED, head, 0, top - 2, 0.0F, 0.0F, width, 2, 32, 2);
		g.blit(RenderPipelines.GUI_TEXTURED, foot, 0, bottom, 0.0F, 0.0F, width, 2, 32, 2);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractRenderState(g, mouseX, mouseY, a); // background, the Done button

		// The scrolling middle, clipped to the band between the header and the footer.
		g.enableScissor(0, HEADER, width, height - FOOTER);
		section(g, "slots", slotsHeadY);
		for (int i = 0; i < 3; i++) row(g, rowY[i], i);
		wrapped(g, Component.translatable("slot_control.config.clear"), x, sy(notesTop), w, DETAIL);
		for (int sw = 0; sw < 3; sw++) { // column captions of the table
			Component caption = Component.translatable("slot_control.config." + STATES[sw] + ".name");
			g.text(font, caption, columnX(sw, 3) + (SWITCH_W - font.width(caption)) / 2, sy(slotsTableY), LABEL);
		}
		int tableRow = slotsTableY + 14;
		for (ContainerKind kind : KINDS) {
			if (!kind.hasAnyState()) continue;
			g.text(font, kindName(kind), x, sy(tableRow) + 6, LABEL);
			for (int sw = 1; sw < 3; sw++) { // the player inventory only has locked slots
				if (!kind.supportsState(sw)) g.text(font, "-", columnX(sw, 3) + SWITCH_W / 2 - 2, sy(tableRow) + 6, DETAIL);
			}
			tableRow += BUTTON_H + 4;
		}

		section(g, "redstone", redstoneHeadY);
		g.text(font, Component.translatable("slot_control.config.comparator.name"), x, sy(redstoneRowY) + 1, LABEL);
		wrapped(g, Component.translatable("slot_control.config.comparator.desc"), x, sy(redstoneRowY) + 12, w, DETAIL);
		int infoY = wrapped(g, Component.translatable("slot_control.config.redstone.on"), x, sy(redstoneInfoY), w, GOOD);
		wrapped(g, Component.translatable("slot_control.config.redstone.off"), x, infoY + 6, w, DETAIL);
		int redstoneRow = redstoneTableY;
		for (ContainerKind kind : KINDS) {
			if (!kind.hasComparatorRule()) continue;
			g.text(font, kindName(kind), x, sy(redstoneRow) + 6, LABEL);
			redstoneRow += BUTTON_H + 4;
		}

		section(g, "hopper", hopperHeadY);
		g.text(font, Component.translatable("slot_control.config.output.name"), x, sy(hopperRowY) + 1, LABEL);
		wrapped(g, Component.translatable("slot_control.config.output.desc"), x, sy(hopperRowY) + 12, w - SWITCH_W - 8, DETAIL);

		section(g, "fill", fillHeadY);
		g.text(font, Component.translatable("slot_control.config.fill.name"), x, sy(fillRowY) + 1, LABEL);
		wrapped(g, Component.translatable("slot_control.config.fill.desc"), x, sy(fillRowY) + 12, w - SWITCH_W - 8, DETAIL);

		section(g, "inventory", keepHeadY);
		g.text(font, Component.translatable("slot_control.config.hold.name"), x, sy(holdRowY) + 1, LABEL);
		wrapped(g, Component.translatable("slot_control.config.hold.desc"), x, sy(holdRowY) + 12, w - SWITCH_W - 8, DETAIL);
		g.text(font, Component.translatable("slot_control.config.keep.name"), x, sy(keepRowY) + 1, on[ContainerKind.PLAYER.ordinal()][SlotRules.HOLD] ? DETAIL : LABEL);
		wrapped(g, Component.translatable("slot_control.config.keep.desc"), x, sy(keepRowY) + 12, w - SWITCH_W - 8, DETAIL);
		g.text(font, Component.translatable("slot_control.config.death.name"), x, sy(deathRowY) + 1, LABEL);
		wrapped(g, Component.translatable("slot_control.config.death.desc"), x, sy(deathRowY) + 12, w - SWITCH_W - 8, DETAIL);

		section(g, "shelf", shelfHeadY);
		g.text(font, Component.translatable("slot_control.config.swap.name"), x, sy(shelfRowY) + 1, LABEL);
		wrapped(g, Component.translatable("slot_control.config.swap.desc"), x, sy(shelfRowY) + 12, w - SWITCH_W - 8, DETAIL);

		section(g, "appearance", appearanceHeadY);
		colorField(g, lockedBox, "slot_control.config.color.lock");
		colorField(g, frozenBox, "slot_control.config.color.freeze");
		wrapped(g, Component.translatable("slot_control.config.hint"), x, sy(hintY), w, DETAIL);

		for (AbstractWidget widget : scrolled) widget.extractRenderState(g, mouseX, mouseY, a);

		if (maxScroll > 0) { // scrollbar
			int track = height - FOOTER - HEADER;
			int bar = Math.max(16, track * track / (track + maxScroll));
			int barY = HEADER + (int) ((track - bar) * (scroll / maxScroll));
			g.fill(width - 6, HEADER, width - 3, height - FOOTER, 0x40000000);
			g.fill(width - 6, barY, width - 3, barY + bar, 0xFF909090);
		}
		g.disableScissor();

		g.centeredText(font, title, width / 2, (HEADER - 8) / 2, LABEL);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		if (!remote) SlotRules.apply(on); // on a remote server these are the server's to set
		SlotConfig.set(lockedBox.getValue(), frozenBox.getValue()); // saved on Done or Esc; invalid text is ignored
	}
}
