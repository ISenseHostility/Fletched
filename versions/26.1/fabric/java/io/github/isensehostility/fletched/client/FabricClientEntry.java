package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Fletched;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

public final class FabricClientEntry implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(Fletched.menu, FletchingScreen::new);
		EntityRendererRegistry.register(Fletched.arrowEntity, FletchedArrowRenderer::new);
	}
}
