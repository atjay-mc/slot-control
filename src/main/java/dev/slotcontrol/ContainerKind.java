package dev.slotcontrol;

import net.minecraft.world.CompoundContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * The kinds of container the rules (SlotRules) are set for. Each kind has its own switches for locking, disabling and
 * freezing slots and for the comparator rule. Trapped chests and double chests count as CHEST, hopper minecarts as HOPPER.
 * The crafter and the player inventory only know locked slots (the crafter keeps its own vanilla disabled slots; a locked crafter slot is a recipe placeholder, see CrafterReferenceMixin).
 */
public enum ContainerKind {
	CHEST("chest"), BARREL("barrel"), HOPPER("hopper"), DROPPER("dropper"), DISPENSER("dispenser"), SHULKER_BOX("shulker_box"), CRAFTER("crafter"), PLAYER("player");

	public final String id;

	ContainerKind(String id) {
		this.id = id;
	}

	/** Whether this kind has the given state (0 = locked, 1 = disabled, 2 = frozen); the crafter and the player inventory only have locked. */
	public boolean supportsState(int mode) {
		return mode == 0 || (this != PLAYER && this != CRAFTER);
	}

	/** Whether switch {@code index} (SlotRules: lock, disable, freeze, redstone, output) exists for this kind. */
	public boolean has(int index) {
		return index <= 2 ? supportsState(index) : index == 3 ? hasComparatorRule() : hasOutputRule();
	}

	/** Whether the "locked slots output first" rule exists for this kind (hoppers only). */
	public boolean hasOutputRule() {
		return this == HOPPER;
	}

	/** Whether the comparator rule exists for this kind (not for the player inventory). */
	public boolean hasComparatorRule() {
		return this != PLAYER;
	}

	public static ContainerKind byId(String id) {
		for (ContainerKind k : values()) if (k.id.equals(id)) return k;
		return null;
	}

	/** The kind of a container, a block entity / minecart that owns pins, or a player; null for anything else. */
	public static ContainerKind of(Object holder) {
		if (holder instanceof DropperBlockEntity) return DROPPER; // before DISPENSER: a dropper is a dispenser block entity
		if (holder instanceof DispenserBlockEntity) return DISPENSER;
		if (holder instanceof ChestBlockEntity || holder instanceof CompoundContainer) return CHEST;
		if (holder instanceof BarrelBlockEntity) return BARREL;
		if (holder instanceof HopperBlockEntity || holder instanceof MinecartHopper) return HOPPER;
		if (holder instanceof ShulkerBoxBlockEntity) return SHULKER_BOX;
		if (holder instanceof CrafterBlockEntity) return CRAFTER;
		if (holder instanceof Inventory || holder instanceof Player) return PLAYER;
		return null;
	}
}
