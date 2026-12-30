package io.github.isensehostility.fletched.client;

import java.util.Map;
import java.util.stream.Collectors;

import io.github.isensehostility.fletched.ArrowKind;
import io.github.isensehostility.fletched.Compat;
import io.github.isensehostility.fletched.FletchedArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

/** Looks like an arrow, with the tip, shaft and tail it's made of. */
public final class FletchedArrowRenderer extends ArrowRenderer<FletchedArrow, FletchedArrowRenderer.State> {
	private static final Map<ArrowKind, Identifier> TEXTURES = ArrowKind.ALL.stream().collect(Collectors.toMap(
		kind -> kind, kind -> Compat.id("textures/entity/" + kind.id() + ".png")));

	public FletchedArrowRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FletchedArrow arrow, State state, float partialTick) {
		super.extractRenderState(arrow, state, partialTick);
		state.kind = arrow.kind();
	}

	@Override
	protected Identifier getTextureLocation(State state) {
		return TEXTURES.get(state.kind);
	}

	public static final class State extends ArrowRenderState {
		private ArrowKind kind = ArrowKind.PLAIN;
	}
}
