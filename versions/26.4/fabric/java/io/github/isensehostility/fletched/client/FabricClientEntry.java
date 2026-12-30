package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Compat;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;

public final class FabricClientEntry implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientContent.registerScreens((name, screen) -> Registry.register(BuiltInClientRegistries.MENU_SCREEN, Compat.id(name), screen));
		ClientContent.registerEntityRenderers((name, renderer) -> Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, Compat.id(name), renderer));
	}
}
