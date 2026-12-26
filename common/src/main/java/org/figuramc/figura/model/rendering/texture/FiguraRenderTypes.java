package org.figuramc.figura.model.rendering.texture;

import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.texture.TextureHandle;
import org.jspecify.annotations.Nullable;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.rendertype.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.figuramc.figura.utils.FiguraIdentifier;

import java.util.function.BiFunction;
import java.util.function.Function;

public enum FiguraRenderTypes {
    NONE(null),

    CUTOUT(RenderTypes::entityCutout),
    CUTOUT_CULL(RenderTypes::entityCutoutCull),
    CUTOUT_EMISSIVE_SOLID(resourceLocation -> FiguraRenderType.CUTOUT_EMISSIVE_SOLID.apply(resourceLocation, true)),

    TRANSLUCENT(RenderTypes::entityTranslucent),
    TRANSLUCENT_CULL(RenderTypes::entityTranslucentCull),

    EMISSIVE(RenderTypes::eyes),
    EMISSIVE_SOLID(resourceLocation -> RenderTypes.beaconBeam(resourceLocation, false)),
    EYES(RenderTypes::eyes),

    // ★ 셰이더 켬이면 진짜 엔드 포탈 블록처럼 그린다(Iris 흉내 — compat/IrisCompat 설명) · 못 쓰면 바닐라 그대로
    END_PORTAL(t -> org.figuramc.figura.compat.IrisPortal.portalId() >= 0 ? FiguraRenderType.IRIS_PORTAL : RenderTypes.endPortal(), false),
    END_GATEWAY(t -> org.figuramc.figura.compat.IrisPortal.portalId() >= 0 ? FiguraRenderType.IRIS_PORTAL : RenderTypes.endGateway(), false),
    TEXTURED_PORTAL(FiguraRenderType.TEXTURED_PORTAL),

    GLINT(t -> FiguraRenderType.SHIELD_GLINT, false, false),
    GLINT2(t -> FiguraRenderType.GLINT, false, false),
    TEXTURED_GLINT(FiguraRenderType.TEXTURED_GLINT, true, false),

    LINES(t -> RenderTypes.lines(), false),
    LINES_STRIP(t -> RenderTypes.lines(), false),
    SOLID(t -> FiguraRenderType.SOLID, false),

    BLURRY(FiguraRenderType.BLURRY);

    private final Function<Identifier, RenderType> func;
    private final boolean texture, offset;

    FiguraRenderTypes(Function<Identifier, RenderType> func) {
        this(func, true);
    }

    FiguraRenderTypes(Function<Identifier, RenderType> func, boolean texture) {
        this(func, texture, true);
    }

    FiguraRenderTypes(Function<Identifier, RenderType> func, boolean texture, boolean offset) {
        this.func = func;
        this.texture = texture;
        this.offset = offset;
    }

    public boolean isOffset() {
        return offset;
    }

    public RenderType get(Identifier id) {
        if (!texture)
            return func.apply(id);

        return id == null || func == null ? null : func.apply(id);
    }

    /** 셰이더 켬 엔드 포탈 렌더 타입인가 — 그 정점을 쓰는 동안 엔드 포탈 블록 ID 를 켠다(FiguraFeatureRenderer) */
    public static boolean isIrisPortal(RenderType renderType) {
        return renderType == FiguraRenderType.IRIS_PORTAL;
    }

    private static class FiguraRenderType {
        // 셰이더 켬 엔드 포탈 — 바닐라 entity_solid 와 같은 꼴(Iris 도 진짜 엔드 포탈을 이것으로 다시 그린다) · 파이프라인만 FIGURA_PORTAL(Iris 에서 엔드 포탈 짝)
        public static final RenderType IRIS_PORTAL = RenderType.create(
                "figura_iris_portal",
                RenderSetup.nonOitBuilder(FiguraRenderPipelines.FIGURA_PORTAL)
                        .withTexture("Sampler0", net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer.END_PORTAL_LOCATION)
                        .useLightmap()
                        .useOverlay()
                        .affectsCrumbling()
                        .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
                        .createRenderSetup()
        );

        private static final BiFunction<Identifier, Boolean, RenderType> CUTOUT_EMISSIVE_SOLID = Util.memoize(
                (texture, affectsOutline) ->
                        RenderType.create("figura_cutout_emissive_solid",
                                // 26.4 — 바닐라 반투명 beacon_beam 과 같은 함수(OIT 단계마다 짝을 바닐라가 준다)
                                RenderSetup.builder(stage -> RenderPipelines.beaconBeam(new RenderPipelines.BeaconBeamParameters(true, stage)))
                                        .withTexture("Sampler0", texture)
                                        .affectsCrumbling()
                                        .sortOnUpload()
                                        .useOverlay()
                                        .setOutline(affectsOutline ? RenderSetup.OutlineProperty.AFFECTS_OUTLINE : RenderSetup.OutlineProperty.NONE)
                                        .createRenderSetup()
                        )
        );


