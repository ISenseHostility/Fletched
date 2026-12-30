package io.github.isensehostility.fletched;

import java.util.function.Consumer;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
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

	/** The game adds the potion by itself. */
	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		this.kind.effects().forEach(tooltip);
	}
}
