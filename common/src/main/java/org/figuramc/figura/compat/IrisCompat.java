package org.figuramc.figura.compat;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.api.v0.IrisProgram;
import net.irisshaders.iris.pipeline.IrisPipelines;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.irisshaders.iris.vertices.ImmediateState;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.model.rendering.texture.FiguraRenderTypes;

public class IrisCompat {
    public static void assignPipelinesToIrisPrograms() {
        IrisApi.getInstance().assignPipeline(FiguraRenderTypes.FiguraRenderPipelines.FIGURA_SOLID, IrisProgram.ENTITIES);
        // 정하지 않으면 Iris 가 «Missing program … in override list» 를 내고 엉뚱한 프로그램으로 그린다(회색 반투명).
        // 텍스처 없는 꼭짓점 색 형식이라 BASIC(gbuffers_basic — 텍스처 없는 색 기하)
        IrisApi.getInstance().assignPipeline(FiguraRenderTypes.FiguraRenderPipelines.FIGURA_SOLID_COLOR, IrisProgram.BASIC);
        assignPortalPipeline();
    }

    // -- 셰이더 켬 엔드 포탈 -- //

    private static boolean portalBroken;
    private static Object2IntMap<BlockState> cachedIds;
    private static int cachedPortalId = -1;

    // 엔드 포탈 파이프라인의 Iris 짝(본 패스 BLOCK_ENTITY · 그림자 SHADOW_BLOCK)을 그대로 물려받는다
    // 26.4 — 엔드 포탈 파이프라인은 파라미터로 만든다(같은 값이면 같은 것) · 블록 엔드 포탈 = (게이트웨이 아님 · GUI 아님)
    private static void assignPortalPipeline() {
        try {
            IrisPipelines.copyPipeline(RenderPipelines.endPortal(new RenderPipelines.EndPortalParameters(false, false)),
                    FiguraRenderTypes.FiguraRenderPipelines.FIGURA_PORTAL);
        } catch (Throwable t) {
            portalBroken = true;
            FiguraMod.LOGGER.warn("Iris 내부 API 가 달라 셰이더 켬 엔드 포탈을 끈다(지금 모습 유지): {}", t.toString());
        }
    }

    /** 지금 그릴 엔드 포탈 블록 ID — 셰이더 켬 · 월드 그리기 중 · 팩이 엔드 포탈을 매핑할 때만 · 아니면 -1 */
    public static boolean isShadowPass() {
        return IrisApi.getInstance().isRenderingShadowPass();
    }

    public static int endPortalId() {
        if (portalBroken)
            return -1;
        try {
            if (!ImmediateState.isRenderingLevel || !IrisApi.getInstance().isShaderPackInUse())
                return -1;
            Object2IntMap<BlockState> ids = WorldRenderingSettings.INSTANCE.getBlockStateIds();
            if (ids == null)
                return -1;
            if (ids != cachedIds) {
                cachedIds = ids;
                cachedPortalId = ids.getOrDefault(Blocks.END_PORTAL.defaultBlockState(), -1);
            }
            return cachedPortalId;
        } catch (Throwable t) {
            portalBroken = true;
            FiguraMod.LOGGER.warn("Iris 내부 API 가 달라 셰이더 켬 엔드 포탈을 끈다(지금 모습 유지): {}", t.toString());
            return -1;
        }
    }

    /** 정점에 실릴 블록 엔티티 ID 를 바꾸고 이전 값을 돌려준다 */
    public static int swapBlockEntityId(int id) {
        int prev = CapturedRenderingState.INSTANCE.getCurrentRenderedBlockEntity();
        CapturedRenderingState.INSTANCE.setCurrentBlockEntity(id);
        return prev;
    }

    public static void copyPipeline(RenderPipeline base, RenderPipeline variant) {
        IrisPipelines.copyPipeline(base, variant);
    }
}

// ════ 설명 ════
// [셰이더 켬 엔드 포탈] 왜: 바닐라 엔드 포탈 파이프라인은 위치만 싣는데 Iris 는 그것을 블록 엔티티 프로그램(엔티티 꼴 기대)에 물려
//   셰이더 켬이면 검정 실루엣이 된다. Iris 자신도 진짜 엔드 포탈 블록은 그 파이프라인으로 안 그리고
//   entitySolid(end_portal.png) + 블록 엔티티 ID 로 다시 그린다(MixinTheEndPortalRenderer · 26.4 1.12.4 도 같음).
//   팩은 blockEntityId 가 엔드 포탈이면(BSL 252) 월드 좌표 별 무늬를 그린다. 그 길을 그대로 흉내 낸다.
// [copyPipeline] 왜: 공개 API assignPipeline(…, IrisProgram.BLOCK) 은 정점 꼴을 못 맞춰 지형 꼴 키로 떨어진다(1.21.8 Iris 1.9.6 javap).
//   엔드 포탈 파이프라인의 짝을 복사하면 본 패스 · 그림자 패스 키가 진짜 포탈과 똑같다.
// [ID 는 정점 쓰는 동안만] 왜: Iris 는 addVertex 순간 CapturedRenderingState 의 값을 정점에 쓴다(26.4 MixinBufferBuilder · 백엔드 무관).
//   켜 둔 채 두면 뒤에 그리는 것까지 포탈로 칠해진다. 26.4 Figura 는 정점을 그릴 때 쓰므로 FiguraFeatureRenderer 에서 켠다.
// [실패하면 -1] 왜: CapturedRenderingState · WorldRenderingSettings · ImmediateState · IrisPipelines 는 공개 API 가 아니다.
//   Iris 판이 바뀌어 없어지면 한 번 경고하고 지금 모습(바닐라 엔드 포탈)으로 돌아간다(1.12.4+mc26.4 다섯 다 있음 확인).
