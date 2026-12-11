package org.figuramc.figura.model.rendering.nodeRenderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.figuramc.figura.model.rendering.ImmediateFiguraRenderer;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class FiguraFeatureRenderer extends RenderTypeFeatureRenderer<FiguraSubmission> {
    public static final FeatureRendererType<FiguraSubmission> TYPE = FiguraSubmission.TYPE;

    @Override
    protected void buildGroup(@NonNull FeatureFrameContext context, List<FiguraSubmission> submits) {
        for (FiguraSubmission submit : submits) {
            drawBuffered(submit.primaryBuffers());
            drawBuffered(submit.secondaryBuffers());
            drawBuffered(submit.outlineBuffers());

            for (FiguraSubmission.QueuedRenderTask qt : submit.renderTasks()) {
                qt.task().render(qt.poseStack(), this::getVertexBuilder, qt.light(), qt.overlay());
            }

            for (FiguraSubmission.QueuedPivotBox qb : submit.pivotBoxes()) {
                VertexConsumer vc = this.getVertexBuilder(RenderTypes.LINES);

                ImmediateFiguraRenderer.renderLineBox(qb.pose(), vc,
                        qb.x1(), qb.y1(), qb.z1(), qb.x2(), qb.y2(), qb.z2(),
                        qb.r(), qb.g(), qb.b(), qb.a());
            }
        }
    }

    private void drawBuffered(Map<RenderType, List<Consumer<VertexConsumer>>> buffers) {
        for (Map.Entry<RenderType, List<Consumer<VertexConsumer>>> entry : buffers.entrySet()) {
            VertexConsumer vc = this.getVertexBuilder(entry.getKey());

            // ⚠ 셰이더 켬 엔드 포탈 — 블록 ID 는 정점을 쓰는 동안만 켠다(켜 둔 채 두면 뒤 파츠 · 엔티티도 포탈로 칠해진다)
            //   26.4 Figura 는 정점을 그릴 때 쓴다 · Iris 가 바닐라 제출마다 ID 를 기록 · 복원하는 장치는 Figura 제출엔 안 걸린다
            int portalId = org.figuramc.figura.model.rendering.texture.FiguraRenderTypes.isIrisPortal(entry.getKey())
                    ? org.figuramc.figura.compat.IrisPortal.portalId() : -1;
            int prevBlockEntity = portalId >= 0 ? org.figuramc.figura.compat.IrisPortal.swapBlockEntityId(portalId) : 0;
            try {
                for (Consumer<VertexConsumer> action : entry.getValue())
                    action.accept(vc);
            } finally {
                if (portalId >= 0)
                    org.figuramc.figura.compat.IrisPortal.swapBlockEntityId(prevBlockEntity);
            }
        }
    }
}
