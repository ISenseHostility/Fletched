package io.github.isensehostility.fletched;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.mojang.serialization.Dynamic;

/**
 * The potion on an arrow, the way Minecraft 1.20.1 saved it. When a world moves to a newer version, the game rewrites that
 * for its own items only. On ours it stays behind among the custom data, so newer versions have to look for it there.
 */
final class OldPotion {
	/** The data version of Minecraft 1.20.1. */
	static final int DATA_VERSION = 3465;
	/** What it's made of. */
	static final List<String> KEYS = List.of("Potion", "CustomPotionEffects", "CustomPotionColor");

	/** Effects had numbers, starting at 1. */
	private static final List<String> EFFECTS = List.of("speed", "slowness", "haste", "mining_fatigue", "strength", "instant_health",
		"instant_damage", "jump_boost", "nausea", "regeneration", "resistance", "fire_resistance", "water_breathing", "invisibility",
		"blindness", "night_vision", "hunger", "weakness", "poison", "wither", "health_boost", "absorption", "saturation", "glowing",
		"levitation", "luck", "unluck", "slow_falling", "conduit_power", "dolphins_grace", "bad_omen", "hero_of_the_village", "darkness");

	private OldPotion() {
	}

	/** The same potion as newer versions write it, or nothing if there is none. */
	static <T> Optional<Dynamic<T>> convert(Dynamic<T> data) {
		if (KEYS.stream().allMatch(key -> data.get(key).result().isEmpty())) {
			return Optional.empty();
		}
		Dynamic<T> potion = data.emptyMap();
		Optional<String> name = data.get("Potion").asString().result().filter(id -> !id.equals("minecraft:empty"));
		if (name.isPresent()) {
			potion = potion.set("potion", data.createString(name.get()));
		}
		Optional<Number> color = data.get("CustomPotionColor").asNumber().result();
		if (color.isPresent()) {
			potion = potion.set("custom_color", data.createInt(color.get().intValue()));
		}
		List<Dynamic<T>> effects = data.get("CustomPotionEffects").asStream().flatMap(OldPotion::convertEffect).toList();
		if (!effects.isEmpty()) {
			potion = potion.set("custom_effects", data.createList(effects.stream()));
		}
		return Optional.of(potion);
	}

	/** Leaves out effects that nobody knows anymore, as the game does. */
	private static <T> Stream<Dynamic<T>> convertEffect(Dynamic<T> effect) {
		int number = effect.get("Id").asInt(0);
		// Forge wrote down the name as well, because the numbers of effects from other mods can change.
		String name = effect.get("forge:id").asString(number > 0 && number <= EFFECTS.size() ? "minecraft:" + EFFECTS.get(number - 1) : "");
		if (name.isEmpty()) {
			return Stream.empty();
		}
		boolean particles = effect.get("ShowParticles").asBoolean(true);
		return Stream.of(effect.emptyMap()
			.set("id", effect.createString(name))
			.set("amplifier", effect.createByte((byte) effect.get("Amplifier").asInt(0)))
			.set("duration", effect.createInt(effect.get("Duration").asInt(0)))
			.set("ambient", effect.createBoolean(effect.get("Ambient").asBoolean(false)))
			.set("show_particles", effect.createBoolean(particles))
			.set("show_icon", effect.createBoolean(effect.get("ShowIcon").asBoolean(particles))));
	}
}
