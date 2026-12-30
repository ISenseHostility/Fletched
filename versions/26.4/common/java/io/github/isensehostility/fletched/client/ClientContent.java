package io.github.isensehostility.fletched.client;

import java.util.function.BiConsumer;

import io.github.isensehostility.fletched.FletchedArrow;
import io.github.isensehostility.fletched.FletchingMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Since 26.4 the game keeps screens and entity renderers in registries, under the name of what they belong to. */
final class ClientContent {
	private ClientContent() {
	}

	static void registerScreens(BiConsumer<String, MenuScreens.ScreenConstructor<?, ?>> registry) {
		MenuScreens.ScreenConstructor<FletchingMenu, FletchingScreen> screen = FletchingScreen::new;
		registry.accept("fletching", screen);
	}

	static void registerEntityRenderers(BiConsumer<String, EntityRendererProvider<?>> registry) {
		EntityRendererProvider<FletchedArrow> renderer = FletchedArrowRenderer::new;
		registry.accept("arrow", renderer);
	}
}
