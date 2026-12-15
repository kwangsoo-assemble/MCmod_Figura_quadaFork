package org.figuramc.figura.lua.api.kinematics.solver;

/**
 * 두 자세 사이를 섞어 칸마다 숫자 셋(x · y · z)을 낸다 — 마인크래프트 · LuaJ 를 안 쓴다(게임 밖 시험이 그대로 컴파일한다).
 * 칸 하나 = 파츠 하나의 회전 · 자리 · 크기 중 하나. 성분 하나 = «값 표 이름 · 번호 · 곱 · 더함» 또는 상수.
 * 값 = (a + (b − a) · t) · 곱 + 더함. 지난번에 쓴 값과 eps 넘게 다른 성분이 있을 때만 «쓸 것» 으로 낸다.
 */
public final class PoseBuffer {

    /** 섞을 값을 주는 쪽 — field 는 newPose 때 정한 이름 번호, index 는 1 부터 */
    public interface Source {
        double get(int field, int index);
    }

    public static final int ROT = 0, POS = 1, SCALE = 2;

    private final int slots;
    private final int[] kind;
    /** 칸 · 성분마다 [field, index] — field < 0 이면 상수(mul 자리에 값) */
    private final int[] field, index;
    private final double[] mul, add, eps, last;
    private final boolean[] written;

    public PoseBuffer(int slots) {
        this.slots = slots;
        kind = new int[slots];
        field = new int[slots * 3];
        index = new int[slots * 3];
        mul = new double[slots * 3];
        add = new double[slots * 3];
        eps = new double[slots];
        last = new double[slots * 3];
        written = new boolean[slots];
    }

    public int size() {
        return slots;
    }

    public int kind(int slot) {
        return kind[slot];
    }

    public void setKind(int slot, int k, double epsilon) {
        kind[slot] = k;
        eps[slot] = epsilon;
    }

    /** axis 0 · 1 · 2 = x · y · z */
    public void setComponent(int slot, int axis, int f, int i, double m, double a) {
        int c = slot * 3 + axis;
        field[c] = f;
        index[c] = i;
        mul[c] = m;
        add[c] = a;
    }

    public void setConstant(int slot, int axis, double value) {
        setComponent(slot, axis, -1, 0, value, 0);
    }

    /** 다음 lerp 가 모든 칸을 다시 쓰게 한다(다시 로드 · 보간 끊김 뒤) */
    public void invalidate() {
        java.util.Arrays.fill(written, false);
    }

    /**
     * 칸 하나를 섞는다 — 써야 하면 true 와 함께 out[0..2] 를 채운다.
     */
    public boolean mix(int slot, Source a, Source b, double t, double[] out) {
        boolean change = !written[slot];
        double e = eps[slot];
        for (int axis = 0; axis < 3; axis++) {
            int c = slot * 3 + axis;
            double v;
            if (field[c] < 0) {
                v = mul[c];
            } else {
                double p = a.get(field[c], index[c]);
                v = (p + (b.get(field[c], index[c]) - p) * t) * mul[c] + add[c];
            }
            out[axis] = v;
            if (!change && Math.abs(v - last[c]) > e) change = true;
        }
        if (!change) return false;
        int c = slot * 3;
        last[c] = out[0];
        last[c + 1] = out[1];
        last[c + 2] = out[2];
        written[slot] = true;
        return true;
    }
}