        public static final Function<Identifier, RenderType> TEXTURED_PORTAL = Util.memoize(
                texture -> RenderType.create(
                        "figura_textured_portal",
                        RenderSetup.nonOitBuilder(RenderPipelines.endPortal(new RenderPipelines.EndPortalParameters(true, false)))
                                .withTexture("Sampler0", texture)
                                .withTexture("Sampler1", texture)
                                .setOutline(RenderSetup.OutlineProperty.NONE)
                                .createRenderSetup()
                )
        );

        public static final Function<Identifier, RenderType> BLURRY = Util.memoize(
                texture -> RenderType.create(
                        "figura_blurry",
                        // 바닐라 entity_translucent 와 같은 함수(다른 것은 흐린 샘플러 하나)
                        RenderSetup.builder(stage -> RenderPipelines.entity(new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.TRANSLUCENT, stage)))
                                .affectsCrumbling()
                                .sortOnUpload()
                                .useLightmap()
                                .useOverlay()
                                .withTexture("Sampler0", texture, () -> {
                                    GpuDevice device = RenderSystem.getDevice();
                                    TextureHandle handle = Minecraft.getInstance().getTextureManager().getTexture(texture);
                                    // basically copy it the sampler the texture set to linear to blur it
                                    return device.createSampler(handle.sampler().getAddressModeU(), handle.sampler().getAddressModeV(),
                                            FilterMode.LINEAR, FilterMode.LINEAR, handle.sampler().getMaxAnisotropy(), handle.sampler().getMaxLod());
                                })
                                .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
                                .createRenderSetup()
                )
        );

        // 1.21.8 GLINT2 = RenderType.glint() — 26.3 에는 같은 타입이 없다.
        // ⚠ trimmedArmorGlint 로 대신하지 마라 — 깊이를 밀어(VIEW_OFFSET_Z_LAYERING) 반짝임의 «깊이 같음» 검사에서 다 떨어진다
        public static final RenderType GLINT = RenderType.create(
                "figura_glint",
                RenderSetup.builder(FiguraRenderPipelines::glint)
                        .withTexture("Sampler0", ItemFeatureRenderer.ENCHANTED_GLINT_ITEM)
                        .setTextureTransform(TextureTransform.GLINT_TEXTURING)
                        .withForcedSolidModelPhase()
                        .createRenderSetup()
        );

        // 1.21.8 SOLID — 텍스처 없이 꼭짓점 색 하나로 채운다(entitySolid 는 텍스처를 입혀 모습이 다르다)
        public static final RenderType SOLID = RenderType.create(
                "figura_solid",
                RenderSetup.builder(FiguraRenderPipelines::solidColor)
                        .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                        .createRenderSetup()
        );

        // 바닐라 patternedShieldGlint 사본 — 바닐라 렌더 타입에는 OIT 짝을 못 붙인다
        public static final RenderType SHIELD_GLINT = RenderType.create(
                "figura_shield_glint",
                RenderSetup.builder(FiguraRenderPipelines::glint)
                        .withTexture("Sampler0", ItemFeatureRenderer.ENCHANTED_GLINT_ITEM)
                        .setTextureTransform(TextureTransform.ENTITY_GLINT_TEXTURING)
                        .withForcedSolidModelPhase()
                        .createRenderSetup()
        );

