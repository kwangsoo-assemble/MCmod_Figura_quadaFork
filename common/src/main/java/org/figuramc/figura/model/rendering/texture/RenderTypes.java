package org.figuramc.figura.model.rendering.texture;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.TriState;
import org.figuramc.figura.compat.IrisPortal;
import org.figuramc.figura.utils.FiguraIdentifier;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.BiFunction;
import java.util.function.Function;

public enum RenderTypes {
    NONE(null),

    CUTOUT(RenderType::entityCutoutNoCull),
    CUTOUT_CULL(RenderType::entityCutout),
    CUTOUT_EMISSIVE_SOLID(resourceLocation -> FiguraRenderType.CUTOUT_EMISSIVE_SOLID.apply(resourceLocation, true)),

    TRANSLUCENT(RenderType::entityTranslucent),
    TRANSLUCENT_CULL(RenderType::itemEntityTranslucentCull),

    EMISSIVE(RenderType::eyes),
    EMISSIVE_SOLID(resourceLocation -> RenderType.beaconBeam(resourceLocation, false)),
    EYES(RenderType::eyes),

    // ★ 셰이더 켬이면 진짜 엔드 포탈 블록처럼 그린다(Iris 흉내 — compat/IrisCompat 설명) · 못 쓰면 바닐라 그대로
    END_PORTAL(t -> IrisPortal.portalId() >= 0 ? FiguraRenderType.IRIS_PORTAL : RenderType.endPortal(), false),
    END_GATEWAY(t -> IrisPortal.portalId() >= 0 ? FiguraRenderType.IRIS_PORTAL : RenderType.endGateway(), false),
    TEXTURED_PORTAL(FiguraRenderType.TEXTURED_PORTAL),

    GLINT(t -> RenderType.entityGlint(), false, false),
    GLINT2(t -> RenderType.glint(), false, false),
    TEXTURED_GLINT(FiguraRenderType.TEXTURED_GLINT, true, false),

    LINES(t -> RenderType.lines(), false),
    LINES_STRIP(t -> RenderType.lineStrip(), false),
    SOLID(t -> FiguraRenderType.SOLID, false),

    BLURRY(FiguraRenderType.BLURRY);

    private final Function<ResourceLocation, RenderType> func;
    private final boolean texture, offset;

    RenderTypes(Function<ResourceLocation, RenderType> func) {
        this(func, true);
    }

    RenderTypes(Function<ResourceLocation, RenderType> func, boolean texture) {
        this(func, texture, true);
    }

    RenderTypes(Function<ResourceLocation, RenderType> func, boolean texture, boolean offset) {
        this.func = func;
        this.texture = texture;
        this.offset = offset;
    }

    public boolean isOffset() {
        return offset;
    }

    public RenderType get(ResourceLocation id) {
        if (!texture)
            return func.apply(id);

        return id == null || func == null ? null : func.apply(id);
    }

    /** 셰이더 켬 엔드 포탈 렌더 타입인가 — 그 정점을 쓰는 동안 엔드 포탈 블록 ID 를 켠다(ImmediateAvatarRenderer) */
    public static boolean isIrisPortal(RenderType renderType) {
        return renderType == FiguraRenderType.IRIS_PORTAL;
    }

    private abstract static class FiguraRenderType extends RenderType {

        public FiguraRenderType(String name, int bufferSize, boolean hasCrumbling, boolean translucent, Runnable startAction, Runnable endAction) {
            super(name, bufferSize, hasCrumbling, translucent, startAction, endAction);
        }

        public static final RenderType SOLID = create(
                "figura_solid",
                256,
                FiguraRenderPipelines.FIGURA_SOLID,
                RenderType.CompositeState.builder()
                        .setLineState(new LineStateShard(OptionalDouble.empty()))
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setOutputState(ITEM_ENTITY_TARGET)
                        .createCompositeState(false)
        );

        // 셰이더 켬 엔드 포탈 — 바닐라 entitySolid 와 같은 꼴 · 파이프라인만 FIGURA_PORTAL(Iris 에서 엔드 포탈 짝)
        public static final RenderType IRIS_PORTAL = create(
                "figura_iris_portal",
                1536,
                true,
                false,
                FiguraRenderPipelines.FIGURA_PORTAL,
                CompositeState.builder()
                        .setTextureState(new TextureStateShard(ResourceLocation.withDefaultNamespace("textures/entity/end_portal.png"), false))
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .createCompositeState(true)
        );

