package dev.slotcontrol;

import net.minecraft.world.CompoundContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartHopper;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.DropperBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * The kinds of container the rules (SlotRules) are set for. Each kind has its own switches for locking, disabling and
 * freezing slots and for the comparator rule. Trapped chests and double chests count as CHEST, hopper minecarts as HOPPER.
 * The player inventory only knows locked slots. Crafters are not handled: they keep vanilla behaviour.
 */
public enum ContainerKind {
	CHEST("chest"), BARREL("barrel"), HOPPER("hopper"), DROPPER("dropper"), DISPENSER("dispenser"), SHULKER_BOX("shulker_box"), PLAYER("player"), SHELF("shelf"), CONTAINERS("containers");

	public final String id;

	ContainerKind(String id) {
		this.id = id;
	}

	/**
	 * SHELF and CONTAINERS are not containers with slot states but rule groups: SHELF holds the shelf swap switch and CONTAINERS the
	 * one switch that covers every container with slots. They are kept in this enum so the rules file, the commands and the settings
	 * screen treat all switches alike; every per-kind predicate below answers "no" for them through this one test.
	 */
	public boolean isGroup() {
		return this == SHELF || this == CONTAINERS;
	}

	/** Whether this kind has the given state (0 = locked, 1 = disabled, 2 = frozen); the player inventory only has locked, shelves none. */
	public boolean supportsState(int mode) {
		return !isGroup() && (mode == 0 || this != PLAYER);
	}

	/** Whether switch {@code index} (SlotRules: lock, disable, freeze, redstone, output, swap, stack, keep, death, hold) exists for this kind. */
	public boolean has(int index) {
		return switch (index) {
			case SlotRules.LOCK, SlotRules.DISABLE, SlotRules.FREEZE -> supportsState(index);
			case SlotRules.REDSTONE -> hasComparatorRule();
			case SlotRules.OUTPUT -> this == HOPPER; // locked slots output first
			case SlotRules.SWAP -> this == SHELF; // locks travel with powered shelf swaps
			case SlotRules.STACK -> this == CONTAINERS; // ONE switch for all containers with slots, so it sits on the entry that stands for them all
			default -> this == PLAYER; // keep, death and hold: your own inventory
		};
	}

	/** Whether items inserted into this kind of container are subject to "fill unfinished stacks first". */
	public boolean isStackFillTarget() {
		return this == CHEST || this == BARREL || this == HOPPER || this == DROPPER || this == DISPENSER || this == SHULKER_BOX;
	}

	/** Whether this kind has any of the three slot states (shelves have none: their marks only exist during swaps). */
	public boolean hasAnyState() {
		return supportsState(0) || supportsState(1) || supportsState(2);
	}

	/** Whether the comparator rule exists for this kind (not for the player inventory, shelves or the CONTAINERS entry). */
	public boolean hasComparatorRule() {
		return !isGroup() && this != PLAYER;
	}

	/** The kind of a container, a block entity / minecart that owns pins, or a player; null for anything else. */
	public static ContainerKind of(Object holder) {
		if (holder instanceof DropperBlockEntity) return DROPPER; // before DISPENSER: a dropper is a dispenser block entity
		if (holder instanceof DispenserBlockEntity) return DISPENSER;
		if (holder instanceof ChestBlockEntity || holder instanceof CompoundContainer) return CHEST;
		if (holder instanceof BarrelBlockEntity) return BARREL;
		if (holder instanceof HopperBlockEntity || holder instanceof MinecartHopper) return HOPPER;
		if (holder instanceof ShulkerBoxBlockEntity) return SHULKER_BOX;
		if (holder instanceof ShelfBlockEntity) return SHELF;
		if (holder instanceof Inventory || holder instanceof Player) return PLAYER;
		return null;
	}
}
