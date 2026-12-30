package io.github.isensehostility.fletched;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;

/** A slot that knows what it's for, which the game wants to know for the narrator and keyboard controls. */
class ModSlot extends Slot {
	ModSlot(Container container, int index, int x, int y, Role role) {
		super(container, index, x, y, role.section);
	}

	enum Role {
		INPUT(Section.INPUT), RESULT(Section.RESULT), INVENTORY(Section.INVENTORY), HOTBAR(Section.HOTBAR);

		private final Section section;

		Role(Section section) {
			this.section = section;
		}
	}
}
