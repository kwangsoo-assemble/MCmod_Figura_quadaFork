package org.figuramc.figura.utils;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.figuramc.figura.model.FiguraVertexConsumerProvider;
import org.figuramc.figura.model.rendering.nodeRenderer.FiguraSubmission;

import net.minecraft.client.renderer.SubmitNodeCollection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class FiguraSubmitUtils {
    // 바닐라 submitCustomGeometry 와 같은 규칙으로 단계를 나눈다 — 섞기 있는 렌더 타입 → translucentCustomGeometry · 없는 것 → solid · 바깥선 → outline.
    // ⚠ 한 단계에 몰아 넣지 마라 — OIT 를 켜면 바닐라가 반투명 단계를 모두 oitTranslucent 로 묶어 OIT 파이프라인으로 그린다.
    //   OIT 짝이 없는 타입(CUTOUT · SOLID · Figura 가 만든 BLURRY 등)이 거기 들어가면 «does not have OIT pipelines set up» 으로 게임이 멈춘다
    public static void submit(SubmitNodeCollector collector, FiguraSubmission submission) {
        if (submission == null) return;
        if (!(collector instanceof SubmitNodeStorage storage)) return;
        SubmitNodeCollection c = storage.order(0);
        boolean oit = c.translucentCustomGeometry == c.oitTranslucent;  // OIT 가 켜지면 바닐라가 같은 단계로 묶는다

        Map<RenderType, List<Consumer<VertexConsumer>>> solidPrimary = new HashMap<>(), solidSecondary = new HashMap<>();
        Map<RenderType, List<Consumer<VertexConsumer>>> blendPrimary = new HashMap<>(), blendSecondary = new HashMap<>();
        split(submission.primaryBuffers(), solidPrimary, blendPrimary, oit);
        split(submission.secondaryBuffers(), solidSecondary, blendSecondary, oit);

        List<FiguraSubmission.QueuedRenderTask> solidTasks = new ArrayList<>(), blendTasks = new ArrayList<>();
        for (FiguraSubmission.QueuedRenderTask qt : submission.renderTasks()) {
            RenderType type = qt.task().queuedRenderType();
            (type == null || translucentPhase(type, oit) ? blendTasks : solidTasks).add(qt);
        }

        // 고정 상자(디버그 선)는 solid — 선 파이프라인의 OIT 짝을 믿지 않는다
        if (!solidPrimary.isEmpty() || !solidSecondary.isEmpty() || !solidTasks.isEmpty() || !submission.pivotBoxes().isEmpty())
            c.solid.submit(new FiguraSubmission(solidPrimary, solidSecondary, solidTasks, submission.pivotBoxes(), Map.of()));
        if (!blendPrimary.isEmpty() || !blendSecondary.isEmpty() || !blendTasks.isEmpty())
            c.translucentCustomGeometry.submit(new FiguraSubmission(blendPrimary, blendSecondary, blendTasks, List.of(), Map.of()));
        // 바깥선 — outline 단계에 제출이 하나라도 있으면 바닐라가 바깥선 후처리를 스스로 켠다
        if (!submission.outlineBuffers().isEmpty())
            c.outline.submit(new FiguraSubmission(Map.of(), Map.of(), List.of(), List.of(), submission.outlineBuffers()));
    }

    private static void split(Map<RenderType, List<Consumer<VertexConsumer>>> from,
                              Map<RenderType, List<Consumer<VertexConsumer>>> solid,
                              Map<RenderType, List<Consumer<VertexConsumer>>> blend, boolean oit) {
        for (var entry : from.entrySet())
            (translucentPhase(entry.getKey(), oit) ? blend : solid).put(entry.getKey(), entry.getValue());
    }

    // 섞기 있고, OIT 가 켜졌으면 OIT 짝까지 있어야 반투명 단계 — 짝 없는 섞기 타입은 solid 로(정렬은 잃지만 멈추지 않는다)
    private static boolean translucentPhase(RenderType type, boolean oit) {
        return type.hasBlending() && (!oit || supportsOit(type));
    }

    // 26.4 — 렌더 타입은 «OIT 단계 → 파이프라인» 함수 하나를 든다(26.3 의 OitPipelineSet 칸이 없다).
    // ⚠ 짝 없는 타입(nonOitBuilder)은 단계를 넣으면 null 을 돌려준다 — null 을 «짝 있음» 으로 읽으면 OIT 를 켠 화면이 그 아바타를 보는 순간 튕긴다.
    // 단계를 무시하고 같은 파이프라인을 돌려주는 것도 짝이 없다.
    // 바닐라 dynamicPipeline · 우리 반짝임 함수는 단계마다 같은 객체를 돌려주므로 결과를 타입마다 한 번만 재 둔다
    private static final Map<RenderType, Boolean> SUPPORTS_OIT = new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean supportsOit(RenderType type) {
        return SUPPORTS_OIT.computeIfAbsent(type, t -> {
            try {
                var staged = t.state.pipelineProvider.apply(net.minecraft.client.renderer.oit.OitStage.ACCUMULATE);
                return staged != null && staged != t.state.pipelineProvider.apply(null);
            } catch (IllegalArgumentException e) {
                return false;  // 바닐라 finishDynamicPipeline — OIT 를 못 받는 변형에 단계를 넣으면 이렇게 막는다
            }
        });
    }

    public static void drawImmediate(FiguraVertexConsumerProvider provider, Map<RenderType, List<Consumer<VertexConsumer>>> buffers) {
        for (var entry : buffers.entrySet()) {
            VertexConsumer vc = provider.getBuffer(entry.getKey());

            for (var action : entry.getValue())
                action.accept(vc);
        }
    }
}
