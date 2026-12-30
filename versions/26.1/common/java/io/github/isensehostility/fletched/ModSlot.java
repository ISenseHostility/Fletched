package io.github.isensehostility.fletched;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** A slot that knows what it's for. Only newer Minecraft versions want to know, for the narrator and keyboard controls. */
class ModSlot extends Slot {
	ModSlot(Container container, int index, int x, int y, Role role) {
		super(container, index, x, y);
	}

	enum Role {
		INPUT, RESULT, INVENTORY, HOTBAR
	}
}
