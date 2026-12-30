package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Compat;
import io.github.isensehostility.fletched.FletchingMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class FletchingScreen extends AbstractContainerScreen<FletchingMenu> {
	private static final ResourceLocation TEXTURE = Compat.id("textures/gui/fletching_table.png");

	public FletchingScreen(FletchingMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		this.renderBackground(graphics);
		super.render(graphics, mouseX, mouseY, partialTick);
		this.renderTooltip(graphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
		for (int i = 0; i < FletchingMenu.RESULT; i++) {
			Slot slot = this.menu.getSlot(i);
			if (!slot.hasItem()) {
				// A faint picture of what goes in here. They are next to the window in the texture.
				graphics.blit(TEXTURE, this.leftPos + slot.x, this.topPos + slot.y, 176, i * 16, 16, 16);
			}
		}
	}

	@Override
	protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
		super.renderTooltip(graphics, mouseX, mouseY);
		if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
			graphics.renderComponentTooltip(this.font, SlotHints.forSlot(this.hoveredSlot.index), mouseX, mouseY);
		}
	}
}
