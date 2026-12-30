package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Compat;
import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;

public final class NeoForgeClient {
	private NeoForgeClient() {
	}

	public static void start(IEventBus modBus) {
		modBus.addListener(NeoForgeClient::register);
	}

	private static void register(RegisterEvent event) {
		event.register(ClientRegistries.MENU_SCREEN, registry -> ClientContent.registerScreens((name, screen) -> registry.register(Compat.id(name), screen)));
		event.register(ClientRegistries.ENTITY_RENDERER, registry -> ClientContent.registerEntityRenderers((name, renderer) -> registry.register(Compat.id(name), renderer)));
	}
}
