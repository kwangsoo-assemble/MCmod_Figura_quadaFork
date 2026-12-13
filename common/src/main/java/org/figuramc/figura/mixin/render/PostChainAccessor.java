package org.figuramc.figura.mixin.render;

import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

// HUD 후처리 층 uniform — 패스 차례는 JSON passes 차례 그대로(PostChain.load)
@Mixin(PostChain.class)
public interface PostChainAccessor {
    @Accessor("passes")
    List<PostPass> figura$getPasses();
}
