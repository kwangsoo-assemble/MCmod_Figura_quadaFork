package org.figuramc.figura.utils;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.resources.Identifier;

/**
  * Structural pipeline classification helpers.
  *
  * <p>Emissive/glow pipelines use either the entity shader with the
  * {@code EMISSIVE} define (eyes / entity_translucent_emissive) or the
  * dedicated beacon-beam shader pipelines (beacon beams and Figura's
  * cutout/emissive solid material). Both are identified without looking at
  * pipeline names or part names.</p>
  */
public final class RenderPipelineUtils {

    private static final Identifier BEACON_BEAM_SHADER = Identifier.withDefaultNamespace("core/rendertype_beacon_beam");

    private RenderPipelineUtils() {
    }

    public static boolean isEmissive(RenderPipeline pipeline) {
        if (pipeline == null)
            return false;

        // Beacon-beam pipelines use their own shader program and do not carry the
        // entity EMISSIVE define. 26.4 builds them per OIT stage (no constants),
        // so identify them by their vertex shader instead of pipeline identity.
        if (BEACON_BEAM_SHADER.equals(pipeline.getShaders().get(ShaderType.VERTEX)))
            return true;

        for (String flag : pipeline.getShaderDefines().flags()) {
            if ("EMISSIVE".equals(flag))
                return true;
        }

        return false;
    }
}