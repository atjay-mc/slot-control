package dev.pinnedslots.client;

import dev.pinnedslots.PinnedRules;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Settings screen (opened from Mod Menu): a short guide to the slot states with a sample of each, per-state ON/OFF
 * switches and the two slot colors. Text is word-wrapped, rows grow with their text, and the page uses the dark
 * menu background with a header and footer band like Mod Menu's own screens.
 */
public class PinnedConfigScreen extends Screen {
	private static final Identifier DISABLED_SPRITE = Identifier.withDefaultNamespace("container/crafter/disabled_slot");
	private static final Identifier LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
	private static final Identifier INWORLD_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
	private static final int LABEL = 0xFFFFFFFF, DETAIL = 0xFFB0B0B0, GOOD = 0xFF55FF55, BAD = 0xFFFF5555;
	private static final int LINE = 10, HEADER = 32, FOOTER = 36, BUTTON_H = 20, SWITCH_W = 44, ROW_GAP = 6;
	private static final String[] STATES = {"lock", "block", "freeze"};

	private final Screen parent;
	private EditBox lockedBox, frozenBox;
	/** Which states are enabled: locked, blocked, frozen. Saved on close. */
	private final boolean[] on = {PinnedRules.lock(), PinnedRules.block(), PinnedRules.freeze()};
	/** In a world on someone else's server the rule switches belong to that server: shown read-only. */
	private boolean remote;
	private int x, w;                          // content column
	private final int[] rowY = new int[3];     // top of each state row
	private int notesTop, colorsTop;

	public PinnedConfigScreen(Screen parent) {
		super(Component.translatable("pinned_slots.config.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		remote = minecraft.level != null && !minecraft.hasSingleplayerServer();
		w = Math.min(width - 32, 440);
		x = (width - w) / 2;

		// Vertical layout, top to bottom. Each block's height comes from its wrapped text, so nothing can overlap.
		int y = HEADER + 12;
		int textW = textWidth(); // text column: right of the sample slot, left of the ON/OFF switch
		for (int i = 0; i < 3; i++) {
			rowY[i] = y;
			int descLines = font.split(Component.translatable("pinned_slots.config." + STATES[i] + ".desc"), textW).size();
			int rowH = Math.max(BUTTON_H, 12 + descLines * LINE); // name line + wrapped description
			y += rowH + ROW_GAP + 4;
		}
		notesTop = y;
		y += font.split(Component.translatable("pinned_slots.config.clear"), w).size() * LINE + 14;
		colorsTop = y;

		for (int i = 0; i < 3; i++) {
			final int mode = i;
			Button toggle = addRenderableWidget(Button.builder(stateLabel(mode), b -> {
				on[mode] = !on[mode];
				b.setMessage(stateLabel(mode));
			}).bounds(x + w - SWITCH_W, rowY[i], SWITCH_W, BUTTON_H).build());
			toggle.active = !remote; // read-only on a remote server
		}

		// Each color is one row: label | hex box | swatch | validity.
		// init() runs again on window resize: keep what was typed (the boxes from the previous run still hold it).
		String lockedText = lockedBox != null ? lockedBox.getValue() : PinnedConfig.hex();
		String frozenText = frozenBox != null ? frozenBox.getValue() : PinnedConfig.frozenHex();
		lockedBox = colorBox(colorsTop, lockedText, "pinned_slots.config.color.lock");
		frozenBox = colorBox(colorsTop + BUTTON_H + ROW_GAP, frozenText, "pinned_slots.config.color.freeze");
		int resetY = colorsTop + 2 * (BUTTON_H + ROW_GAP) + 4;
		addRenderableWidget(Button.builder(Component.translatable("pinned_slots.config.reset"), b -> {
			lockedBox.setValue(PinnedConfig.DEFAULT);
			frozenBox.setValue(PinnedConfig.DEFAULT_FROZEN);
		}).bounds(x, resetY, 80, BUTTON_H).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
			.bounds(width / 2 - 100, height - FOOTER + (FOOTER - BUTTON_H) / 2, 200, BUTTON_H).build());
	}

	private EditBox colorBox(int by, String value, String labelKey) {
		EditBox box = new EditBox(font, x + 130, by, 100, BUTTON_H, Component.translatable(labelKey));
		box.setMaxLength(9);
		box.setValue(value);
		addRenderableWidget(box);
		return box;
	}

	/** Text column width: right of the sample slot, left of the ON/OFF switch. */
	private int textWidth() {
		return w - 26 - SWITCH_W - 8;
	}

	private Component stateLabel(int mode) {
		return Component.translatable(on[mode] ? "pinned_slots.config.on" : "pinned_slots.config.off");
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

	/** One guide row: a sample slot on the left, the name and a wrapped description beside it. */
	private void row(GuiGraphicsExtractor g, int y, int state) {
		g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B); // slot background
		g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF373737);
		if (state == 0) g.fill(x + 1, y + 1, x + 17, y + 17, PinnedConfig.color());
		if (state == 1) g.blitSprite(RenderPipelines.GUI_TEXTURED, DISABLED_SPRITE, x, y, 18, 18);
		if (state == 2) g.fill(x + 1, y + 1, x + 17, y + 17, PinnedConfig.frozenColor());
		g.text(font, Component.translatable("pinned_slots.config." + STATES[state] + ".name"), x + 26, y + 1, LABEL);
		wrapped(g, Component.translatable("pinned_slots.config." + STATES[state] + ".desc"), x + 26, y + 12, textWidth(), DETAIL);
	}

	/** One color row: caption on the left, live preview swatch and validity after the box. */
	private void colorField(GuiGraphicsExtractor g, EditBox box, String labelKey) {
		int y = box.getY();
		g.text(font, Component.translatable(labelKey), x, y + 6, LABEL);
		Integer typed = PinnedConfig.tryParse(box.getValue());
		int sx = box.getX() + box.getWidth() + 4;
		g.fill(sx, y, sx + BUTTON_H, y + BUTTON_H, 0xFF000000);
		g.fill(sx + 1, y + 1, sx + BUTTON_H - 1, y + BUTTON_H - 1, typed != null ? typed : 0xFF000000);
		g.text(font, Component.translatable(typed != null ? "pinned_slots.config.valid" : "pinned_slots.config.invalid"),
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
		super.extractRenderState(g, mouseX, mouseY, a);

		g.centeredText(font, title, width / 2, (HEADER - 8) / 2, LABEL);
		for (int i = 0; i < 3; i++) row(g, rowY[i], i);
		wrapped(g, Component.translatable("pinned_slots.config.clear"), x, notesTop, w, DETAIL);
		colorField(g, lockedBox, "pinned_slots.config.color.lock");
		colorField(g, frozenBox, "pinned_slots.config.color.freeze");
		wrapped(g, Component.translatable("pinned_slots.config.hint"), x + 90, frozenBox.getY() + BUTTON_H + ROW_GAP + 10, w - 90, DETAIL);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		if (!remote) PinnedRules.set(on[0], on[1], on[2]); // on a remote server these are the server's to set
		PinnedConfig.set(lockedBox.getValue(), frozenBox.getValue()); // saved on Done or Esc; invalid text is ignored
	}
}
