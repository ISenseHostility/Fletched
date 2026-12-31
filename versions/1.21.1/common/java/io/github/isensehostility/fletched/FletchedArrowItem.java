package io.github.isensehostility.fletched;

import java.util.List;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

final class FletchedArrowItem extends ArrowItem {
	private final ArrowKind kind;

	FletchedArrowItem(ArrowKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	ArrowKind kind() {
		return this.kind;
	}

	@Override
	public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, ItemStack weapon) {
		return new FletchedArrow(level, shooter, ammo, weapon);
	}

	@Override
	public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction) {
		return new FletchedArrow(level, position.x(), position.y(), position.z(), stack);
	}

	@Override
	public void verifyComponentsAfterLoad(ItemStack stack) {
		Compat.fixOldPotion(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.addAll(this.kind.effects());
		if (Compat.potionColor(stack) != Compat.NO_POTION) {
			Compat.potion(stack).addPotionTooltip(tooltip::add, 0.125F, context.tickRate());
		}
	}
}
