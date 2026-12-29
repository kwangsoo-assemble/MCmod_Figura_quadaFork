package org.figuramc.figura.mixin.particle;

import net.minecraft.client.particle.SingleQuadParticle;
import org.figuramc.figura.ducks.SingleQuadParticleAccessor;
import org.spongepowered.asm.mixin.Intrinsic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(SingleQuadParticle.class)
public abstract class SingleQuadParticleMixin implements SingleQuadParticleAccessor {

    @Shadow protected float quadSize;

    @Override
    @Intrinsic
    public void figura$fixQuadSize() {
        this.quadSize = 0.2f;
    }


    @Intrinsic
    @Invoker("setAlpha")
    public abstract void figura$setParticleAlpha(float alpha);

    @Intrinsic
    @Accessor("rCol")
    public abstract float figura$getRCol();

    @Intrinsic
    @Accessor("gCol")
    public abstract float figura$getGCol();

    @Intrinsic
    @Accessor("bCol")
    public abstract float figura$getBCol();

    @Intrinsic
    @Accessor("alpha")
    public abstract float figura$getAlpha();

}
