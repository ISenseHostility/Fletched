package io.github.isensehostility.fletched;

import io.github.isensehostility.fletched.client.ForgeClient;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;

@Mod(Fletched.MOD_ID)
public final class ForgeEntry {
	/** NeoForge 1.20.1 can't pass the context in, so ask for it. This works everywhere. */
	@SuppressWarnings("removal")
	public ForgeEntry() {
		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		modBus.addListener(ForgeEntry::register);
		modBus.addListener(ForgeEntry::setup);
		modBus.addListener(ForgeEntry::fillCreativeTab);
		MinecraftForge.EVENT_BUS.addListener(ForgeEntry::useBlock);
		if (FMLEnvironment.dist == Dist.CLIENT) {
			ForgeClient.start(modBus);
		}
	}

	private static void register(RegisterEvent event) {
		event.register(Registries.ITEM, registry -> Fletched.registerItems((name, item) -> registry.register(Compat.id(name), item)));
		event.register(Registries.ENTITY_TYPE, registry -> Fletched.registerEntities((name, type) -> registry.register(Compat.id(name), type)));
		event.register(Registries.MENU, registry -> Fletched.registerMenus((name, type) -> registry.register(Compat.id(name), type)));
	}

	private static void setup(FMLCommonSetupEvent event) {
		event.enqueueWork(Fletched::registerDispenserBehavior);
	}

	private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.COMBAT) {
			Fletched.fillCreativeTab(event::accept);
		}
	}

	private static void useBlock(PlayerInteractEvent.RightClickBlock event) {
		if (Fletched.useBlock(event.getEntity(), event.getLevel(), event.getHand(), event.getPos())) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			event.setCanceled(true);
		}
	}
}
