package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Fletched;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class NeoForgeClient {
	private NeoForgeClient() {
	}

	public static void start(IEventBus modBus) {
		modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Fletched.menu, FletchingScreen::new));
		modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(Fletched.arrowEntity, FletchedArrowRenderer::new));
		modBus.addListener((RegisterColorHandlersEvent.Item event) -> event.register(PotionLook::color, Fletched.arrowItems.values().toArray(ItemLike[]::new)));
		modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(PotionLook::registerItemProperties));
	}
}
