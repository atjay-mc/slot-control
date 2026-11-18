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
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

/**
 * The kinds of container the rules (SlotRules) are set for. Each kind has its own switches for locking, disabling and
 * freezing slots and for the comparator rule. Trapped chests and double chests count as CHEST, hopper minecarts as HOPPER.
 * The crafter and the player inventory only know locked slots (the crafter keeps its own vanilla disabled slots; a locked crafter slot is a recipe placeholder, see CrafterReferenceMixin).
 */
public enum ContainerKind {
	CHEST("chest"), BARREL("barrel"), HOPPER("hopper"), DROPPER("dropper"), DISPENSER("dispenser"), SHULKER_BOX("shulker_box"), CRAFTER("crafter"), PLAYER("player"), SHELF("shelf"), CONTAINERS("containers");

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

	/** Whether this kind has the given state (0 = locked, 1 = disabled, 2 = frozen); the crafter and the player inventory only have locked, shelves none. */
	public boolean supportsState(int mode) {
		return !isGroup() && (mode == 0 || (this != PLAYER && this != CRAFTER));
	}

	/** Whether switch {@code index} (SlotRules: lock, disable, freeze, redstone, output, swap, stack, keep, death, hold) exists for this kind. */
	public boolean has(int index) {
		return switch (index) {
			case 0, 1, 2 -> supportsState(index);
			case 3 -> hasComparatorRule();
			case 4 -> hasOutputRule();
			case 5 -> hasSwapRule();
			case 6 -> hasStackRule();
			case 7 -> hasKeepRule();
			case 8 -> hasDeathRule();
			default -> hasHoldRule();
		};
	}

	/** Whether the "locked slots keep their last item" switch exists for this kind (your own inventory). */
	public boolean hasKeepRule() {
		return this == PLAYER;
	}

	/** Whether the "locked slots keep all their items" switch exists for this kind (your own inventory). */
	public boolean hasHoldRule() {
		return this == PLAYER;
	}

	/** Whether the "locked items survive death" switch exists for this kind (your own inventory). */
	public boolean hasDeathRule() {
		return this == PLAYER;
	}

	/**
	 * Whether the "fill unfinished stacks first" switch lives on this kind. It is ONE switch for all containers with slots, so it
	 * sits on the CONTAINERS entry, which stands for them all (it is not a real container).
	 */
	public boolean hasStackRule() {
		return this == CONTAINERS;
	}

	/** Whether items inserted into this kind of container are subject to "fill unfinished stacks first" (not the crafter: it has its own rules). */
	public boolean isStackFillTarget() {
		return this == CHEST || this == BARREL || this == HOPPER || this == DROPPER || this == DISPENSER || this == SHULKER_BOX;
	}

	/** Whether the "locks travel with powered shelf swaps" rule exists for this kind (shelves only). */
	public boolean hasSwapRule() {
		return this == SHELF;
	}

	/** Whether this kind has any of the three slot states (shelves have none: their marks only exist during swaps). */
	public boolean hasAnyState() {
		return supportsState(0) || supportsState(1) || supportsState(2);
	}

	/** Whether the "locked slots output first" rule exists for this kind (hoppers only). */
	public boolean hasOutputRule() {
		return this == HOPPER;
	}

	/** Whether the comparator rule exists for this kind (not for the player inventory, shelves or the CONTAINERS entry). */
	public boolean hasComparatorRule() {
		return !isGroup() && this != PLAYER;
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
		if (holder instanceof ShelfBlockEntity) return SHELF;
		if (holder instanceof Inventory || holder instanceof Player) return PLAYER;
		return null;
	}
}
