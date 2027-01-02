package io.github.isensehostility.fletched.client;

import java.util.List;
import java.util.stream.Stream;

import io.github.isensehostility.fletched.FletchingMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Tells you what goes into an empty slot and what it does, so that nobody has to look it up. */
final class SlotHints {
	private SlotHints() {
	}

	/** Empty for slots that speak for themselves. */
	static List<Component> forSlot(int slot) {
		return switch (slot) {
			case FletchingMenu.TAIL -> hint("tail", "feather", "phantom_membrane", "string");
			case FletchingMenu.SHAFT -> hint("shaft", "stick", "blaze_rod", "bamboo");
			case FletchingMenu.TIP -> hint("tip", "flint", "coal", "slimeball", "bone_meal");
			case FletchingMenu.POTION -> hint("potion", "any");
			default -> List.of();
		};
	}

	private static List<Component> hint(String slot, String... choices) {
		String key = "fletched.slot." + slot;
		return Stream.concat(
			Stream.<Component>of(Component.translatable(key)),
			Stream.of(choices).<Component>map(choice -> Component.translatable(key + "." + choice).withStyle(ChatFormatting.GRAY))
		).toList();
	}
}
