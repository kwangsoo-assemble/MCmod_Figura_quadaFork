package org.figuramc.figura.mixin.particle;

import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

// 26.4 — 스프라이트 묶음이 정적 칸 SPRITE_SETS 로 옮겼다(키는 파티클 공급자 레지스트리 키)
@Mixin(ParticleResources.class)
public interface ParticleResourcesAccessor {

    @Accessor("SPRITE_SETS")
    static Map<ResourceKey<ParticleProvider<?>>, ParticleResources.MutableSpriteSet> figura$getSpriteSets() {
        throw new AssertionError();
    }

}
