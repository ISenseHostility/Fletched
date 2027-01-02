package io.github.isensehostility.fletched;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** One way to put an arrow together. There are 36, and the most ordinary one is the game's own arrow. */
public record ArrowKind(Part.Tip tip, Part.Shaft shaft, Part.Tail tail) {
	public static final List<ArrowKind> ALL;
	public static final ArrowKind PLAIN;

	static {
		List<ArrowKind> all = new ArrayList<>();
		for (Part.Tip tip : Part.Tip.values()) {
			for (Part.Shaft shaft : Part.Shaft.values()) {
				for (Part.Tail tail : Part.Tail.values()) {
					all.add(new ArrowKind(tip, shaft, tail));
				}
			}
		}
		ALL = List.copyOf(all);
		PLAIN = ALL.get(0);
	}

	/** Its place in {@link #ALL}, which is how the server tells clients what an arrow looks like. */
	int index() {
		return (this.tip.ordinal() * Part.Shaft.values().length + this.shaft.ordinal()) * Part.Tail.values().length + this.tail.ordinal();
	}

	static ArrowKind byIndex(int index) {
		return index >= 0 && index < ALL.size() ? ALL.get(index) : PLAIN;
	}

	/** Null for items that aren't one of this mod's arrows. */
	static ArrowKind of(Item item) {
		return item instanceof FletchedArrowItem arrow ? arrow.kind() : null;
	}

	/** For example {@code straight_blazing_torch_arrow}. */
	public String id() {
		return this.parts().map(Part::word).filter(word -> !word.isEmpty()).map(word -> word + "_").collect(Collectors.joining()) + "arrow";
	}

	public boolean isPlain() {
		return this.equals(PLAIN);
	}

	Item item() {
		return this.isPlain() ? Items.ARROW : Fletched.arrowItems.get(this);
	}

	List<Component> effects() {
		return this.parts().filter(part -> !part.isPlain()).map(Part::effect).toList();
	}

	private Stream<Part> parts() {
		return Stream.of(this.tail, this.shaft, this.tip);
	}
}
