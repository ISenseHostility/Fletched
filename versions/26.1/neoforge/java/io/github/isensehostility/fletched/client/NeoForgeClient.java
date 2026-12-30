package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Fletched;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class NeoForgeClient {
	private NeoForgeClient() {
	}

	public static void start(IEventBus modBus) {
		modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Fletched.menu, FletchingScreen::new));
		modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(Fletched.arrowEntity, FletchedArrowRenderer::new));
	}
}
