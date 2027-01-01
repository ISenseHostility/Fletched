package io.github.isensehostility.fletched;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Everything the mod adds to the game. Each loader calls the register methods when its registries are open. */
public final class Fletched {
	public static final String MOD_ID = "fletched";

	/** The game's own table. Data packs can add the ones from other mods. */
	private static final TagKey<Block> TABLES = TagKey.create(Registries.BLOCK, Compat.id("fletching_tables"));

	/** Every arrow but the plain one, which is the game's own. */
	public static final Map<ArrowKind, Item> arrowItems = new LinkedHashMap<>();
	public static EntityType<FletchedArrow> arrowEntity;
	public static MenuType<FletchingMenu> menu;
	/** Whether other mods let a player use what's in their main hand on a block. Only for loaders that don't ask them when a block is placed. */
	public static BiPredicate<Player, BlockHitResult> clickRule = (player, hit) -> true;

	private Fletched() {
	}

	public static void registerItems(BiConsumer<String, Item> registry) {
		for (ArrowKind kind : ArrowKind.ALL) {
			if (!kind.isPlain()) {
				Item item = new FletchedArrowItem(kind, Compat.itemProperties(kind.id()));
				arrowItems.put(kind, item);
				registry.accept(kind.id(), item);
			}
		}
	}

	public static void registerEntities(BiConsumer<String, EntityType<?>> registry) {
		arrowEntity = Compat.arrowEntityType("arrow", FletchedArrow::new);
		registry.accept("arrow", arrowEntity);
	}

	public static void registerMenus(BiConsumer<String, MenuType<?>> registry) {
		menu = new MenuType<>(FletchingMenu::new, FeatureFlags.VANILLA_SET);
		registry.accept("fletching", menu);
	}

	/** To be called once all items are registered. */
	public static void registerDispenserBehavior() {
		arrowItems.values().forEach(Compat::shootFromDispensers);
	}

	public static void fillCreativeTab(Consumer<Item> tab) {
		arrowItems.values().forEach(tab);
	}

	/** Asks the rule above as if they held this item, and sneaked, because then it's about the item and not about the block. */
	static boolean mayUse(Player player, ItemStack item, BlockHitResult hit) {
		ItemStack held = player.getMainHandItem();
		boolean sneaking = player.isShiftKeyDown();
		player.setItemInHand(InteractionHand.MAIN_HAND, item.copy());
		player.setShiftKeyDown(true);
		try {
			return clickRule.test(player, hit);
		} finally {
			player.setShiftKeyDown(sneaking);
			player.setItemInHand(InteractionHand.MAIN_HAND, held);
		}
	}

	static boolean isTable(BlockState state) {
		return state.is(TABLES);
	}

	/** Every loader calls this before the game handles a right-click on a block. Returns whether it opened the table. */
	public static boolean useBlock(Player player, Level level, InteractionHand hand, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!isTable(state) || hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
			return false;
		}
		// Like with any other block, sneaking means you want to use what you're holding.
		if (player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
			return false;
		}
		if (!level.isClientSide()) {
			player.openMenu(new SimpleMenuProvider(
				(id, inventory, opener) -> new FletchingMenu(id, inventory, ContainerLevelAccess.create(level, pos)), state.getBlock().getName()));
		}
		return true;
	}
}
