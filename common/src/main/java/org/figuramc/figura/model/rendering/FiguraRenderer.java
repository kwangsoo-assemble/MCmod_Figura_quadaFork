package org.figuramc.figura.model.rendering;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.math.matrix.FiguraMat3;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.model.FiguraModelPart;
import org.figuramc.figura.model.FiguraVertexConsumerProvider;
import org.figuramc.figura.model.ParentType;
import org.figuramc.figura.model.VanillaModelData;
import org.figuramc.figura.model.rendering.nodeRenderer.FiguraSubmission;
import org.figuramc.figura.model.rendering.texture.FiguraTexture;
import org.figuramc.figura.model.rendering.texture.FiguraTextureSet;
import org.joml.Matrix3f;
import org.joml.Matrix4d;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Mainly exists as an abstract superclass for VAO-based and
 * immediate mode avatar renderers. (VAO-based don't exist yet)
 */
public abstract class FiguraRenderer {

    protected final Avatar avatar;
    public FiguraModelPart root;

    protected final Map<ParentType, List<FiguraModelPart>> separatedParts = new ConcurrentHashMap<>();

    protected boolean isRendering, dirty;

    // -- rendering data -- // 

    // entity
    public Entity entity;
    public float yaw, tickDelta;
    public int light;
    public int overlay;
    public float alpha;
    public boolean translucent, glowing;
    public FiguraMat4 posMat = FiguraMat4.of();
    public FiguraMat3 normalMat = FiguraMat3.of();

    // matrices
    public FiguraSubmission lastSubmission;
    public SubmitNodeCollector currentSubmitNodeCollector;
    public int outlineColor = 0;
    public FiguraVertexConsumerProvider currentVertexConsumerProvider;
    public VanillaModelData vanillaModelData = new VanillaModelData();

    public PartFilterScheme currentFilterScheme;

    // -- HUD 층(HudLevel) -- //
    // hudLevelFilter 가 null 이 아니면 그 층 파츠만 그린다 · 표는 프레임마다 prepareHudLevels 가 채운다
    public org.figuramc.figura.model.HudLevel hudLevelFilter;
    public final Map<FiguraModelPart, Integer> hudLevelMasks = new java.util.IdentityHashMap<>(); // 파츠 → 그 파츠 · 자손이 쓰는 층(비트)
    public final Map<FiguraModelPart, org.figuramc.figura.model.HudLevel> hudLevelOf = new java.util.IdentityHashMap<>(); // 파츠 → 실제 층

    /** HUD 부모 파츠마다 실제 층을 계산해 두고, 이번 프레임에 쓰이는 층(비트)을 돌려준다 — 보이는 파츠만 */
    public int prepareHudLevels() {
        hudLevelMasks.clear();
        hudLevelOf.clear();
        List<FiguraModelPart> parts = separatedParts.get(ParentType.Hud);
        if (parts == null || root == null || !root.customization.visible)
            return 0;
        int all = 0;
        for (FiguraModelPart part : parts) {
            org.figuramc.figura.model.HudLevel inherited = part.parent == null ? org.figuramc.figura.model.HudLevel.BOTTOM : part.parent.getEffectiveHudLevel();
            all |= collectHudLevels(part, inherited);
        }
        return all;
    }

    private int collectHudLevels(FiguraModelPart part, org.figuramc.figura.model.HudLevel inherited) {
        if (!part.customization.visible)
            return 0;
        org.figuramc.figura.model.HudLevel level = part.hudLevel != null ? part.hudLevel : inherited;
        hudLevelOf.put(part, level);
        int mask = 1 << level.ordinal();
        for (FiguraModelPart child : part.children)
            mask |= collectHudLevels(child, level);
        hudLevelMasks.put(part, mask);
        return mask;
    }
    public final HashMap<ParentType, ConcurrentLinkedQueue<PivotTransform>> pivotCustomizations = new HashMap<>(ParentType.values().length);

    // -- 숨은 피벗 -- //
    // 숨으면 바닐라 그리기도 끄는 피벗 — 손 아이템만(갑옷 · 겉날개 · 앵무새는 지금 그대로)
    private static final java.util.EnumSet<ParentType> HIDE_CANCELS_VANILLA = java.util.EnumSet.of(ParentType.LeftItemPivot, ParentType.RightItemPivot);
    public final Map<FiguraModelPart, Long> hiddenPivotMasks = new java.util.IdentityHashMap<>(); // 파츠 → 그 파츠 · 자손의 위 피벗(비트) · 없으면 안 넣는다
    public long hiddenPivots; // 이번 패스에서 숨어 건너뛴 위 피벗(비트) — 패스마다 setupRenderer 가 지운다
    public long culledPivots; // 이번 패스에서 자동 컬링으로 건너뛴 위 피벗(비트) — 스위치와 상관없이 바닐라 손 아이템을 끈다 (T4)

    public static long pivotBit(ParentType type) {
        return 1L << type.ordinal();
    }

    /** 이번 패스에서 그 피벗이 숨어 있었나 — 큐가 비었을 때 «없다» 와 «숨었다» 를 가른다 */
    public boolean isPivotHidden(ParentType type) {
        return (hiddenPivots & pivotBit(type)) != 0;
    }

    public boolean isPivotCulled(ParentType type) {
        return (culledPivots & pivotBit(type)) != 0;
    }

    // 피벗 변환 + 그 피벗 파츠의 발광색(ARGB · 0 = 없음) — 피벗에 붙는 바닐라 갑옷 · 아이템이 같은 색으로 빛난다
    public record PivotTransform(FiguraMat4 pos, FiguraMat3 normal, int glowColor) {}

    // 부위 파츠(머리 · 몸 · 팔 · 다리) 발광색 — 모델 렌더에서 채우고, 그 뒤 도는 바닐라 갑옷 · 아이템 레이어가 읽는다(피벗이 없어도)
    public final HashMap<ParentType, Integer> vanillaPartGlow = new HashMap<>();

    /** 주어진 부위 중 하나라도 발광 중이면 그 색(ARGB) · 없으면 0 */
    public int findVanillaPartGlow(ParentType... types) {
        for (ParentType type : types) {
            Integer color = vanillaPartGlow.get(type);
            if (color != null)
                return color;
        }
        return 0;
    }
    protected final List<FiguraTextureSet> textureSets = new ArrayList<>();

    public int textureSetCount() {
        return textureSets.size();
    }

    public final HashMap<String, FiguraTexture> textures = new HashMap<>();
    public final HashMap<String, FiguraTexture> customTextures = new HashMap<>();
    protected static int shouldRenderPivots;
    public boolean allowMatrixUpdate = false;
    public boolean allowHiddenTransforms = true;
    public boolean interceptRendersIntoFigura = true;
    public boolean allowPivotParts = true;
    public boolean updateLight = false;
    public boolean displayWorldCull = false; // Avatar.worldRender — 디스플레이 CEM 이면 WORLD 파츠를 Lua 가 안 정해도 자동 컬링
    public boolean doIrisEmissiveFix = false;
    public boolean offsetRenderLayers = false;
    public boolean ignoreVanillaVisibility = false;
    public FiguraModelPart itemToRender;

    public FiguraRenderer(Avatar avatar) {
        this.avatar = avatar;

        // textures

        CompoundTag nbt = avatar.nbt.getCompoundOrEmpty("textures");
        CompoundTag src = nbt.getCompoundOrEmpty("src");

        // src files
        for (String key : src.keySet()) {
            Optional<byte[]> maybeBytes = src.getByteArray(key);
            if (maybeBytes.isPresent() && maybeBytes.get().length > 0) {
                textures.put(key, new FiguraTexture(avatar, key, maybeBytes.get()));
            } else {
                ListTag size = src.getListOrEmpty(key);
                textures.put(key, new FiguraTexture(avatar, key, size.getIntOr(0, 0), size.getIntOr(1, 0)));
            }
        }

        // data files
        ListTag texturesList = nbt.getListOrEmpty("data");
        for (Tag t : texturesList) {
            CompoundTag tag = (CompoundTag) t;
            textureSets.add(new FiguraTextureSet(
                    getTextureName(tag),
                    textures.get(tag.getStringOr("d", "")),
                    textures.get(tag.getStringOr("e", "")),
                    textures.get(tag.getStringOr("s", "")),
                    textures.get(tag.getStringOr("n", ""))
            ));
        }

        avatar.hasTexture = !texturesList.isEmpty();
    }

    private String getTextureName(CompoundTag tag) {
        String s = tag.getStringOr("d", "");
        if (!s.isEmpty()) return s;
        s = tag.getStringOr("e", "");
        if (!s.isEmpty()) return s.substring(0, s.length() - 2);
        s = tag.getStringOr("s", "");
        if (!s.isEmpty()) return s.substring(0, s.length() - 2);
        s = tag.getStringOr("n", "");
        if (!s.isEmpty()) return s.substring(0, s.length() - 2);
        return "";
    }

    public FiguraTexture getTexture(String name) {
        FiguraTexture texture = customTextures.get(name);
        if (texture != null)
            return texture;

        for (Map.Entry<String, FiguraTexture> entry : textures.entrySet()) {
            if (entry.getKey().equals(name))
                return entry.getValue();
        }

        return null;
    }

    public abstract int render();
    public abstract int getComplexity();
    public abstract int renderSpecialParts();
    public abstract void updateMatrices();

    protected void clean() {
        for (FiguraTextureSet set : textureSets)
            set.clean();
        for (FiguraTexture texture : customTextures.values())
            texture.unload();
    }

    public void invalidate() {
        this.dirty = true;
        if (!this.isRendering)
            clean();
    }

    // -- 아바타 컬링 (하네스 M79 구조개편 T3) -- //
    // 반경 = 모델 원점(발밑)에서 가장 먼 정점까지 · 쉬는 자세 · 처음 물을 때 한 번(구조가 바뀌면 다시)
    // 회전 · 애니 · 스크립트 크기는 따지지 않는다 — 그 몫은 CULL_AUTO_SCALE 여유와 renderer:setCullRadius 가 맡는다
    public static final double CULL_AUTO_SCALE = 2.0;
    public static final double CULL_MIN_RADIUS = 2.0; // 블록 — 바닐라가 히트박스 없는 엔티티에 쓰는 값과 같다
    private double modelRadius = -1;

    public double cullRadius() {
        if (modelRadius < 0)
            modelRadius = root == null ? 0 : farthestVertex(root) / 16.0;
        return Math.max(CULL_MIN_RADIUS, modelRadius * CULL_AUTO_SCALE);
    }

    // WORLD 파츠는 월드 좌표에 박히고 HUD 파츠는 화면에 그려진다 — 몸 둘레 반경에 넣지 않는다(넣으면 맵 소품 하나로 반경이 수백 블록이 된다)
    // ⚠ 반경은 sortParts 때 다시 잰다 — 부모 종류를 바꾸면(setParentType) 그 자리에서 다시 잰다
    private static double farthestVertex(FiguraModelPart part) {
        if (part.parentType == ParentType.World || part.parentType == ParentType.Hud)
            return 0;
        double max = 0;
        if (part.vertices != null)
            for (List<Vertex> list : part.vertices.values())
                for (Vertex v : list)
                    max = Math.max(max, Math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z));
        for (FiguraModelPart child : part.children)
            max = Math.max(max, farthestVertex(child));
        return max;
    }

    /** WORLD 파츠는 엔티티 자리와 상관없이 월드에 박힌다 — 엔티티를 컬링하면 같이 사라지므로 그런 아바타는 컬링하지 않는다 */
    public boolean hasWorldParts() {
        List<FiguraModelPart> list = separatedParts.get(ParentType.World);
        return list != null && !list.isEmpty();
    }

    /**
     * 지금 그릴 것이 있는 WORLD 파츠가 있나 — 숨겼거나 빈 WORLD 파츠는 화면에 아무것도 안 내니 컬링을 막을 까닭이 없다.
     * 그릴 것 = 보이는 자기 · 자손 가운데 면이 있는 큐브 · 메시나 렌더 태스크(글 · 아이템 · 블록 · 스프라이트 · 엔티티)
     * 머리 보임은 조상까지 본다(getVisible) · 엔티티마다 프레임마다 불리고 처음 찾은 것에서 멈춘다 · 숨긴 묶음은 안 내려간다
     * ⚠ 파츠 Lua(preRender 등)로만 WORLD 파츠를 켜거나 채우는 아바타는 컬링된 프레임에 그 Lua 가 안 돈다 — tick · WORLD_RENDER 에서 켠다(8.58)
     */
    public boolean hasVisibleWorldParts() {
        List<FiguraModelPart> list = separatedParts.get(ParentType.World);
        if (list == null)
            return false;
        for (FiguraModelPart part : list)
            if (part.getVisible() && drawsSomething(part))
                return true;
        return false;
    }

    private static boolean drawsSomething(FiguraModelPart part) {
        if (!part.renderTasks.isEmpty())
            return true;
        if (part.facesByTexture != null)
            for (int faces : part.facesByTexture)
                if (faces > 0)
                    return true;
        for (FiguraModelPart child : part.children)
            if (child.customization.visible && drawsSomething(child))
                return true;
        return false;
    }

    public void sortParts() {
        modelRadius = -1;
        separatedParts.clear();
        hiddenPivotMasks.clear();
        if (root != null)
            _sortParts(root);
    }

    // 나누기 + 숨은 피벗 표 — 모델 구조가 바뀔 때만 돈다(FiguraModelPart 의 부모 · 자식 바꾸기가 부른다)
    private long _sortParts(FiguraModelPart part) {
        if (part.parentType.isSeparate) {
            List<FiguraModelPart> list = separatedParts.computeIfAbsent(part.parentType, parentType -> new ArrayList<>());
            list.add(part);
        }

        long mask = HIDE_CANCELS_VANILLA.contains(part.parentType) ? pivotBit(part.parentType) : 0L;
        for (FiguraModelPart child : part.children)
            mask |= _sortParts(child);
        if (mask != 0L)
            hiddenPivotMasks.put(part, mask);
        return mask;
    }

    /**
     * Returns the matrix for an entity, used to transform from entity space to world space.
     * @param e The entity to get the matrix for.
     * @return A matrix which represents the transformation from entity space to part space.
     */
    public static FiguraMat4 entityToWorldMatrix(Entity e, float delta) {
        double yaw = e instanceof LivingEntity le ? Mth.lerp(delta, le.yBodyRotO, le.yBodyRot) : e.getViewYRot(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
        FiguraMat4 result = FiguraMat4.of();
        result.rotateX(180 - yaw);
        result.translate(e.getPosition(delta));
        return result;
    }

    public static double getYawOffsetRot(Entity e, float delta) {
        double yaw = e instanceof LivingEntity le ? Mth.lerp(delta, le.yBodyRotO, le.yBodyRot) : e.getViewYRot(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
        return 180 - yaw;
    }

    /**
     * Gets a matrix to transform from world space to view space, based on the
     * player's camera position and orientation.
     * This is legacy and should not be used to go from world to view as of 1.20.5 it does not depend on the rotation anymore
     * @return That matrix.
     */
    public static FiguraMat4 worldToViewMatrix() {
        Minecraft client = Minecraft.getInstance();
        Camera camera = client.gameRenderer.mainCamera();
        Quaternionf rot = new Quaternionf(camera.rotation());
        rot.x *= -1;
        rot.z *= -1;
        Matrix3f cameraMat3f = new Matrix3f().rotate(rot);
        FiguraMat4 result = FiguraMat4.of();
        FiguraMat3 cameraMat = FiguraMat3.of().set(cameraMat3f);
        result.multiply(cameraMat.augmented());
        result.scale(-1, 1, -1);
        return result;
    }

    /**
     * Gets a matrix to transform from world space to camera space, based on the
     * player's camera position
     * @return That matrix.
     */
    public static FiguraMat4 worldToCameraPosMatrix() {
        Minecraft client = Minecraft.getInstance();
        Camera camera = client.gameRenderer.mainCamera();
        FiguraMat4 result = FiguraMat4.of();
        Vec3 cameraPos = camera.position().scale(-1);
        result.translate(cameraPos.x, cameraPos.y, cameraPos.z);
        return result;
    }

    public void setupRenderer(PartFilterScheme currentFilterScheme, SubmitNodeCollector collector, PoseStack matrices, float tickDelta, int light, float alpha, int overlay, boolean translucent, boolean glowing, int outlineColor) {
        this.setupRenderer(currentFilterScheme, collector, tickDelta, light, alpha, overlay, translucent, glowing, outlineColor);
        this.setMatrices(matrices);
    }

    public void setupRenderer(PartFilterScheme currentFilterScheme, SubmitNodeCollector collector, PoseStack matrices, float tickDelta, int light, float alpha, int overlay, boolean translucent, boolean glowing, int outlineColor, double camX, double camY, double camZ) {
        this.setupRenderer(currentFilterScheme, collector, tickDelta, light, alpha, overlay, translucent, glowing, outlineColor);
        this.setMatrices(camX, camY, camZ, matrices);
    }

    public void setupRenderer(PartFilterScheme currentFilterScheme, FiguraVertexConsumerProvider bufferProvider, PoseStack matrices, float tickDelta, int light, float alpha, int overlay, boolean translucent, boolean glowing) {
        this.currentFilterScheme = currentFilterScheme;
        this.currentSubmitNodeCollector = null;
        this.currentVertexConsumerProvider = bufferProvider;
        this.outlineColor = 0;
        this.tickDelta = tickDelta;
        this.light = light;
        this.alpha = alpha;
        this.overlay = overlay;
        this.translucent = translucent;
        this.glowing = glowing;
        clearHiddenPivots();
        this.setMatrices(matrices);
    }

    private void setupRenderer(PartFilterScheme currentFilterScheme, SubmitNodeCollector collector, float tickDelta, int light, float alpha, int overlay, boolean translucent, boolean glowing, int outlineColor) {
        this.currentFilterScheme = currentFilterScheme;
        this.currentSubmitNodeCollector = collector;
        this.tickDelta = tickDelta;
        this.light = light;
        this.alpha = alpha;
        this.overlay = overlay;
        this.translucent = translucent;
        this.glowing = glowing;
        this.outlineColor = outlineColor;
        clearHiddenPivots();
    }

    // ⚠ 뿌리부터 걷는 패스에서만 지운다 — 망토 · 겉날개 · 머리 같은 나뉜 패스가 아이템 레이어보다 먼저 돌아 표시를 지운다(1.21.8 2026-12-03 실측)
    private void clearHiddenPivots() {
        if (currentFilterScheme != null && !currentFilterScheme.parentType.isSeparate)
            this.hiddenPivots = this.culledPivots = 0L;
    }

    public void setMatrices(PoseStack matrices) {
        PoseStack.Pose pose = matrices.last();
        this.posMat.set(pose.pose());
        this.normalMat.set(pose.normal());
    }

    public void setMatrices(double camX, double camY, double camZ, PoseStack matrices) {
        PoseStack.Pose pose = matrices.last();

        // pos
        Matrix4d posMat = new Matrix4d(pose.pose());
        posMat.translate(-camX, -camY, -camZ);
        posMat.scale(-1, -1, 1);
        this.posMat.set(posMat);

        // normal
        Matrix3f normalMat = new Matrix3f(pose.normal());
        normalMat.scale(-1, -1, 1);
        this.normalMat.set(normalMat);
    }
}
