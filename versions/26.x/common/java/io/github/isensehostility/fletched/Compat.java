package io.github.isensehostility.fletched;

import java.util.Optional;

import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** The handful of calls that are spelled differently in this Minecraft version. */
public final class Compat {
	public static final int NO_POTION = -1;

	private Compat() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(Fletched.MOD_ID, path);
	}

	/** The potion on an arrow works for an eighth of the time, like on a tipped arrow. */
	static Item.Properties itemProperties(String name) {
		return Dispensers.shoot(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id(name))).component(DataComponents.POTION_DURATION_SCALE, 0.125F));
	}

	/** As big as an arrow, and sent to players just as often. */
	static EntityType<FletchedArrow> arrowEntityType(String name, EntityType.EntityFactory<FletchedArrow> factory) {
		return EntityType.Builder.of(factory, MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20).build(ResourceKey.create(Registries.ENTITY_TYPE, id(name)));
	}

	static void shootFromDispensers(Item item) {
		Dispensers.register(item);
	}

	static void setOnFire(Entity entity, int seconds) {
		entity.igniteForSeconds(seconds);
	}

	static void ride(Entity passenger, Entity vehicle) {
		passenger.startRiding(vehicle, true, false);
	}

	static void onCrafted(ItemStack stack, Player player, int amount) {
		stack.onCraftedBy(player, amount);
	}

	static boolean isSame(ItemStack a, ItemStack b) {
		return ItemStack.isSameItemSameComponents(a, b);
	}

	static PotionContents potion(ItemStack stack) {
		return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
	}

	static boolean isPotionWithEffects(ItemStack stack) {
		return stack.getItem() instanceof PotionItem && potion(stack).hasEffects();
	}

	static void copyPotion(ItemStack potion, ItemStack arrows) {
		arrows.set(DataComponents.POTION_CONTENTS, potion(potion));
	}

	/** Puts the potion where it belongs on arrows from a world that comes from 1.20.1. Runs for every stack the game makes, so it has to be quick. */
	public static void fixOldPotion(ItemStack arrows) {
		CustomData data = arrows.get(DataComponents.CUSTOM_DATA);
		if (data == null || arrows.has(DataComponents.POTION_CONTENTS) || ArrowKind.of(arrows.getItem()) == null) {
			return;
		}
		CompoundTag tag = data.copyTag();
		OldPotion.convert(new Dynamic<>(NbtOps.INSTANCE, tag)).flatMap(potion -> PotionContents.CODEC.parse(potion).result()).ifPresent(potion -> {
			arrows.set(DataComponents.POTION_CONTENTS, potion);
			OldPotion.KEYS.forEach(tag::remove);
			CustomData.set(DataComponents.CUSTOM_DATA, arrows, tag);
		});
	}

	/** Which Minecraft version this is, the way it's written in worlds. */
	static int dataVersion() {
		return SharedConstants.getCurrentVersion().dataVersion().version();
	}

	/** The game rewrites the items in a chest when a world moves to a newer version, but not those in entities from mods. */
	static Optional<ItemStack> readOldStack(CompoundTag tag, int version, HolderLookup.Provider registries) {
		Dynamic<Tag> stack = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, tag), version, dataVersion());
		return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), stack.getValue()).result();
	}

	/** {@link #NO_POTION} for arrows that aren't tipped. */
	public static int potionColor(ItemStack arrows) {
		return potion(arrows).hasEffects() ? potion(arrows).getColor() : NO_POTION;
	}

	static void applyPotion(ItemStack arrows, LivingEntity target, Entity source) {
		potion(arrows).forEachEffect(effect -> target.addEffect(effect, source), arrows.getOrDefault(DataComponents.POTION_DURATION_SCALE, 1.0F));
	}

	static void potionParticle(Level level, double x, double y, double z, int color) {
		level.addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, color), x, y, z, 0.0, 0.0, 0.0);
	}
}
