package io.github.isensehostility.fletched;

import io.github.isensehostility.fletched.client.ForgeClient;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;

@Mod(Fletched.MOD_ID)
public final class ForgeEntry {
	public ForgeEntry(FMLJavaModLoadingContext context) {
		BusGroup modBus = context.getModBusGroup();
		RegisterEvent.getBus(modBus).addListener(ForgeEntry::register);
		FMLCommonSetupEvent.getBus(modBus).addListener(ForgeEntry::setup);
		BuildCreativeModeTabContentsEvent.BUS.addListener(ForgeEntry::fillCreativeTab);
		PlayerInteractEvent.RightClickBlock.BUS.addListener(ForgeEntry::useBlock);
		Fletched.clickRule = ForgeEntry::mayClick;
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

	/** Returns whether to cancel the click, because it opened the table. */
	private static boolean useBlock(PlayerInteractEvent.RightClickBlock event) {
		if (Fletched.useBlock(event.getEntity(), event.getLevel(), event.getHand(), event.getPos())) {
			event.setCancellationResult(InteractionResult.SUCCESS);
			return true;
		}
		return false;
	}

	/** Asks other mods about a click, as the game does when a player uses an item on a block. */
	private static boolean mayClick(Player player, BlockHitResult hit) {
		PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, hit.getBlockPos(), hit);
		return !PlayerInteractEvent.RightClickBlock.BUS.post(event) && event.getUseItem() != Result.DENY;
	}
}
