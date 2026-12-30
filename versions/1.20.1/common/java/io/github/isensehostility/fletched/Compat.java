package io.github.isensehostility.fletched;

import java.util.List;

import net.minecraft.core.Position;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.dispenser.AbstractProjectileDispenseBehavior;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;

/** The handful of calls that are spelled differently in this Minecraft version. */
public final class Compat {
	public static final int NO_POTION = -1;

	private Compat() {
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation(Fletched.MOD_ID, path);
	}

	static Item.Properties itemProperties(String name) {
		return new Item.Properties();
	}

	/** As big as an arrow, and sent to players just as often. The game only uses the name to look for old save formats. */
	static EntityType<FletchedArrow> arrowEntityType(String name, EntityType.EntityFactory<FletchedArrow> factory) {
		return EntityType.Builder.of(factory, MobCategory.MISC).sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(20).build(name);
	}

	static void shootFromDispensers(Item item) {
		DispenserBlock.registerBehavior(item, new AbstractProjectileDispenseBehavior() {
			@Override
			protected Projectile getProjectile(Level level, Position position, ItemStack stack) {
				return new FletchedArrow(level, position.x(), position.y(), position.z(), stack);
			}
		});
	}

	static void setOnFire(Entity entity, int seconds) {
		entity.setSecondsOnFire(seconds);
	}

	static void ride(Entity passenger, Entity vehicle) {
		passenger.startRiding(vehicle, true);
	}

	static void onCrafted(ItemStack stack, Player player, int amount) {
		stack.onCraftedBy(player.level(), player, amount);
	}

	static boolean isSame(ItemStack a, ItemStack b) {
		return ItemStack.isSameItemSameTags(a, b);
	}

	static boolean isPotionWithEffects(ItemStack stack) {
		return stack.getItem() instanceof PotionItem && !PotionUtils.getMobEffects(stack).isEmpty();
	}

	static void copyPotion(ItemStack potion, ItemStack arrows) {
		PotionUtils.setPotion(arrows, PotionUtils.getPotion(potion));
		PotionUtils.setCustomEffects(arrows, PotionUtils.getCustomEffects(potion));
	}

	/** {@link #NO_POTION} for arrows that aren't tipped. */
	public static int potionColor(ItemStack arrows) {
		return PotionUtils.getMobEffects(arrows).isEmpty() ? NO_POTION : PotionUtils.getColor(arrows);
	}

	/** Like a tipped arrow: an eighth of the time a potion gives you. */
	static void applyPotion(ItemStack arrows, LivingEntity target, Entity source) {
		for (MobEffectInstance effect : PotionUtils.getPotion(arrows).getEffects()) {
			target.addEffect(new MobEffectInstance(effect.getEffect(), Math.max(effect.mapDuration(ticks -> ticks / 8), 1),
				effect.getAmplifier(), effect.isAmbient(), effect.isVisible()), source);
		}
		List<MobEffectInstance> custom = PotionUtils.getCustomEffects(arrows);
		custom.forEach(effect -> target.addEffect(effect, source));
	}

	static void potionParticle(Level level, double x, double y, double z, int color) {
		level.addParticle(ParticleTypes.ENTITY_EFFECT, x, y, z, (color >> 16 & 255) / 255.0, (color >> 8 & 255) / 255.0, (color & 255) / 255.0);
	}
}
