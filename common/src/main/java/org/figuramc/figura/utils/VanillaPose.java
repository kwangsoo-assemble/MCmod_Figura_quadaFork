package org.figuramc.figura.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import org.figuramc.figura.math.vector.FiguraVec3;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * entity:getVanillaPose() (0.1.6.35 판 ⑤ · M91 S6) — 플레이어 · 마네킹의 바닐라 3인칭 파츠 회전.
 * 렌더 상태를 새로 만들어 공유 PlayerModel.setupAnim 을 돌린 뒤 회전을 복사하고, 모델 자세는 부르기 전으로 되돌린다
 * (렌더 이벤트 안에서 불려도 그 순간 그려지던 몸이 흐트러지지 않게). 같은 틱의 두 번째 부르기는 캐시.
 */
public final class VanillaPose {

    private static final String[] NAMES = {"head", "body", "leftArm", "rightArm", "leftLeg", "rightLeg"};
    private static final Map<UUID, Object[]> CACHE = new HashMap<>();

    private VanillaPose() {
    }

    /** 이름 → 회전(도 · vanilla_model getOriginRot 과 같은 부호) · 플레이어 · 마네킹이 아니면 null */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Map<String, FiguraVec3> read(Entity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || entity.level() != mc.level)
            return null;
        long time = mc.level.getGameTime();
        Object[] hit = CACHE.get(entity.getUUID());
        if (hit != null && (Long) hit[0] == time)
            return copy((Map<String, FiguraVec3>) hit[1]);

        EntityRenderer<?, ?> renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
        if (!(renderer instanceof AvatarRenderer<?> avatarRenderer))
            return null;
        AvatarRenderState state = avatarRenderer.createRenderState();
        ((AvatarRenderer) avatarRenderer).extractRenderState(entity, state, 1F);
        PlayerModel model = avatarRenderer.getModel();

        List<ModelPart> parts = model.allParts();
        PartPose[] poses = new PartPose[parts.size()];
        boolean[] visible = new boolean[parts.size()];
        for (int i = 0; i < poses.length; i++) {
            poses[i] = parts.get(i).storePose();
            visible[i] = parts.get(i).visible;
        }
        Map<String, FiguraVec3> out = new LinkedHashMap<>();
        try {
            model.setupAnim(state);
            ModelPart[] read = {model.head, model.body, model.leftArm, model.rightArm, model.leftLeg, model.rightLeg};
            for (int i = 0; i < NAMES.length; i++)
                out.put(NAMES[i], FiguraVec3.of(-read[i].xRot, -read[i].yRot, read[i].zRot).scale(180 / Math.PI));
        } finally {
            for (int i = 0; i < poses.length; i++) {
                parts.get(i).loadPose(poses[i]);
                parts.get(i).visible = visible[i];
            }
        }

        if (CACHE.size() > 256)
            CACHE.clear();
        CACHE.put(entity.getUUID(), new Object[]{time, out});
        return copy(out);
    }

    private static Map<String, FiguraVec3> copy(Map<String, FiguraVec3> src) {
        Map<String, FiguraVec3> out = new LinkedHashMap<>();
        src.forEach((k, v) -> out.put(k, v.copy()));
        return out;
    }
}
