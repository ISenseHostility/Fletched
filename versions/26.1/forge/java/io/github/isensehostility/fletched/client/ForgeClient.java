package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Fletched;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ForgeClient {
	private ForgeClient() {
	}

	public static void start(BusGroup modBus) {
		FMLClientSetupEvent.getBus(modBus).addListener(event -> event.enqueueWork(() -> MenuScreens.register(Fletched.menu, FletchingScreen::new)));
		EntityRenderersEvent.RegisterRenderers.BUS.addListener(event -> event.registerEntityRenderer(Fletched.arrowEntity, FletchedArrowRenderer::new));
	}
}
