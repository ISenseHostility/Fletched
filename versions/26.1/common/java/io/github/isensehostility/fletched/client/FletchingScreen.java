package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.FletchingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class FletchingScreen extends AbstractContainerScreen<FletchingMenu> {
	public FletchingScreen(FletchingMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(graphics, mouseX, mouseY, partialTick);
		FletchingBackground.draw(graphics, this.menu, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractTooltip(graphics, mouseX, mouseY);
		if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
			graphics.setComponentTooltipForNextFrame(this.font, SlotHints.forSlot(this.hoveredSlot.index), mouseX, mouseY);
		}
	}
}
