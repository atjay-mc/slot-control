package dev.pinnedslots;

import net.minecraft.world.Container;

/** Duck interface exposing the two halves of a double chest. */
public interface CompoundAccess {
	Container pinned$first();
	Container pinned$second();
}
