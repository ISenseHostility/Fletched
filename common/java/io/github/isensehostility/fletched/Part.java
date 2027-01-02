package io.github.isensehostility.fletched;

import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * One of the three parts of an arrow. The first of each kind is the ordinary one, and the others each do one thing.
 * Which items count as a part is up to item tags like {@code fletched:tips/torch}, so data packs can add more.
 */
interface Part {
	TagKey<Item> tag();

	/** Its place in a name: "torch" in Torch Arrow, or nothing for the ordinary part. */
	String word();

	/** What an arrow with this part does, for tooltips. */
	Component effect();

	default boolean isPlain() {
		return this.word().isEmpty();
	}

	/** What happens when it hits something. */
	enum Tip implements Part {
		PLAIN, TORCH, BOUNCY, GROWING;

		private final TagKey<Item> tag = Part.tag("tips", this);

		@Override
		public TagKey<Item> tag() {
			return this.tag;
		}

		@Override
		public String word() {
			return Part.word(this);
		}

		@Override
		public Component effect() {
			return Part.effect(this);
		}
	}

	/** What it is made of. */
	enum Shaft implements Part {
		PLAIN, BLAZING, DIVING;

		private final TagKey<Item> tag = Part.tag("shafts", this);

		@Override
		public TagKey<Item> tag() {
			return this.tag;
		}

		@Override
		public String word() {
			return Part.word(this);
		}

		@Override
		public Component effect() {
			return Part.effect(this);
		}
	}

	/** How it flies. */
	enum Tail implements Part {
		PLAIN, STRAIGHT, FETCHING;

		private final TagKey<Item> tag = Part.tag("tails", this);

		@Override
		public TagKey<Item> tag() {
			return this.tag;
		}

		@Override
		public String word() {
			return Part.word(this);
		}

		@Override
		public Component effect() {
			return Part.effect(this);
		}
	}

	/** The part this item can be used as, or null. */
	static <P extends Part> P find(P[] parts, ItemStack stack) {
		if (!stack.isEmpty()) {
			for (P part : parts) {
				if (stack.is(part.tag())) {
					return part;
				}
			}
		}
		return null;
	}

	private static TagKey<Item> tag(String folder, Enum<?> part) {
		return TagKey.create(Registries.ITEM, Compat.id(folder + "/" + part.name().toLowerCase(Locale.ROOT)));
	}

	private static String word(Enum<?> part) {
		return part.ordinal() == 0 ? "" : part.name().toLowerCase(Locale.ROOT);
	}

	private static MutableComponent effect(Enum<?> part) {
		return Component.translatable("fletched.effect." + part.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GRAY);
	}
}
