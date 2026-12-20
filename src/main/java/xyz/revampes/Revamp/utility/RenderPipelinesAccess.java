package xyz.revampes.Revamp.utility;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline.Snippet;

import net.minecraft.client.renderer.RenderPipelines;

/**
 * 26.3 made {@code RenderPipelines.register} and the pipeline {@code *SNIPPET}
 * constants {@code private}. They are widened back to {@code public} through
 * {@code revampes.accesswidener}; this class is the single import site so the
 * rest of the code stays readable.
 */
public final class RenderPipelinesAccess {
    private RenderPipelinesAccess() {
    }

    /** Vanilla {@code rendertype_lines} snippet (vertex binding + shaders). */
    public static final Snippet LINES_SNIPPET = RenderPipelines.LINES_SNIPPET;

    /** Vanilla filled-quad snippet used by {@code DEBUG_FILLED_BOX} / {@code DEBUG_QUADS}. */
    public static final Snippet DEBUG_FILLED_SNIPPET = RenderPipelines.DEBUG_FILLED_SNIPPET;

    /** Vanilla textured GUI snippet used by {@code GUI_TEXTURED}. */
    public static final Snippet GUI_TEXTURED_SNIPPET = RenderPipelines.GUI_TEXTURED_SNIPPET;

    public static RenderPipeline register(RenderPipeline pipeline) {
        return RenderPipelines.register(pipeline);
    }
}
