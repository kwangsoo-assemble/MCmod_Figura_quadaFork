package org.figuramc.figura.mixin.host;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// ★ host:setMovementAllowed(false) — 이동 벡터는 keyPresses 와 따로 셈해진다(KeyboardInput.tick) · protected 라 열어 둔다
@Mixin(ClientInput.class)
public interface ClientInputAccessor {

    @Accessor("moveVector")
    void figura$setMoveVector(Vec2 moveVector);
}
