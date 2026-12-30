package io.github.isensehostility.fletched;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.DispenserBlock;

/** Makes dispensers shoot our arrows instead of dropping them. */
final class Dispensers {
	private Dispensers() {
	}

	static Item.Properties shoot(Item.Properties properties) {
		return properties;
	}

	static void register(Item item) {
		DispenserBlock.registerProjectileBehavior(item);
	}
}
