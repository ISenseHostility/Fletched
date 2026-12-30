package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Compat;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.RegisterEvent;

public final class ForgeClient {
	private ForgeClient() {
	}

	public static void start(BusGroup modBus) {
		RegisterEvent.getBus(modBus).addListener(ForgeClient::register);
	}

	private static void register(RegisterEvent event) {
		event.register(ClientRegistries.MENU_SCREEN, registry -> ClientContent.registerScreens((name, screen) -> registry.register(Compat.id(name), screen)));
		event.register(ClientRegistries.ENTITY_RENDERER, registry -> ClientContent.registerEntityRenderers((name, renderer) -> registry.register(Compat.id(name), renderer)));
	}
}
