package io.github.isensehostility.fletched.client;

import io.github.isensehostility.fletched.Compat;
import io.github.isensehostility.fletched.Fletched;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.ItemStack;

/** Tipped arrows drip with their potion. The item models switch over when they see the property, and the color fills the drops. */
public final class PotionLook {
	private static final int DROPS_LAYER = 3;

	private PotionLook() {
	}

	public static void registerItemProperties() {
		Fletched.arrowItems.values().forEach(item -> ItemProperties.register(item, Compat.id("tipped"),
			(stack, level, holder, seed) -> Compat.potionColor(stack) == Compat.NO_POTION ? 0.0F : 1.0F));
	}

	public static int color(ItemStack stack, int layer) {
		return layer == DROPS_LAYER ? 0xFF000000 | Compat.potionColor(stack) : -1;
	}
}