        private static final BiFunction<ResourceLocation, Boolean, RenderType> CUTOUT_EMISSIVE_SOLID = Util.memoize(
                (texture, affectsOutline) ->
                        create("figura_cutout_emissive_solid", 256, true, true, RenderPipelines.BEACON_BEAM_TRANSLUCENT,
                                CompositeState.builder()
                                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false))
                                        .setOverlayState(OVERLAY)
                                        .createCompositeState(affectsOutline)));


        public static final Function<ResourceLocation, RenderType> TEXTURED_PORTAL = Util.memoize(
                texture -> create(
                        "figura_textured_portal",
                        256,
                        false,
                        false,
                        RenderPipelines.END_GATEWAY,
                        CompositeState.builder()
                                .setTextureState(
                                        MultiTextureStateShard.builder()
                                                .add(texture, false)
                                                .add(texture, false)
                                                .build()
                                )
                                .createCompositeState(false)
                )
        );

        public static final Function<ResourceLocation, RenderType> BLURRY = Util.memoize(
                texture -> create(
                        "figura_blurry",
                        256,
                        true,
                        true,
                        RenderPipelines.ENTITY_TRANSLUCENT,
                        CompositeState.builder()
                                .setTextureState(new BlurryTextureStateShard(texture, TriState.TRUE, false))
                                .setLightmapState(LIGHTMAP)
                                .setOverlayState(OVERLAY)
                                .createCompositeState(true)
                )
        );

        public static final Function<ResourceLocation, RenderType> TEXTURED_GLINT = Util.memoize(
                texture -> create(
                        "figura_textured_glint_direct",
                        256,
                        false,
                        false,
                        RenderPipelines.GLINT,
                        RenderType.CompositeState.builder()
                                .setTextureState(new TextureStateShard(texture, false))
                                .setTexturingState(ENTITY_GLINT_TEXTURING)
                                .createCompositeState(false)
                )
        );
    }

    public static class FiguraRenderPipelines extends RenderPipelines {
        protected static RenderPipeline.Snippet FIGURA_SOLID_SNIPPET = RenderPipeline.builder(MATRICES_FOG_SNIPPET, GLOBALS_SNIPPET).withVertexShader("core/rendertype_lines").withFragmentShader("core/rendertype_lines").withColorWrite(true).withDepthWrite(true).withBlend(BlendFunction.TRANSLUCENT).withCull(false).withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.QUADS).buildSnippet();

        public static RenderPipeline FIGURA_SOLID = register(RenderPipeline.builder(FIGURA_SOLID_SNIPPET).withLocation(new FiguraIdentifier("pipeline/solid")).build());

        // 바닐라 ENTITY_SOLID 사본(정점 꼴 NEW_ENTITY) — 이름이 달라야 Iris 가 엔드 포탈 짝으로 따로 잇는다(IrisCompat)
        public static RenderPipeline FIGURA_PORTAL = register(RenderPipeline.builder(ENTITY_SNIPPET).withLocation(new FiguraIdentifier("pipeline/portal")).withSampler("Sampler1").build());

    }

    public static class BlurryTextureStateShard extends RenderStateShard.EmptyTextureStateShard {
        private final Optional<ResourceLocation> texture;
        private final boolean mipmap;

        public BlurryTextureStateShard(ResourceLocation resourceLocation, TriState blurry, boolean bl) {
            super(() -> {
                TextureManager textureManager = Minecraft.getInstance().getTextureManager();
                AbstractTexture abstractTexture = textureManager.getTexture(resourceLocation);
                abstractTexture.setUseMipmaps(bl);
                abstractTexture.setFilter(blurry.toBoolean(true), bl);
                RenderSystem.setShaderTexture(0, abstractTexture.getTextureView());
            }, () -> {
            });
            this.texture = Optional.of(resourceLocation);
            this.mipmap = bl;
        }

        protected Optional<ResourceLocation> cutoutTexture() {
            return this.texture;
        }
    }
}