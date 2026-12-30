package io.github.isensehostility.fletched;

import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.world.item.Item;

/** Makes dispensers shoot our arrows instead of dropping them. Since 26.4 the item says so itself. */
final class Dispensers {
	private Dispensers() {
	}

	static Item.Properties shoot(Item.Properties properties) {
		return properties.dispensed(DispenseBehaviorIds.DEFAULT_PROJECTILE);
	}

	static void register(Item item) {
	}
}
