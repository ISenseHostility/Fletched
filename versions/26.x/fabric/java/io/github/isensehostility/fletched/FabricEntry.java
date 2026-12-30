package io.github.isensehostility.fletched;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;

public final class FabricEntry implements ModInitializer {
	@Override
	public void onInitialize() {
		Fletched.registerItems((name, item) -> Registry.register(BuiltInRegistries.ITEM, Compat.id(name), item));
		Fletched.registerEntities((name, type) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, Compat.id(name), type));
		Fletched.registerMenus((name, type) -> Registry.register(BuiltInRegistries.MENU, Compat.id(name), type));
		Fletched.registerDispenserBehavior();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(tab -> Fletched.fillCreativeTab(tab::accept));
		UseBlockCallback.EVENT.register((player, level, hand, hit) ->
			Fletched.useBlock(player, level, hand, hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
	}
}
