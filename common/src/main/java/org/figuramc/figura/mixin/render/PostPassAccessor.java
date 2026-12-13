package org.figuramc.figura.mixin.render;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

// HUD 후처리 층 uniform — 블록 이름 → 굳은 버퍼(USAGE_UNIFORM 뿐 · 쓰기 불가) · process 동안만 우리 링 버퍼로 바꿔 끼운다
@Mixin(PostPass.class)
public interface PostPassAccessor {
    @Accessor("customUniforms")
    Map<String, GpuBuffer> figura$getCustomUniforms();
}
