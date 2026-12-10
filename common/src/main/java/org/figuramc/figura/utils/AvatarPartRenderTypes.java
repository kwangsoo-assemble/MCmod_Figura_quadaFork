package org.figuramc.figura.utils;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.figuramc.figura.model.PartCustomization;
import org.figuramc.figura.model.rendering.texture.FiguraRenderTypes;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
  * World-only material variants for avatar parts.
  *
  * <p>Fullbright parts ({@code customization.light == FULL_BRIGHT}) are unlit, so
  * they use 26.3's {@code EMISSIVE}  {@code NO_CARDINAL_LIGHTING} pipeline variant
  * (see {@link WorldRenderPipelines#unlit}). Single-face flat parts (halo/ring)
  * that are not fullbright use {@link WorldRenderPipelines#withoutPerFaceLighting}:
  * only {@code PER_FACE_LIGHTING} is removed, so both sides use the same
  * normal-based vertex color while the lightmap/light is preserved. Three-dimensional
  * parts keep their original 26.3 per-face lighting.</p>
  *
  * <p>The opaque cutout variants keep the base pipeline's color target, depth
  * state, cull and {@code ALPHA_CUTOUT}, so clouds/background cannot show through
  * the ring and the depth/occlusion behavior is unchanged. Translucent variants
  * keep the base blend/sort/depth.</p>
  */
public final class AvatarPartRenderTypes {

    private static final Map<Identifier, RenderType> CUTOUT = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> CUTOUT_CULL = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> TRANSLUCENT = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> TRANSLUCENT_CULL = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> FLAT_CUTOUT = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> FLAT_CUTOUT_CULL = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> FLAT_TRANSLUCENT = new ConcurrentHashMap<>();
    private static final Map<Identifier, RenderType> FLAT_TRANSLUCENT_CULL = new ConcurrentHashMap<>();

    /** Identity set of every RenderType created here, used to keep them out of the emissive-last ordering. */
    private static final Set<RenderType> VARIANTS = Collections.newSetFromMap(new IdentityHashMap<>());

    private AvatarPartRenderTypes() {
    }

    public static boolean isVariant(RenderType type) {
        return type != null && VARIANTS.contains(type);
    }

    public static boolean isFullbright(PartCustomization customization) {
        return customization != null && customization.light != null
                        && customization.light == LightCoordsUtil.FULL_BRIGHT;
    }

    public static RenderType get(FiguraRenderTypes type, Identifier texture) {
        if (type == FiguraRenderTypes.CUTOUT)
                return CUTOUT.computeIfAbsent(texture, AvatarPartRenderTypes::createCutout);
        if (type == FiguraRenderTypes.CUTOUT_CULL)
                return CUTOUT_CULL.computeIfAbsent(texture, AvatarPartRenderTypes::createCutoutCull);
        if (type == FiguraRenderTypes.TRANSLUCENT)
                return TRANSLUCENT.computeIfAbsent(texture, AvatarPartRenderTypes::createTranslucent);
        if (type == FiguraRenderTypes.TRANSLUCENT_CULL)
                return TRANSLUCENT_CULL.computeIfAbsent(texture, AvatarPartRenderTypes::createTranslucentCull);

        return null;
    }

    /** Variant that only removes PER_FACE_LIGHTING; used for single-face flat parts. */
    public static RenderType getFlat(FiguraRenderTypes type, Identifier texture) {
        if (type == FiguraRenderTypes.CUTOUT)
                return FLAT_CUTOUT.computeIfAbsent(texture, AvatarPartRenderTypes::createFlatCutout);
        if (type == FiguraRenderTypes.CUTOUT_CULL)
                return FLAT_CUTOUT_CULL.computeIfAbsent(texture, AvatarPartRenderTypes::createFlatCutoutCull);
        if (type == FiguraRenderTypes.TRANSLUCENT)
                return FLAT_TRANSLUCENT.computeIfAbsent(texture, AvatarPartRenderTypes::createFlatTranslucent);
        if (type == FiguraRenderTypes.TRANSLUCENT_CULL)
                return FLAT_TRANSLUCENT_CULL.computeIfAbsent(texture, AvatarPartRenderTypes::createFlatTranslucentCull);

        return null;
    }

    private static RenderType createFlatCutout(Identifier texture) {
        return createFlat("figura_flat_cutout", EntityRenderPipelineVariant.CUTOUT, texture, false);
    }

    private static RenderType createFlatCutoutCull(Identifier texture) {
        return createFlat("figura_flat_cutout_cull", EntityRenderPipelineVariant.CUTOUT_CULL, texture, false);
    }

    private static RenderType createFlatTranslucent(Identifier texture) {
        return createFlat("figura_flat_translucent", EntityRenderPipelineVariant.TRANSLUCENT, texture, true);
    }

    private static RenderType createFlatTranslucentCull(Identifier texture) {
        return createFlat("figura_flat_translucent_cull", EntityRenderPipelineVariant.TRANSLUCENT_CULL, texture, true);
    }

    // 26.4 — 엔티티 파이프라인은 (변형, OIT 단계) 함수다. 반투명(sort)은 단계마다 바닐라 entity 파이프라인을 받아 같은 변형을 얹는다(26.3 의 OIT_ENTITY(_CULL) 짝과 같은 몫)
    private static RenderPipeline entity(EntityRenderPipelineVariant variant, @Nullable OitStage stage) {
        return RenderPipelines.entity(new RenderPipelines.EntityParameters(variant, stage));
    }

    private static RenderType createFlat(String name, EntityRenderPipelineVariant variant, Identifier texture, boolean sort) {
        var builder = (sort
                ? RenderSetup.builder(stage -> WorldRenderPipelines.withoutPerFaceLighting(entity(variant, stage)))
                : RenderSetup.nonOitBuilder(WorldRenderPipelines.withoutPerFaceLighting(entity(variant, null))))
                .withTexture("Sampler0", texture)
                .useLightmap()
                .useOverlay()
                .affectsCrumbling()
                .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE);

        if (sort)
            builder.sortOnUpload();

        RenderType type = RenderType.create(name, builder.createRenderSetup());
        VARIANTS.add(type);
        return type;
    }

    private static RenderType createCutout(Identifier texture) {
        return create("figura_fullbright_cutout", EntityRenderPipelineVariant.CUTOUT, texture, false);
    }

    private static RenderType createCutoutCull(Identifier texture) {
        return create("figura_fullbright_cutout_cull", EntityRenderPipelineVariant.CUTOUT_CULL, texture, false);
    }

    private static RenderType createTranslucent(Identifier texture) {
        return create("figura_fullbright_translucent", EntityRenderPipelineVariant.TRANSLUCENT, texture, true);
    }

    private static RenderType createTranslucentCull(Identifier texture) {
        return create("figura_fullbright_translucent_cull", EntityRenderPipelineVariant.TRANSLUCENT_CULL, texture, true);
    }

    // 빛 무시 변형은 26.3 처럼 OIT 짝이 없다(OIT 를 켜면 FiguraSubmitUtils 가 solid 단계로 보낸다)
    private static RenderType create(String name, EntityRenderPipelineVariant variant, Identifier texture, boolean sort) {
        var builder = RenderSetup.nonOitBuilder(WorldRenderPipelines.unlit(entity(variant, null)))
                .withTexture("Sampler0", texture)
                .useLightmap()
                .useOverlay()
                .affectsCrumbling()
                .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE);
        if (sort)
                builder.sortOnUpload();
        RenderType type = RenderType.create(name, builder.createRenderSetup());
        VARIANTS.add(type);
        return type;
    }
}