package io.github.isensehostility.fletched;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.PotionUtils;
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
	public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter) {
		return new FletchedArrow(level, shooter, ammo, null);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.addAll(this.kind.effects());
		if (Compat.potionColor(stack) != Compat.NO_POTION) {
			PotionUtils.addPotionTooltip(stack, tooltip, 0.125F);
		}
	}
}
