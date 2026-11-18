package dev.slotcontrol;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * /slotcontrol: the same switches as the Mod Menu screen, for servers (and anyone) without Mod Menu.
 * <pre>
 * /slotcontrol                                  show every switch
 * /slotcontrol &lt;lock|disable|freeze|redstone|output&gt; &lt;container|all&gt;          show one
 * /slotcontrol &lt;lock|disable|freeze|redstone|output&gt; &lt;container|all&gt; &lt;on|off&gt;   change it
 * /slotcontrol reset                            back to the defaults
 * </pre>
 * "hopper" covers hopper blocks and hopper minecarts. Showing is open to everyone, changing needs operator level (gamemaster), like most vanilla admin commands.
 */
public final class SlotCommands {
	private SlotCommands() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		// Typed explicitly: left to inference, the check's type parameter becomes PermissionSetSupplier, not CommandSourceStack.
		Predicate<CommandSourceStack> admin = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("slotcontrol").executes(SlotCommands::status);
		root.then(Commands.literal("status").executes(SlotCommands::status));
		root.then(Commands.literal("reset").requires(admin).executes(ctx -> {
			SlotRules.reset();
			ctx.getSource().sendSuccess(() -> Component.literal("Slot Control rules are back to the defaults."), true);
			return 1;
		}));

		for (int s = 0; s < SlotRules.NAMES.length; s++) {
			final int index = s;
			LiteralArgumentBuilder<CommandSourceStack> rule = Commands.literal(SlotRules.NAMES[s]).requires(admin);
			rule.then(target("all", index, null));
			for (ContainerKind k : ContainerKind.values()) {
				if (has(k, index)) rule.then(target(k.id, index, k));
			}
			root.then(rule);
		}
		dispatcher.register(root);
	}

	private static boolean has(ContainerKind k, int index) {
		return k.has(index);
	}

	/** "<name>" with no value shows the switch, with "on" or "off" sets it. A null kind means all kinds that have the switch. */
	private static LiteralArgumentBuilder<CommandSourceStack> target(String name, int index, ContainerKind kind) {
		return Commands.literal(name)
			.executes(ctx -> show(ctx, index, kind))
			.then(Commands.literal("on").executes(ctx -> change(ctx, index, kind, true)))
			.then(Commands.literal("off").executes(ctx -> change(ctx, index, kind, false)));
	}

	private static int show(CommandContext<CommandSourceStack> ctx, int index, ContainerKind kind) {
		StringBuilder sb = new StringBuilder();
		for (ContainerKind k : ContainerKind.values()) {
			if ((kind != null && k != kind) || !has(k, index)) continue;
			if (sb.length() > 0) sb.append(", ");
			sb.append(k.id).append(' ').append(SlotRules.get(k, index) ? "on" : "off");
		}
		String text = SlotRules.NAMES[index] + ": " + sb;
		ctx.getSource().sendSuccess(() -> Component.literal(text), false);
		return 1;
	}

	private static int change(CommandContext<CommandSourceStack> ctx, int index, ContainerKind kind, boolean value) {
		if (kind == null) SlotRules.setAll(index, value);
		else SlotRules.set(kind, index, value);
		String where = kind == null ? "all containers" : kind.id;
		String note = index == SlotRules.REDSTONE && value
			? " (disabled slots are left out of the signal, a locked slot counts one less, frozen slots are unavailable there)"
			: index == SlotRules.KEEP && SlotRules.holdAll() ? " (no effect while hold is on)" : "";
		ctx.getSource().sendSuccess(() -> Component.literal("Slot Control: " + SlotRules.NAMES[index] + " is now " + (value ? "on" : "off") + " for " + where + "." + note), true);
		return 1;
	}

	/** The overview: one line per container, each switch a coloured chip that flips it when clicked (operators only). */
	private static int status(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		source.sendSuccess(() -> Component.literal("Slot Control").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
			.append(Component.literal("  click a value to flip it (operators)").withStyle(ChatFormatting.GRAY)), false);
		for (ContainerKind k : ContainerKind.values()) {
			MutableComponent line = Component.literal(label(k) + " ").withStyle(ChatFormatting.WHITE);
			for (int s = 0; s < SlotRules.NAMES.length; s++) {
				if (!has(k, s)) continue;
				line.append(chip(k, s)).append(" ");
			}
			source.sendSuccess(() -> line, false);
		}
		return 1;
	}

	private static String label(ContainerKind k) {
		String id = k.id.replace('_', ' ');
		return Character.toUpperCase(id.charAt(0)) + id.substring(1);
	}

	private static MutableComponent chip(ContainerKind k, int s) {
		boolean on = SlotRules.get(k, s);
		String name = SlotRules.NAMES[s];
		String command = "/slotcontrol " + name + " " + k.id + (on ? " off" : " on");
		return Component.literal("[" + Character.toUpperCase(name.charAt(0)) + name.substring(1) + (on ? " on]" : " off]"))
			.withStyle(Style.EMPTY.withColor(on ? ChatFormatting.GREEN : ChatFormatting.RED)
				.withClickEvent(new ClickEvent.RunCommand(command))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(command))));
	}
}
