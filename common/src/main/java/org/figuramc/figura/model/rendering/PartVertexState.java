package org.figuramc.figura.model.rendering;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.figuramc.figura.math.matrix.FiguraMat3;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.math.vector.FiguraVec4;
import org.figuramc.figura.model.PartCustomization;

import java.util.List;

/**
 * 정점 쓰기가 쥐는 파츠 값 사본 — 행렬 셋 · 색 둘 · 알파 (0.1.6.40 · 하네스 M96 O5).
 *
 * 정점 쓰기는 대기열 람다라 순회가 끝난 뒤(바닐라 prepare 단계)에 돈다. 변환 스택의 칸은 다시 쓰므로
 * (PartCustomizationStack) 람다가 칸을 쥐면 나중 파츠의 값으로 그려진다 → 파츠마다 한 번 값만 떠 둔다.
 * ⚠ 이 사본은 풀에서 다시 쓰지 않는다 — 제출이 언제 끝나는지 여기서 모른다.
 */
public final class PartVertexState {

    private final double p11, p12, p13, p14, p21, p22, p23, p24, p31, p32, p33, p34, p41, p42, p43, p44;
    private final double n11, n12, n13, n21, n22, n23, n31, n32, n33;
    private final double u11, u12, u13, u21, u22, u23;
    private final float r, g, b, r2, g2, b2, alpha;

    public PartVertexState(PartCustomization c) {
        FiguraMat4 p = c.positionMatrix;
        p11 = p.v11; p12 = p.v12; p13 = p.v13; p14 = p.v14;
        p21 = p.v21; p22 = p.v22; p23 = p.v23; p24 = p.v24;
        p31 = p.v31; p32 = p.v32; p33 = p.v33; p34 = p.v34;
        p41 = p.v41; p42 = p.v42; p43 = p.v43; p44 = p.v44;
        FiguraMat3 n = c.normalMatrix;
        n11 = n.v11; n12 = n.v12; n13 = n.v13;
        n21 = n.v21; n22 = n.v22; n23 = n.v23;
        n31 = n.v31; n32 = n.v32; n33 = n.v33;
        FiguraMat3 u = c.uvMatrix;
        u11 = u.v11; u12 = u.v12; u13 = u.v13;
        u21 = u.v21; u22 = u.v22; u23 = u.v23;
        r = (float) c.color.x; g = (float) c.color.y; b = (float) c.color.z;
        r2 = (float) c.color2.x; g2 = (float) c.color2.y; b2 = (float) c.color2.z;
        alpha = c.alpha;
    }

    /**
     * 정점 count 개를 쓴다 — 셈 차례는 옛 FiguraVec 길과 같다(비트까지 같음 · double 그대로).
     * offset 은 겹친 층 띄우기(Iris 보정) — 0 이면 띄울 것이 없어 건너뛴다.
     */
    public void write(VertexConsumer out, List<Vertex> vertices, int count, boolean primary, double texWidth, double texHeight,
                      float offset, int overlay, int light, float lineWidth) {
        float cr = primary ? r : r2, cg = primary ? g : g2, cb = primary ? b : b2;
        for (int i = 0; i < count; i++) {
            Vertex v = vertices.get(i);

            double vx = v.x, vy = v.y, vz = v.z;
            double x = p11 * vx + p12 * vy + p13 * vz + p14;
            double y = p21 * vx + p22 * vy + p23 * vz + p24;
            double z = p31 * vx + p32 * vy + p33 * vz + p34;
            if (offset != 0) {
                FiguraVec4 pos = FiguraVec4.of(x, y, z, p41 * vx + p42 * vy + p43 * vz + p44);
                pos.add(pos.normalized().scale(offset));
                x = pos.x;
                y = pos.y;
                z = pos.z;
            }

            double nx = v.nx, ny = v.ny, nz = v.nz;
            double tu = v.u / texWidth, tv = v.v / texHeight;

            out.addVertex((float) x, (float) y, (float) z)
                    .setColor(cr, cg, cb, alpha)
                    .setUv((float) (u11 * tu + u12 * tv + u13), (float) (u21 * tu + u22 * tv + u23))
                    .setOverlay(overlay)
                    .setLight(light)
                    .setLineWidth(lineWidth)
                    .setNormal((float) (n11 * nx + n12 * ny + n13 * nz), (float) (n21 * nx + n22 * ny + n23 * nz), (float) (n31 * nx + n32 * ny + n33 * nz));
        }
    }
}
