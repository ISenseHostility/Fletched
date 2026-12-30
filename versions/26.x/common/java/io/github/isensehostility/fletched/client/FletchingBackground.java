package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Compat;
import io.github.isensehostility.fletched.FletchingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;

/** What the screen looks like. The screens themselves differ between 26.1 and 26.4. */
final class FletchingBackground {
	private static final Identifier TEXTURE = Compat.id("textures/gui/fletching_table.png");

	private FletchingBackground() {
	}

	static void draw(GuiGraphicsExtractor graphics, FletchingMenu menu, int left, int top, int width, int height) {
		draw(graphics, left, top, 0, 0, width, height);
		for (int i = 0; i < FletchingMenu.RESULT; i++) {
			Slot slot = menu.getSlot(i);
			if (!slot.hasItem()) {
				// A faint picture of what goes in here. They are next to the window in the texture.
				draw(graphics, left + slot.x, top + slot.y, 176, i * 16, 16, 16);
			}
		}
	}

	private static void draw(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
		graphics.blit(TEXTURE, x, y, x + width, y + height, u / 256.0F, (u + width) / 256.0F, v / 256.0F, (v + height) / 256.0F);
	}
}
