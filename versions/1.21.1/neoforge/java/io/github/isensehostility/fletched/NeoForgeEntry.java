package io.github.isensehostility.fletched;

import io.github.isensehostility.fletched.client.NeoForgeClient;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(Fletched.MOD_ID)
public final class NeoForgeEntry {
	public NeoForgeEntry(IEventBus modBus, Dist dist) {
		modBus.addListener(NeoForgeEntry::register);
		modBus.addListener(NeoForgeEntry::setup);
		modBus.addListener(NeoForgeEntry::fillCreativeTab);
		NeoForge.EVENT_BUS.addListener(NeoForgeEntry::useBlock);
		Fletched.clickRule = NeoForgeEntry::mayClick;
		if (dist == Dist.CLIENT) {
			NeoForgeClient.start(modBus);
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

	/** Asks other mods about a click, as the game does when a player uses an item on a block. */
	private static boolean mayClick(Player player, BlockHitResult hit) {
		PlayerInteractEvent.RightClickBlock event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, hit.getBlockPos(), hit);
		return !NeoForge.EVENT_BUS.post(event).isCanceled() && event.getUseItem() != TriState.FALSE;
	}
}
