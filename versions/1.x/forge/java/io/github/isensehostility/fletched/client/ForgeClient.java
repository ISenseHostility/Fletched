package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Fletched;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ForgeClient {
	private ForgeClient() {
	}

	public static void start(IEventBus modBus) {
		modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
			MenuScreens.register(Fletched.menu, FletchingScreen::new);
			PotionLook.registerItemProperties();
		}));
		modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(Fletched.arrowEntity, FletchedArrowRenderer::new));
		modBus.addListener((RegisterColorHandlersEvent.Item event) -> event.register(PotionLook::color, Fletched.arrowItems.values().toArray(ItemLike[]::new)));
	}
}