        // 반짝임 셋은 GLINT_OIT 짝을 쓴다 — 짝이 없으면 OIT 를 켤 때 FiguraSubmitUtils 가 solid 로 보내,
        // «깊이 같음» 으로 찾을 반투명 바탕 깊이가 없어 안 보였다(반투명 바탕은 OIT 단계라 메인 깊이를 안 쓴다)
        public static final Function<Identifier, RenderType> TEXTURED_GLINT = Util.memoize(
                texture -> RenderType.create(
                        "figura_textured_glint_direct",
                        RenderSetup.builder(FiguraRenderPipelines::glint)
                                .withTexture("Sampler0", texture)
                                .setTextureTransform(TextureTransform.ENTITY_GLINT_TEXTURING)
                                .withForcedSolidModelPhase()
                                .createRenderSetup()
                )
        );
    }

    public static class FiguraRenderPipelines {
        public static final RenderPipeline FIGURA_SOLID = copyEntitySolid("pipeline/solid");
        // 바닐라 entity solid 사본 — 이름이 달라야 Iris 가 엔드 포탈 짝으로 따로 잇는다(IrisCompat)
        public static final RenderPipeline FIGURA_PORTAL = copyEntitySolid("pipeline/portal");

        // SOLID 렌더 타입 — 바닐라 debug 채우기(position_color · 반투명 섞기 · 사각형)에 깊이 쓰기를 켜고 컬링을 끈다(1.21.8 SOLID 와 같은 꼴).
        // 26.4 에는 DEBUG_FILLED_SNIPPET 이 없어 바닐라 debugPrimitive 와 같은 조각을 직접 쌓는다.
        // Iris 프로그램은 IrisCompat 에서 BASIC 으로 정한다(FIGURA_SOLID 의 ENTITIES 는 엔티티 형식용)
        public static final RenderPipeline FIGURA_SOLID_COLOR = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withVertexShader("core/position_color")
                .withFragmentShader("core/position_color")
                .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withLocation(FiguraIdentifier.of("pipeline/solid_color"))
                .withDepthStencilState(DepthStencilState.DEFAULT)
                .withCull(false)
                .build();

        // 반짝임 셋의 OIT 짝 — 바닐라 GLINT 파이프라인과 같은 조각 · 묶음 · 꼭짓점(POSITION_TEX)에 «빛만 더하는 표면»(OIT_ADDITIVE · 바닐라 entity 의 additive 변형과 같은 꼴).
        // 26.4 — 렌더 타입은 «OIT 단계 → 파이프라인» 함수 하나를 든다. 단계가 없으면(OIT 끔) 바닐라 GLINT, 있으면 그 단계 조각을 얹은 우리 파이프라인.
        // 깊이 · 섞기는 넣지 않는다 — OIT 단계 조각이 정한다. 조각 셰이더만 Figura 것(assets/figura/shaders/core/glint_oit.fsh)
        // ⚠ 꼭짓점 꼴을 바닐라 GLINT 와 맞춰 둔다 — 같은 렌더 타입이 두 쪽 파이프라인을 다 쓴다
        private static final Map<OitStage, RenderPipeline> GLINT_OIT = new EnumMap<>(OitStage.class);

        public static RenderPipeline glint(@Nullable OitStage stage) {
            if (stage == null)
                return RenderPipelines.GLINT;
            return GLINT_OIT.computeIfAbsent(stage, FiguraRenderPipelines::buildGlintOit);
        }

        private static RenderPipeline buildGlintOit(OitStage stage) {
            return finishOit(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withBindGroupLayout(BindGroupLayouts.FOG)
                    .withVertexShader("core/glint")
                    .withFragmentShader(FiguraIdentifier.of("core/glint_oit"))
                    .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .withShaderDefine("OIT_ADDITIVE"), stage, "glint");
        }

        // SOLID 의 OIT 짝 — FIGURA_SOLID_COLOR 와 같은 묶음 · 꼭짓점. 짝이 없으면 OIT 를 켤 때 solid 단계로 가서 깊이를 쓰고 뒤 반투명을 지운다
        private static final Map<OitStage, RenderPipeline> SOLID_OIT = new EnumMap<>(OitStage.class);

        public static RenderPipeline solidColor(@Nullable OitStage stage) {
            if (stage == null)
                return FIGURA_SOLID_COLOR;
            return SOLID_OIT.computeIfAbsent(stage, FiguraRenderPipelines::buildSolidOit);
        }

        private static RenderPipeline buildSolidOit(OitStage stage) {
            return finishOit(RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                    .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                    .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS), stage, "solid_color");
        }

        private static RenderPipeline finishOit(RenderPipeline.Builder builder, OitStage stage, String name) {
            builder.withSnippet(switch (stage) {
                case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
                case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
                case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
            });
            return builder.withLocation(FiguraIdentifier.of("pipeline/oit_" + stage.name().toLowerCase(java.util.Locale.ROOT) + "_" + name)).build();
        }

        private static RenderPipeline copyEntitySolid(String path) {
            RenderPipeline base = RenderPipelines.entity(new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.SOLID, null));

            RenderPipeline.Builder builder = RenderPipeline.builder()
                    .withLocation(FiguraIdentifier.of(path))
                    .withPolygonMode(base.getPolygonMode())
                    .withCull(base.isCull())
                    .withPushConstantSize(base.pushConstantSize())
                    .withPrimitiveTopology(base.getPrimitiveTopology());

            if (base.getDepthStencilState() != null)
                builder.withDepthStencilState(base.getDepthStencilState());

            for (var shader : base.getShaders().entrySet()) {
                if (shader.getKey().equals(ShaderType.FRAGMENT))
                    builder = builder.withFragmentShader(shader.getValue());

                if (shader.getKey().equals(ShaderType.VERTEX))
                    builder = builder.withVertexShader(shader.getValue());
            }

            var j = 0;

            for (var color : base.getColorTargetStates()) {
                builder = builder.withColorTargetState(j, color);
                j++;
            }

            for (var define : base.getShaderDefines().values().entrySet()) {
                builder = builder.withShaderDefine(define.getKey(), Integer.parseInt(define.getValue()));
            }

            for (var layoutGroup : base.getBindGroupLayouts()) {
                builder = builder.withBindGroupLayout(layoutGroup);
            }

            var bindings = base.getVertexFormatBindings();

            for (int i = 0; i < bindings.size(); i++) {
                var vertexFormat = bindings.get(i);

                if (vertexFormat != null)
                    builder.withVertexBinding(i, vertexFormat);
            }

            return builder.build();
        }
    }
}