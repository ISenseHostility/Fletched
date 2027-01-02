package io.github.isensehostility.fletched;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Everything that takes a player: using the table, and shooting what comes out of it. */
public class FletchedTests {
	private static final BlockPos TABLE = new BlockPos(1, 1, 1);
	private static final Item[] TAILS = {Items.FEATHER, Items.PHANTOM_MEMBRANE, Items.STRING};
	private static final Item[] SHAFTS = {Items.STICK, Items.BLAZE_ROD, Items.BAMBOO};
	private static final Item[] TIPS = {Items.FLINT, Items.COAL, Items.SLIME_BALL, Items.BONE_MEAL};

	/** Someone who plays survival, at a spot in the test. */
	private static ServerPlayer player(GameTestHelper test, double x, double y, double z) {
		return player(test, UUID.randomUUID(), x, y, z);
	}

	private static ServerPlayer player(GameTestHelper test, UUID id, double x, double y, double z) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, "fletcher"), false);
		ServerPlayer player = new ServerPlayer(test.getLevel().getServer(), test.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		test.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		Vec3 spot = test.absoluteVec(new Vec3(x, y, z));
		player.snapTo(spot.x, spot.y, spot.z);
		player.getInventory().clearContent();
		return player;
	}

	private static FletchingMenu open(GameTestHelper test, ServerPlayer player) {
		test.setBlock(TABLE, Blocks.FLETCHING_TABLE);
		BlockPos pos = test.absolutePos(TABLE);
		player.gameMode.useItemOn(player, test.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
		if (player.containerMenu instanceof FletchingMenu menu) {
			return menu;
		}
		test.fail("the table didn't open");
		return null;
	}

	private static ItemStack potion(Item item, Holder<Potion> potion) {
		return PotionContents.createItemStack(item, potion);
	}

	private static void put(FletchingMenu menu, ItemStack tail, ItemStack shaft, ItemStack tip) {
		menu.getSlot(FletchingMenu.TAIL).set(tail);
		menu.getSlot(FletchingMenu.SHAFT).set(shaft);
		menu.getSlot(FletchingMenu.TIP).set(tip);
	}

	private static void assertCount(GameTestHelper test, ServerPlayer player, Item item, int count) {
		test.assertValueEqual(player.getInventory().countItem(item), count, item + " in the inventory");
	}

	@GameTest
	public void everyCombination(GameTestHelper test) {
		ServerPlayer player = player(test, 2.5, 1, 1.5);
		FletchingMenu menu = open(test, player);
		for (Part.Tip tip : Part.Tip.values()) {
			for (Part.Shaft shaft : Part.Shaft.values()) {
				for (Part.Tail tail : Part.Tail.values()) {
					ArrowKind kind = new ArrowKind(tip, shaft, tail);
					put(menu, new ItemStack(TAILS[tail.ordinal()]), new ItemStack(SHAFTS[shaft.ordinal()]), new ItemStack(TIPS[tip.ordinal()]));
					ItemStack result = menu.getSlot(FletchingMenu.RESULT).getItem();
					test.assertTrue(result.is(kind.item()) && result.getCount() == 8, "expected 8 " + kind.id() + ", found " + result);
					test.assertValueEqual(ArrowKind.byIndex(kind.index()), kind, "the arrow with number " + kind.index());
				}
			}
		}
		put(menu, new ItemStack(Items.FEATHER), new ItemStack(Items.STICK), new ItemStack(Items.FLINT));
		test.assertTrue(menu.getSlot(FletchingMenu.RESULT).getItem().is(Items.ARROW), "ordinary parts should make ordinary arrows");
		menu.getSlot(FletchingMenu.TIP).set(ItemStack.EMPTY);
		test.assertFalse(menu.getSlot(FletchingMenu.RESULT).hasItem(), "an arrow without a tip");
		player.discard();
		test.succeed();
	}

	@GameTest
	public void shiftClickMakesAll(GameTestHelper test) {
		ServerPlayer player = player(test, 2.5, 1, 1.5);
		FletchingMenu menu = open(test, player);
		put(menu, new ItemStack(Items.STRING, 5), new ItemStack(Items.STICK, 7), new ItemStack(Items.COAL, 6));
		menu.clicked(FletchingMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
		assertCount(test, player, new ArrowKind(Part.Tip.TORCH, Part.Shaft.PLAIN, Part.Tail.FETCHING).item(), 40);
		test.assertFalse(menu.getSlot(FletchingMenu.TAIL).hasItem(), "string left over");
		test.assertValueEqual(menu.getSlot(FletchingMenu.SHAFT).getItem().getCount(), 2, "sticks left");
		test.assertValueEqual(menu.getSlot(FletchingMenu.TIP).getItem().getCount(), 1, "coal left");
		player.closeContainer();
		assertCount(test, player, Items.STICK, 2);
		assertCount(test, player, Items.COAL, 1);
		player.discard();
		test.succeed();
	}

	@GameTest
	public void potionTipsOneBatch(GameTestHelper test) {
		ServerPlayer player = player(test, 2.5, 1, 1.5);
		FletchingMenu menu = open(test, player);
		put(menu, new ItemStack(Items.FEATHER, 3), new ItemStack(Items.STICK, 3), new ItemStack(Items.FLINT, 3));
		menu.getSlot(FletchingMenu.POTION).set(potion(Items.POTION, Potions.STRONG_HEALING));
		menu.clicked(FletchingMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
		assertCount(test, player, Items.TIPPED_ARROW, 8);
		assertCount(test, player, Items.ARROW, 0);
		assertCount(test, player, Items.GLASS_BOTTLE, 1);
		test.assertValueEqual(menu.getSlot(FletchingMenu.TIP).getItem().getCount(), 2, "flint left");

		put(menu, new ItemStack(Items.STRING), new ItemStack(Items.STICK), new ItemStack(Items.SLIME_BALL));
		menu.getSlot(FletchingMenu.POTION).set(potion(Items.SPLASH_POTION, Potions.POISON));
		menu.clicked(FletchingMenu.RESULT, 0, ContainerInput.PICKUP, player);
		ItemStack arrows = menu.getCarried();
		test.assertValueEqual(arrows.getCount(), 8, "arrows");
		test.assertTrue(arrows.get(DataComponents.POTION_CONTENTS).is(Potions.POISON), "expected poison on " + arrows);
		player.discard();
		test.succeed();
	}

	@GameTest
	public void onlyPartsFit(GameTestHelper test) {
		ServerPlayer player = player(test, 2.5, 1, 1.5);
		FletchingMenu menu = open(test, player);
		List<ItemStack> misfits = List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.GLASS_BOTTLE), potion(Items.POTION, Potions.WATER), potion(Items.POTION, Potions.AWKWARD));
		for (int slot = FletchingMenu.TAIL; slot <= FletchingMenu.RESULT; slot++) {
			for (ItemStack misfit : misfits) {
				test.assertFalse(menu.getSlot(slot).mayPlace(misfit), misfit + " fits in slot " + slot);
			}
		}
		// From the inventory, everything finds its own slot.
		Item[] parts = {Items.PHANTOM_MEMBRANE, Items.BAMBOO, Items.CHARCOAL};
		for (int i = 0; i < parts.length; i++) {
			player.getInventory().setItem(9 + i, new ItemStack(parts[i], 2));
			menu.clicked(5 + i, 0, ContainerInput.QUICK_MOVE, player);
			test.assertTrue(menu.getSlot(i).getItem().is(parts[i]), parts[i] + " didn't go to slot " + i);
		}
		player.discard();
		test.succeed();
	}

	@GameTest
	public void fullInventoryLosesNothing(GameTestHelper test) {
		ServerPlayer player = player(test, 2.5, 1, 1.5);
		FletchingMenu menu = open(test, player);
		for (int i = 0; i < 36; i++) {
			player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		}
		Item arrow = new ArrowKind(Part.Tip.BOUNCY, Part.Shaft.PLAIN, Part.Tail.PLAIN).item();
		player.getInventory().setItem(3, new ItemStack(arrow, 60));
		put(menu, new ItemStack(Items.FEATHER, 2), new ItemStack(Items.STICK, 2), new ItemStack(Items.SLIME_BALL, 2));
		menu.clicked(FletchingMenu.RESULT, 0, ContainerInput.QUICK_MOVE, player);
		int dropped = test.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(2),
			item -> item.getItem().is(arrow)).stream().mapToInt(item -> item.getItem().getCount()).sum();
		int kept = player.getInventory().countItem(arrow);
		int left = menu.getSlot(FletchingMenu.TIP).getItem().getCount();
		test.assertValueEqual(kept + dropped + left * 8, 60 + 16, "arrows in the inventory, on the floor and still to make");
		player.discard();
		test.succeed();
	}

	private static FletchedArrow shoot(GameTestHelper test, ServerPlayer player, ArrowKind kind, Vec3 at) {
		FletchedArrow arrow = (FletchedArrow) ((FletchedArrowItem) kind.item()).createArrow(test.getLevel(), new ItemStack(kind.item()), player, new ItemStack(Items.BOW));
		Vec3 way = test.absoluteVec(at).subtract(player.getEyePosition());
		arrow.shoot(way.x, way.y, way.z, 3, 0);
		arrow.pickup = AbstractArrow.Pickup.ALLOWED;
		test.getLevel().addFreshEntity(arrow);
		test.onEachTick(player::doTick);
		return arrow;
	}

	private static ArrowKind fetching(Part.Tip tip) {
		return new ArrowKind(tip, Part.Shaft.PLAIN, Part.Tail.FETCHING);
	}

	private static void floorAndWall(GameTestHelper test) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				test.setBlock(x, 0, z, Blocks.STONE);
				test.setBlock(x, z, 7, Blocks.STONE);
			}
		}
	}

	@GameTest
	public void fetchesFromTheFloor(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		test.spawnItem(Items.DIAMOND, new Vec3(4.5, 1, 6.5));
		test.spawnItem(Items.EMERALD, new Vec3(3.5, 1, 5.5));
		Vec3 orb = test.absoluteVec(new Vec3(5.5, 1, 6));
		test.getLevel().addFreshEntity(new ExperienceOrb(test.getLevel(), orb.x, orb.y, orb.z, 5));
		shoot(test, player, fetching(Part.Tip.PLAIN), new Vec3(4.5, 1.5, 7));
		test.succeedWhen(() -> {
			assertCount(test, player, Items.DIAMOND, 1);
			assertCount(test, player, Items.EMERALD, 1);
			assertCount(test, player, fetching(Part.Tip.PLAIN).item(), 1);
			test.assertTrue(player.totalExperience == 5, "no XP yet");
			player.discard();
		});
	}

	@GameTest
	public void fetchesWhatItKills(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		test.spawnWithNoFreeWill(EntityTypes.CHICKEN, new Vec3(4.5, 1, 5.5)).setHealth(1);
		shoot(test, player, fetching(Part.Tip.PLAIN), new Vec3(4.5, 1.4, 5.5));
		test.succeedWhen(() -> {
			assertCount(test, player, Items.CHICKEN, 1);
			assertCount(test, player, fetching(Part.Tip.PLAIN).item(), 1);
			player.discard();
		});
	}

	@GameTest
	public void bouncesThenFetches(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		shoot(test, player, fetching(Part.Tip.BOUNCY), new Vec3(4.5, 3, 7));
		test.succeedWhen(() -> {
			assertCount(test, player, fetching(Part.Tip.BOUNCY).item(), 1);
			player.discard();
		});
	}

	/** The furthest spot where a player touches an arrow is just too far away for an item. */
	@GameTest
	public void loadArrivesWithTheArrow(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 1.5);
		ItemStack stack = new ItemStack(fetching(Part.Tip.PLAIN).item());
		FletchedArrow arrow = new FletchedArrow(test.getLevel(), player.getX(), player.getY(), player.getZ() + 1.5, stack);
		arrow.setNoPhysics(true);
		ItemEntity diamond = test.spawnItem(Items.DIAMOND, new Vec3(4.5, 1, 3));
		test.getLevel().addFreshEntity(arrow);
		Compat.ride(diamond, arrow);
		arrow.playerTouch(player);
		test.assertTrue(arrow.isRemoved(), "the arrow wasn't picked up");
		test.onEachTick(player::doTick);
		test.succeedWhen(() -> {
			assertCount(test, player, Items.DIAMOND, 1);
			player.discard();
		});
	}

	/** An arrow on its way to someone, with a diamond on its back. */
	private static FletchedArrow onItsWay(GameTestHelper test, ServerPlayer owner, double x, double y, double z) {
		Vec3 spot = test.absoluteVec(new Vec3(x, y, z));
		FletchedArrow arrow = new FletchedArrow(test.getLevel(), spot.x, spot.y, spot.z, new ItemStack(fetching(Part.Tip.PLAIN).item()));
		arrow.setOwner(owner);
		arrow.pickup = AbstractArrow.Pickup.ALLOWED;
		arrow.setNoPhysics(true);
		ItemEntity diamond = test.spawnItem(Items.DIAMOND, new Vec3(x, y, z));
		diamond.setNoPickUpDelay();
		test.getLevel().addFreshEntity(arrow);
		Compat.ride(diamond, arrow);
		return arrow;
	}

	@GameTest
	public void othersCantTakeWhatComesBack(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer owner = player(test, 4.5, 1, 0.5);
		ServerPlayer bystander = player(test, 4.5, 1, 3.5);
		onItsWay(test, owner, 4.5, 1.5, 6);
		test.onEachTick(bystander::doTick);
		test.onEachTick(owner::doTick);
		test.succeedWhen(() -> {
			assertCount(test, owner, Items.DIAMOND, 1);
			assertCount(test, owner, fetching(Part.Tip.PLAIN).item(), 1);
			owner.discard();
			bystander.discard();
		});
	}

	@GameTest
	public void dropsEverythingWhenTheOwnerLeaves(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer owner = player(test, 4.5, 1, 0.5);
		FletchedArrow arrow = onItsWay(test, owner, 4.5, 1.5, 6);
		owner.discard();
		ServerPlayer finder = player(test, 4.5, 1, 5.5);
		test.onEachTick(finder::doTick);
		test.succeedWhen(() -> {
			assertCount(test, finder, Items.DIAMOND, 1);
			assertCount(test, finder, fetching(Part.Tip.PLAIN).item(), 1);
			test.assertTrue(arrow.isRemoved(), "there is another arrow");
			finder.discard();
		});
	}

	/** Otherwise, leaving at the right moment would get around spawn protection and claims. */
	@GameTest
	public void noTorchWhenTheOwnerLeaves(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		FletchedArrow arrow = shoot(test, player, new ArrowKind(Part.Tip.TORCH, Part.Shaft.PLAIN, Part.Tail.PLAIN), new Vec3(4.5, 3.5, 7));
		player.discard();
		test.succeedWhen(() -> {
			test.assertTrue(arrow.isStuck(), "the arrow didn't land yet");
			test.assertBlockNotPresent(Blocks.WALL_TORCH, new BlockPos(4, 3, 6));
		});
	}

	/** Mods that protect land turn down the click, and that's all they do. */
	@GameTest
	public void noTorchInAClaim(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		ItemStack bow = new ItemStack(Items.BOW);
		player.setItemInHand(InteractionHand.MAIN_HAND, bow);
		UseBlockCallback.EVENT.register((someone, level, hand, hit) ->
			someone == player && someone.getItemInHand(hand).is(Items.TORCH) ? InteractionResult.FAIL : InteractionResult.PASS);
		FletchedArrow arrow = shoot(test, player, new ArrowKind(Part.Tip.TORCH, Part.Shaft.PLAIN, Part.Tail.PLAIN), new Vec3(4.5, 3.5, 7));
		test.succeedWhen(() -> {
			test.assertTrue(arrow.isStuck(), "the arrow didn't land yet");
			test.assertBlockNotPresent(Blocks.WALL_TORCH, new BlockPos(4, 3, 6));
			test.assertTrue(player.getMainHandItem() == bow && !player.isShiftKeyDown(), "the player isn't the same as before");
			player.discard();
		});
	}

	@GameTest
	public void torchForAPlayer(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		FletchedArrow arrow = shoot(test, player, fetching(Part.Tip.TORCH), new Vec3(4.5, 3.5, 7));
		test.succeedWhen(() -> {
			test.assertBlockPresent(Blocks.WALL_TORCH, new BlockPos(4, 3, 6));
			test.assertTrue(arrow.isRemoved(), "the arrow is still there");
			assertCount(test, player, Items.TORCH, 0);
			player.discard();
		});
	}

	@GameTest
	public void noTorchForAnAdventurer(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		player.setGameMode(GameType.ADVENTURE);
		shoot(test, player, new ArrowKind(Part.Tip.TORCH, Part.Shaft.PLAIN, Part.Tail.PLAIN), new Vec3(4.5, 3.5, 7));
		test.runAfterDelay(20, () -> {
			test.assertBlockNotPresent(Blocks.WALL_TORCH, new BlockPos(4, 3, 6));
			player.discard();
			test.succeed();
		});
	}

	private static final BlockPos CROP = new BlockPos(4, 1, 5);

	/** Shoots at what the wheat stands on, because an arrow flies through the wheat itself. It drops a bit on the way. */
	private static FletchedArrow shootAtWheat(GameTestHelper test, ServerPlayer player) {
		floorAndWall(test);
		test.setBlock(CROP.below(), Blocks.FARMLAND);
		test.setBlock(CROP, Blocks.WHEAT);
		return shoot(test, player, new ArrowKind(Part.Tip.GROWING, Part.Shaft.PLAIN, Part.Tail.FETCHING), new Vec3(4.5, 1.1, 5.5));
	}

	private static int age(GameTestHelper test) {
		return test.getBlockState(CROP).getValue(CropBlock.AGE);
	}

	@GameTest
	public void growsForAPlayer(GameTestHelper test) {
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		FletchedArrow arrow = shootAtWheat(test, player);
		test.succeedWhen(() -> {
			test.assertTrue(age(test) > 0, "the wheat didn't grow");
			test.assertTrue(arrow.isRemoved(), "the arrow is still there");
			assertCount(test, player, Items.BONE_MEAL, 0);
			player.discard();
		});
	}

	/** It comes back when there was nothing to grow, and can be used again. */
	@GameTest
	public void growingArrowComesBackFromStone(GameTestHelper test) {
		floorAndWall(test);
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		shoot(test, player, fetching(Part.Tip.GROWING), new Vec3(4.5, 3.5, 7));
		test.succeedWhen(() -> {
			assertCount(test, player, fetching(Part.Tip.GROWING).item(), 1);
			player.discard();
		});
	}

	@GameTest
	public void nothingGrowsForAnAdventurer(GameTestHelper test) {
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		player.setGameMode(GameType.ADVENTURE);
		shootAtWheat(test, player);
		test.succeedWhen(() -> {
			assertCount(test, player, fetching(Part.Tip.GROWING).item(), 1);
			test.assertValueEqual(age(test), 0, "the age of the wheat");
			player.discard();
		});
	}

	@GameTest
	public void nothingGrowsInAClaim(GameTestHelper test) {
		ServerPlayer player = player(test, 4.5, 1, 0.5);
		UseBlockCallback.EVENT.register((someone, level, hand, hit) ->
			someone == player && someone.getItemInHand(hand).is(Items.BONE_MEAL) ? InteractionResult.FAIL : InteractionResult.PASS);
		shootAtWheat(test, player);
		test.succeedWhen(() -> {
			assertCount(test, player, fetching(Part.Tip.GROWING).item(), 1);
			test.assertValueEqual(age(test), 0, "the age of the wheat");
			player.discard();
		});
	}

	/** Someone who made all 26 arrows of the last version only needs the new ones. */
	@GameTest
	public void everyArrowKeepsItsProgress(GameTestHelper test) throws IOException {
		UUID id = UUID.randomUUID();
		String made = ArrowKind.ALL.stream().filter(kind -> !kind.isPlain() && kind.tip() != Part.Tip.GROWING)
			.map(kind -> '"' + kind.id() + "\": \"2027-01-01 08:00:00 +0000\"").collect(Collectors.joining(", "));
		Path folder = Files.createDirectories(test.getLevel().getServer().getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR));
		Files.writeString(folder.resolve(id + ".json"),
			"{\"fletched:adventure/make_every_arrow\": {\"criteria\": {" + made + "}, \"done\": true}, \"DataVersion\": " + Compat.dataVersion() + "}");
		ServerPlayer player = player(test, id, 2.5, 1, 1.5);
		AdvancementHolder advancement = test.getLevel().getServer().getAdvancements().get(Compat.id("adventure/make_every_arrow"));
		test.assertFalse(player.getAdvancements().getOrStartProgress(advancement).isDone(), "the new arrows don't count");
		ArrowKind.ALL.stream().filter(kind -> kind.tip() == Part.Tip.GROWING).forEach(kind -> player.getInventory().add(new ItemStack(kind.item())));
		test.onEachTick(player::doTick);
		test.succeedWhen(() -> {
			test.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(), "the old arrows don't count anymore");
			player.discard();
		});
	}
}
