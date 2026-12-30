package io.github.isensehostility.fletched.client;

import java.util.Map;
import java.util.stream.Collectors;

import io.github.isensehostility.fletched.ArrowKind;
import io.github.isensehostility.fletched.Compat;
import io.github.isensehostility.fletched.FletchedArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Looks like an arrow, with the tip, shaft and tail it's made of. */
public final class FletchedArrowRenderer extends ArrowRenderer<FletchedArrow> {
	private static final Map<ArrowKind, ResourceLocation> TEXTURES = ArrowKind.ALL.stream().collect(Collectors.toMap(
		kind -> kind, kind -> Compat.id("textures/entity/" + kind.id() + ".png")));

	public FletchedArrowRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public ResourceLocation getTextureLocation(FletchedArrow arrow) {
		return TEXTURES.get(arrow.kind());
	}
}
