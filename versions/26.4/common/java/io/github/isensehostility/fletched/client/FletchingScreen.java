package io.github.isensehostility.fletched.client;

import java.util.List;

import io.github.isensehostility.fletched.FletchingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class FletchingScreen extends AbstractContainerScreen<FletchingMenu> {
	public FletchingScreen(FletchingMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		FletchingBackground.draw(graphics, this.menu, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
	}

	@Override
	protected void updateSlotWidgets() {
		SlotWidget.TooltipProvider tooltips = SlotWidget.defaultTooltipWithCustomEmpty(this.minecraft, this::hint);
		this.setSlotWidgets(this.menu.slots.stream()
			.map(slot -> new SlotWidget(slot, this.minecraft, this.imageWidth, this.leftPos, this.topPos, tooltips)).toList());
	}

	private Tooltip hint(Slot slot) {
		List<Component> lines = SlotHints.forSlot(slot.index);
		if (lines.isEmpty() || !this.menu.getCarried().isEmpty()) {
			return null;
		}
		return Tooltip.create(CommonComponents.joinLines(lines));
	}
}
