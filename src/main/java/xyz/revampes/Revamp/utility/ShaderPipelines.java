package xyz.revampes.Revamp.utility;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline.Snippet;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public enum ShaderPipelines {
    ;

    private static final Logger LOGGER = LoggerFactory.getLogger("revampes/pipelines");

    /**
     * Similar to the RENDERTYPE_LINES Snippet, but without fog.
     */
    public static final Snippet FOGLESS_LINES_SNIPPET = RenderPipeline
            .builder(RenderPipelinesAccess.LINES_SNIPPET)
            .withVertexShader(Identifier.parse("revampes:fogless_lines"))
            .withFragmentShader(Identifier.parse("revampes:fogless_lines"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withVertexBinding(0,
                    DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH)
            .withPrimitiveTopology(PrimitiveTopology.LINES).buildSnippet();

    /**
     * Similar to the LINES ShaderPipeline, but with no fog.
     */
    public static final RenderPipeline DEPTH_TEST_LINES =
            RenderPipelinesAccess.register(RenderPipeline.builder(FOGLESS_LINES_SNIPPET)
                    .withLocation(
                            Identifier.parse("revampes:pipeline/depth_test_lines"))
                    .withDepthStencilState(DepthStencilState.DEFAULT).build());

    /**
     * Similar to the LINES ShaderPipeline, but with no depth test or fog.
     */
    public static final RenderPipeline ESP_LINES =
            RenderPipelinesAccess.register(RenderPipeline.builder(FOGLESS_LINES_SNIPPET)
                    .withLocation(Identifier.parse("revampes:pipeline/esp_lines"))
                    .withDepthStencilState(Optional.empty()).build());

    /**
     * Similar to the DEBUG_QUADS ShaderPipeline, but with culling enabled.
     */
    public static final RenderPipeline QUADS = RenderPipelinesAccess
            .register(RenderPipeline.builder(RenderPipelinesAccess.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.parse("revampes:pipeline/quads"))
                    .withDepthStencilState(DepthStencilState.DEFAULT).build());

    /**
     * Similar to the DEBUG_QUADS ShaderPipeline, but with culling enabled
     * and no depth test.
     */
    public static final RenderPipeline ESP_QUADS = RenderPipelinesAccess
            .register(RenderPipeline.builder(RenderPipelinesAccess.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.parse("revampes:pipeline/esp_quads"))
                    .withDepthStencilState(Optional.empty()).build());

    /**
     * Similar to the DEBUG_QUADS ShaderPipeline, but with no depth test.
     */
    public static final RenderPipeline ESP_QUADS_NO_CULLING = RenderPipelinesAccess
            .register(RenderPipeline.builder(RenderPipelinesAccess.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.parse("revampes:pipeline/esp_quads_no_culling"))
                    .withDepthStencilState(Optional.empty()).withCull(false).build());

    /**
     * Camera facing geometry written as an unordered triangle list, mirroring IQAddons'
     * {@code circleFilled*} pipelines (POSITION_COLOR, culling off).
     */
    public static final Snippet WORLD_TRIANGLES_SNIPPET = RenderPipeline
            .builder(RenderPipelinesAccess.DEBUG_FILLED_SNIPPET)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withCull(false)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .buildSnippet();

    public static final RenderPipeline WORLD_TRIANGLES = RenderPipelinesAccess.register(
            RenderPipeline.builder(WORLD_TRIANGLES_SNIPPET)
                    .withLocation(Identifier.parse("revampes:pipeline/world_triangles"))
                    .withDepthStencilState(DepthStencilState.DEFAULT)
                    .build());

    public static final RenderPipeline ESP_WORLD_TRIANGLES = RenderPipelinesAccess.register(
            RenderPipeline.builder(WORLD_TRIANGLES_SNIPPET)
                    .withLocation(Identifier.parse("revampes:pipeline/esp_world_triangles"))
                    .withDepthStencilState(Optional.empty())
                    .build());

    public static final RenderPipeline ENTITY_TRANSLUCENT_NO_DEPTH = RenderPipelinesAccess
            .register(copyWithoutDepth(RenderPipelines.ENTITY_TRANSLUCENT,
                    Identifier.parse("revampes:pipeline/entity_translucent_no_depth")));

    /**
     * Every pipeline declared above. 26.3 only compiles the pipelines that are in
     * the vanilla {@code RenderPipelines.requiredPipelines()} / {@code optionalPipelines()}
     * maps during a shader reload, so pipelines registered from a mod are never
     * compiled by vanilla and are absent from the {@code PipelineCache} that
     * {@code RenderSystem.getCompiledPipeline} reads. They have to be compiled
     * explicitly through {@link #compile(PipelineCache)}.
     */
    private static final List<RenderPipeline> ALL = List.of(DEPTH_TEST_LINES, ESP_LINES, QUADS,
            ESP_QUADS, ESP_QUADS_NO_CULLING, WORLD_TRIANGLES, ESP_WORLD_TRIANGLES,
            ENTITY_TRANSLUCENT_NO_DEPTH);

    /**
     * Compiles every pipeline declared in this class into {@code cache}.
     * <p>
     * Compilation is driven by {@link PipelineCache#get(RenderPipeline)}, which
     * builds the pipeline on demand from the cache's own {@code ShaderSource} and
     * memoizes the result. Must be called on the render thread, right after the
     * shader reload has installed a fresh cache, so later
     * {@code RenderSystem.getCompiledPipeline} calls are cache hits.
     */
    public static void compile(PipelineCache cache) {
        for (RenderPipeline pipeline : ALL) {
            try {
                if (cache.get(pipeline) == null) {
                    LOGGER.error("Revampes pipeline {} failed to compile; shaders {} could not be built",
                            pipeline.getLocation(), describeShaders(pipeline));
                }
            } catch (Exception e) {
                LOGGER.error("Revampes pipeline {} failed to compile; shaders {} could not be built",
                        pipeline.getLocation(), describeShaders(pipeline), e);
            }
        }
    }

    /**
     * Lists the {@code assets/<namespace>/shaders/} files a pipeline needs, so a
     * compile failure points at the exact resources instead of just a pipeline id.
     */
    private static String describeShaders(RenderPipeline pipeline) {
        return pipeline.getShaders().entrySet().stream()
                .map(entry -> entry.getKey().getName() + "=" + entry.getValue())
                .collect(Collectors.joining(", ", "[", "]"));
    }

    private static RenderPipeline copyWithoutDepth(RenderPipeline source, Identifier location) {
        // 26.3: shaders are stored per ShaderType, replacing getVertexShader()/getFragmentShader().
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(location)
                .withVertexShader(source.getShaders().get(ShaderType.VERTEX))
                .withFragmentShader(source.getShaders().get(ShaderType.FRAGMENT))
                .withCull(source.isCull())
                .withPrimitiveTopology(source.getPrimitiveTopology())
                .withDepthStencilState(Optional.empty());

        List<ColorTargetState> colorTargetStates = source.getColorTargetStates();
        for (int i = 0; i < colorTargetStates.size(); i++) {
            ColorTargetState state = colorTargetStates.get(i);
            if (state == null) {
                builder.withUnusedColorTargetState(i);
            } else {
                builder.withColorTargetState(i, state);
            }
        }

        List<VertexFormat> vertexBindings = source.getVertexFormatBindings();
        for (int i = 0; i < vertexBindings.size(); i++) {
            builder.withVertexBinding(i, vertexBindings.get(i));
        }
        source.getBindGroupLayouts().forEach(builder::withBindGroupLayout);

        return builder.build();
    }
}
