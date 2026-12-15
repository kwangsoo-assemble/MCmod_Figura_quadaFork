package org.figuramc.figura.lua.api.kinematics.solver;

import java.util.Arrays;

/**
 * 문어 다리 풀이 — 하네스 legCrawl.lua 의 땅 표 · 호 · 부딪힘 · 각 풀이 · 붙은 다리(tickAnchored) ·
 * 옮기는 다리(tickTravel 의 붙일 자리 뒤) · 공중 · 촉수를 줄 단위로 옮겼다.
 * 마인크래프트 · LuaJ 를 안 쓴다(게임 밖 시험이 그대로 컴파일한다). 배열은 Lua 와 같은 1 부터 번호다.
 * Lua 와 값이 비트까지 같도록 셈 차례 · `%`(a − b·floor(a/b)) · `^`(Math.pow)를 그대로 둔다.
 */
public final class LegSolver {

    /** 가상 좌표(면 돌림 뒤)의 블록 읽기 — 맞은 자리, 안 맞으면 끝 자리를 out 에 */
    public interface Ground {
        void ray(double ax, double ay, double az, double bx, double by, double bz, boolean fluid, double[] out);
    }

    public static final class Pose {
        public final double[] yaw, a, c, s;

        Pose(int legs, int n) {
            yaw = new double[legs + 1];
            a = new double[n + 1];
            c = new double[n + 1];
            s = new double[n + 1];
            Arrays.fill(s, 1);
        }
    }

    static final double PI = Math.PI, TWO_PI = PI * 2, HALF_PI = PI / 2, DEG = 180 / Math.PI;

    // ── 설정(newLegs 때 한 번) ──
    public final int LEGS, SEGS;
    final double U, L, THICK, S_MIN, S_HARD, WALL, CELL;
    final double STEP_UP_PX, RAY_UP, RAY_DOWN, LIFT_CAP, S_PEEL, WALL_SLACK, TWO_LAY, LAY_MOVE, STAND_CURL_DEG, HANK_TIP_DEG, HANK_TIP_UP;
    final double PUSH_HOOK_LO, PUSH_HOOK_HI, PUSH_TURN, BX, BZ, slopeA, under, RF, EDGE, ER;
    final int PUSH_LAY;
    final double[] HX, HZ;
    final double[][] LUTS, CS, TL, RT;
    static final int LUT_N = 24, NA = 25;
    static final double DA = 0.05;
    final Ground groundSrc;

    // ── 다리 상태(Lua 표와 같은 자리 · 부르는 쪽이 그 다리 몫을 넣고 꺼낸다) ──
    public final double[] nx, ny, nz, pr, py, lay, planeX, planeZ, legW, tipC, hkA, hkB, hkC, midHX, midHZ, outR, lim, wnX, wnZ;
    public final int[] firstStuck, laying, eLast;
    public final boolean[] blocked, hasMid, onWall;
    public final Pose kp, km, kc;

    // ── 옮기는 · 공중 · 촉수 다리 상태 ──
    public final double[] tt, tTot, src, tgt, pt, clear, wait, sr, sy, t0r, t0y, liftK, airX, airY, airZ, airVX, airVY, airVZ, airT;
    public final int[] state;
    public final boolean[] hkOff, lowLift, fixPlane, tgtWall, fromWall;
    public boolean hkRe;
    public double dirX, dirZ, velX, velZ, homeR;
    final double LIFT, HANK_LIFT, SWING_CURL, PUSH_CURL, HANK_CURL, HANK_SWING_R, FOOT_P, LIFT_BLEND, SWING_LAG, HANK_LAG, FREE_LAG,
            PUSH_HOOK_SPAN, PUSH_HOOK_REAR, PUSH_HOOK, PUSH_HOOK_TIP_REAR, PUSH_HOOK_TIP,
            AIR_OUT, AIR_FLARE, AIR_DOWN, AIR_PULSE_T, AIR_PULSE, AIR_WAVE, AIR_TRAIL, AIR_K, AIR_LAND, AIR_DAMP, AIR_GRAV;
    public final double[] outF;
    final double[] CURL, CURL_IN, CURL_OUT, curlNow, hkUse, rs, ff, hkT;
    static final double[] TENT_PHASE = {0, 0, 0, 0.6, 2.2, 3.9, 5.3};
    double hwA, hwB;

    // ── 부를 때마다 넣는 값(anim · midF · 몸) ──
    public boolean light, knee, pushOn, layOn, expOn, standing, near, moving, midOk, midLight, irr;
    public double sW, brS, tc, ts, sp0, sr0, sp1, sr1, midHy, midFx, midFz, midRx, midRz, fx, fz, rx, rz, hipY, zs, sWi;
    public int layN;
    public long tickN;

    // ── 셈한 수(명령 수 매기기) ──
    public int solves, groundCalls;

    // 임시
    final double[] gR, gY, qR, qY, NO_CURL, CD, SD, hit = new double[3];
    double wfx, wfz = 1, wrx = -1, wrz;
    double rA0, rBend, rS, rYaw, rPsi;

    // 땅 표
    public double baseY, hcacheY;
    long hcacheTick;
    static final int CAP = 4096;
    final long[] hk = new long[CAP], tk = new long[CAP];
    final double[] hv = new double[CAP], tv = new double[CAP];
    int hn, tn;

    public LegSolver(int legs, int segs, double u, double l, double thick, double sMin, double sHard, double wall, double cell,
                     double[][] hipPx, double[] cfg, double[][] curls, Ground ground) {
        LEGS = legs;
        SEGS = segs;
        U = u;
        L = l;
        THICK = thick;
        S_MIN = sMin;
        S_HARD = sHard;
        WALL = wall;
        CELL = cell;
        int c = 0;
        STEP_UP_PX = cfg[c++];
        RAY_UP = cfg[c++];
        RAY_DOWN = cfg[c++];
        LIFT_CAP = cfg[c++];
        double bodySlope = cfg[c++];
        S_PEEL = cfg[c++];
        WALL_SLACK = cfg[c++];
        TWO_LAY = cfg[c++];
        LAY_MOVE = cfg[c++];
        STAND_CURL_DEG = cfg[c++];
        HANK_TIP_DEG = cfg[c++];
        HANK_TIP_UP = cfg[c++];
        double sTilt = cfg[c++];
        PUSH_HOOK_LO = cfg[c++];
        PUSH_HOOK_HI = cfg[c++];
        PUSH_TURN = cfg[c++];
        PUSH_LAY = (int) cfg[c++];
        BX = cfg[c++] * U;
        BZ = cfg[c++] * U;
        LIFT = cfg[c++];
        HANK_LIFT = cfg[c++];
        SWING_CURL = cfg[c++];
        PUSH_CURL = cfg[c++];
        HANK_CURL = cfg[c++];
        HANK_SWING_R = cfg[c++];
        FOOT_P = cfg[c++];
        LIFT_BLEND = cfg[c++];
        SWING_LAG = cfg[c++];
        HANK_LAG = cfg[c++];
        FREE_LAG = cfg[c++];
        PUSH_HOOK_SPAN = cfg[c++];
        PUSH_HOOK_REAR = cfg[c++];
        PUSH_HOOK = cfg[c++];
        PUSH_HOOK_TIP_REAR = cfg[c++];
        PUSH_HOOK_TIP = cfg[c++];
        AIR_OUT = cfg[c++];
        AIR_FLARE = cfg[c++];
        AIR_DOWN = cfg[c++];
        AIR_PULSE_T = cfg[c++];
        AIR_PULSE = cfg[c++];
        AIR_WAVE = cfg[c++];
        AIR_TRAIL = cfg[c++];
        AIR_K = cfg[c++];
        AIR_LAND = cfg[c++];
        AIR_DAMP = cfg[c++];
        AIR_GRAV = cfg[c++];
        CURL = curls[0];
        CURL_IN = curls[1];
        CURL_OUT = curls[2];
        groundSrc = ground;
        slopeA = Math.atan(bodySlope);
        under = -(1.5 + 0.3) * U;
        RF = THICK + 0.025;
        EDGE = (THICK + 0.05) / CELL;
        ER = RF / CELL;
        HX = new double[LEGS + 1];
        HZ = new double[LEGS + 1];
        for (int i = 1; i <= LEGS; i++) {
            HX[i] = hipPx[i - 1][0] * U;
            HZ[i] = hipPx[i - 1][1] * U;
        }
        int nodes = LEGS * (SEGS + 1), n = LEGS * SEGS;
        nx = new double[nodes + 2];
        ny = new double[nodes + 2];
        nz = new double[nodes + 2];
        pr = new double[n + 1];
        py = new double[n + 1];
        lay = new double[19];
        planeX = new double[LEGS + 1];
        planeZ = new double[LEGS + 1];
        legW = new double[LEGS + 1];
        tipC = new double[LEGS + 1];
        hkA = new double[LEGS + 1];
        hkB = new double[LEGS + 1];
        hkC = new double[LEGS + 1];
        midHX = new double[LEGS + 1];
        midHZ = new double[LEGS + 1];
        outR = new double[LEGS + 1];
        outF = new double[LEGS + 1];
        tt = new double[LEGS + 1];
        tTot = new double[LEGS + 1];
        src = new double[19];
        tgt = new double[19];
        pt = new double[19];
        clear = new double[LEGS + 1];
        wait = new double[LEGS + 1];
        state = new int[LEGS + 1];
        sr = new double[n + 1];
        sy = new double[n + 1];
        t0r = new double[n + 1];
        t0y = new double[n + 1];
        liftK = new double[LEGS + 1];
        airX = new double[LEGS + 1];
        airY = new double[LEGS + 1];
        airZ = new double[LEGS + 1];
        airVX = new double[LEGS + 1];
        airVY = new double[LEGS + 1];
        airVZ = new double[LEGS + 1];
        airT = new double[LEGS + 1];
        hkOff = new boolean[LEGS + 1];
        lowLift = new boolean[LEGS + 1];
        fixPlane = new boolean[LEGS + 1];
        tgtWall = new boolean[LEGS + 1];
        fromWall = new boolean[LEGS + 1];
        curlNow = new double[SEGS + 2];
        hkUse = new double[Math.max(PUSH_LAY, 2) + 1];
        rs = new double[3 * SEGS + 1];
        ff = new double[2 * SEGS + 1];
        hkT = new double[2 * SEGS + 1];
        lim = new double[LEGS + 1];
        wnX = new double[LEGS + 1];
        wnZ = new double[LEGS + 1];
        firstStuck = new int[LEGS + 1];
        laying = new int[LEGS + 1];
        eLast = new int[LEGS + 1];
        blocked = new boolean[LEGS + 1];
        hasMid = new boolean[LEGS + 1];
        onWall = new boolean[LEGS + 1];
        kp = new Pose(LEGS, n);
        km = new Pose(LEGS, n);
        kc = new Pose(LEGS, n);
        gR = new double[SEGS + 2];
        gY = new double[SEGS + 2];
        qR = new double[SEGS + 2];
        qY = new double[SEGS + 2];
        NO_CURL = new double[SEGS + 2];
        CD = new double[SEGS + 2];
        SD = new double[SEGS + 2];
        // bendFor 표
        LUTS = new double[Math.max(SEGS, 4) + 1][];
        for (int m = 4; m <= (SEGS > 4 ? SEGS : 4); m++) {
            double[] T = new double[LUT_N + 1];
            for (int j = 0; j <= LUT_N; j++) {
                double r = 1 - Math.pow((double) j / LUT_N, 2) * 0.92;
                double a = 1e-4, b = 2 * PI / m * 0.999;
                for (int q = 0; q < 16; q++) {
                    double mid = (a + b) / 2;
                    if (Math.sin(m * mid * 0.5) / (m * Math.sin(mid * 0.5)) > r) a = mid;
                    else b = mid;
                }
                T[j] = (a + b) / 2;
            }
            LUTS[m] = T;
        }
        // S 자 표
        CS = new double[SEGS + 1][];
        TL = new double[SEGS + 1][];
        RT = new double[SEGS + 1][];
        for (int m = 1; m <= SEGS; m++) {
            double[] cc = new double[m + 1], w = new double[m + 1], t = new double[NA + 1];
            for (int k = 1; k <= m; k++) {
                cc[k] = Math.cos(TWO_PI * (k - 0.5) / m);
                w[k] = sTilt * ((k - 0.5) / m - 0.5);
            }
            for (int j = 1; j <= NA; j++) {
                double A = (j - 1) * DA, X = 0, Y = 0;
                for (int k = 1; k <= m; k++) {
                    X = X + Math.cos(w[k] + A * cc[k]);
                    Y = Y + Math.sin(w[k] + A * cc[k]);
                }
                t[j] = Math.sqrt(X * X + Y * Y) / m;
            }
            CS[m] = cc;
            TL[m] = w;
            RT[m] = t;
        }
        clearTables();
    }

    static double mod(double a, double b) {
        return a - b * Math.floor(a / b);
    }

    static double sq(double a) {
        return Math.pow(a, 2);
    }

    // ── 땅 읽기 ──

    void clearTables() {
        Arrays.fill(hk, Long.MIN_VALUE);
        Arrays.fill(tk, Long.MIN_VALUE);
        hn = tn = 0;
    }

    static int slot(long[] k, long key) {
        int i = (int) ((key * 0x9E3779B97F4A7C15L) >>> 52);
        while (k[i] != key && k[i] != Long.MIN_VALUE) i = (i + 1) & (CAP - 1);
        return i;
    }

    public double restY(double h) {
        return h + THICK + ((h - baseY > 0.25) ? STEP_UP_PX * U : 0);
    }

    /** 그 칸의 윗면 높이 · 바닥이 없으면 baseY − RAY_DOWN */
    public double ground(double x, double z) {
        groundCalls++;
        long ix = (long) Math.floor(x / CELL), iz = (long) Math.floor(z / CELL);
        long key = ix * 4194304 + iz;
        int i = slot(hk, key);
        if (hk[i] == key) return hv[i];
        double cx = (ix + 0.5) * CELL, cz = (iz + 0.5) * CELL;
        // ⚠ Lua 의 raycast:block 은 안 맞아도 끝 자리를 돌려준다 — 그 높이가 곧 baseY − RAY_DOWN 이다
        groundSrc.ray(cx, baseY + RAY_UP, cz, cx, baseY - RAY_DOWN, cz, true, hit);
        double h = hit[1];
        if (hn >= CAP / 2) {
            Arrays.fill(hk, Long.MIN_VALUE);
            hn = 0;
            i = slot(hk, key);
        }
        hk[i] = key;
        hv[i] = h;
        hn++;
        return h;
    }

    public void clearGround(long tick) {
        clearTables();
        hcacheTick = tick;
    }

    public void refreshGround(double y, long tick) {
        baseY = y;
        if (Math.abs(y - hcacheY) > 0.3 || tick - hcacheTick > 40) {
            clearTables();
            hcacheY = y;
            hcacheTick = tick;
        }
    }

    /** 팔 두께 둘레의 가장 높은 칸 */
    public double groundT(double x, double z) {
        groundCalls++;
        double u = x / CELL, v = z / CELL;
        double iu = Math.floor(u), iv = Math.floor(v);
        double fu = u - iu, fv = v - iv;
        int cx = fu < ER ? 0 : (fu > 1 - ER ? 2 : 1);
        int cz = fv < ER ? 0 : (fv > 1 - ER ? 2 : 1);
        long key = ((long) iu * 4194304 + (long) iv) * 9 + cx * 3 + cz;
        int i = slot(tk, key);
        if (tk[i] == key) return tv[i];
        double h = ground(x, z);
        double ox = cx == 0 ? -RF : (cx == 2 ? RF : 0);
        double oz = cz == 0 ? -RF : (cz == 2 ? RF : 0);
        if (ox != 0) {
            double g = ground(x + ox, z);
            if (g > h) h = g;
        }
        if (oz != 0) {
            double g = ground(x, z + oz);
            if (g > h) h = g;
            if (ox != 0) {
                g = ground(x + ox, z + oz);
                if (g > h) h = g;
            }
        }
        if (tn >= CAP / 2) {
            Arrays.fill(tk, Long.MIN_VALUE);
            tn = 0;
        }
        i = slot(tk, key);
        tk[i] = key;
        tv[i] = h;
        tn++;
        return h;
    }

    /** 붙일 자리를 높이가 다른 옆 칸에서 팔 두께만큼 떨어뜨린다 — out = x, z, 그 칸 높이 */
    public void clearSpot(double x, double z, double[] out) {
        double h = ground(x, z);
        double iu = Math.floor(x / CELL), iv = Math.floor(z / CELL);
        double fu = x / CELL - iu, fv = z / CELL - iv;
        if (fu < EDGE && Math.abs(ground(x - CELL, z) - h) > 0.05) fu = EDGE;
        else if (fu > 1 - EDGE && Math.abs(ground(x + CELL, z) - h) > 0.05) fu = 1 - EDGE;
        if (fv < EDGE && Math.abs(ground(x, z - CELL) - h) > 0.05) fv = EDGE;
        else if (fv > 1 - EDGE && Math.abs(ground(x, z + CELL) - h) > 0.05) fv = 1 - EDGE;
        out[0] = (iu + fu) * CELL;
        out[1] = (iv + fv) * CELL;
        out[2] = h;
    }

    // ── 팔의 모양 ──

    double bendFor(int m, double r) {
        if (r >= 1 || m < 2) return 0;
        if (m == 2) return 2 * Math.acos(r);
        if (m == 3) {
            double q = 0.75 * (1 - r);
            return 2 * Math.asin(q < 1 ? Math.sqrt(q) : 1);
        }
        double[] T = m < LUTS.length && LUTS[m] != null ? LUTS[m] : LUTS[4];
        double x = Math.sqrt((1 - r) / 0.92) * LUT_N;
        double j = Math.floor(x);
        if (j >= LUT_N) return T[LUT_N];
        int k = (int) j;
        return T[k] + (T[k + 1] - T[k]) * (x - j);
    }

    /** hasZr 가 거짓이면 Lua 의 zr = nil · false(몸통 피하기 없음) — 결과는 rA0 · rBend · rS */
    void arc(double hd, double cy, int m, double[] curl, boolean hasZr, double zr, boolean anchored) {
        double c = Math.sqrt(hd * hd + cy * cy);
        double r0 = c / (m * L);
        double s = r0;
        double bend = 0;
        if (r0 < 1) {
            s = 0.5 + 0.5 * r0;
            if (s < S_MIN) s = S_MIN;
            bend = bendFor(m, r0 / s);
        } else if (s > S_HARD) {
            s = S_HARD;
        }
        if (!hasZr) {
            double seg = L * s;
            double a0 = Math.atan2(cy, hd) + (m - 1) * bend * 0.5 + curl[1];
            double ang = a0, rho = 0, y = 0;
            for (int k = 1; k <= m; k++) {
                rho = rho + seg * Math.cos(ang);
                y = y + seg * Math.sin(ang);
                gR[k] = rho;
                gY[k] = y;
                if (k < m) ang = ang - bend + curl[k + 1];
            }
            rA0 = a0;
            rBend = bend;
            rS = s;
            return;
        }
        irr = false;
        double th = Math.atan2(cy, hd), bend0 = bend, s0 = s;
        double a0 = 0;
        double q = Math.atan2(1.8 * U, zr);
        if (q < slopeA) q = slopeA;
        double zsv = zs;
        double aLim = -q + (zsv < 0 ? Math.atan2(zsv, 1) : 0);
        for (int pass = 1; pass <= 3; pass++) {
            bend = bend0;
            s = s0;
            a0 = th + (m - 1) * bend * 0.5 + curl[1];
            boolean two = false;
            if (m > 1 && a0 > aLim && th - curl[1] < aLim) {
                double nb = 2 * (aLim - curl[1] - th) / (m - 1);
                double k = nb > 1e-4 ? Math.sin(m * nb * 0.5) / Math.sin(nb * 0.5) : m;
                double ns = c / (L * k);
                if (!anchored || ns < 0.6) {
                    two = !anchored;
                } else if (ns <= S_HARD) {
                    a0 = aLim;
                    bend = nb;
                    s = ns;
                }
            }
            if (two) {
                irr = true;
                double s1 = s0 < 1 ? s0 : 1;
                double r1 = L * s1 * Math.cos(aLim), y1 = L * s1 * Math.sin(aLim);
                gR[1] = r1;
                gY[1] = y1;
                double hd2 = hd - r1, cy2 = cy - y1;
                int m2 = m - 1;
                if (m2 == 1) {
                    gR[2] = hd;
                    gY[2] = cy;
                } else {
                    double c2 = Math.sqrt(hd2 * hd2 + cy2 * cy2);
                    double q0 = c2 / (m2 * L);
                    double s2 = q0, b2 = 0;
                    if (q0 < 1) {
                        s2 = 0.5 + 0.5 * q0;
                        if (s2 < S_MIN) s2 = S_MIN;
                        b2 = bendFor(m2, q0 / s2);
                    } else if (s2 > S_HARD) {
                        s2 = S_HARD;
                    }
                    if (r1 < zr && b2 > 0) {
                        b2 = 0;
                        s2 = q0 > 0.4 ? q0 : 0.4;
                    }
                    for (int flip = 1; flip <= 2; flip++) {
                        double ang = Math.atan2(cy2, hd2) + (m2 - 1) * b2 * 0.5 + curl[2];
                        double rho = r1, y = y1, seg = L * s2;
                        boolean bad = false;
                        for (int k = 2; k <= m; k++) {
                            rho = rho + seg * Math.cos(ang);
                            y = y + seg * Math.sin(ang);
                            gR[k] = rho;
                            gY[k] = y;
                            if (rho < zr && y > under) bad = true;
                            if (k < m) ang = ang - b2 + curl[k + 1];
                        }
                        if (!bad || b2 <= 0) break;
                        b2 = -b2;
                    }
                }
                a0 = aLim;
            } else {
                double seg = L * s;
                double ang = a0, rho = 0, y = 0;
                for (int k = 1; k <= m; k++) {
                    rho = rho + seg * Math.cos(ang);
                    y = y + seg * Math.sin(ang);
                    gR[k] = rho;
                    gY[k] = y;
                    if (k < m) ang = ang - bend + curl[k + 1];
                }
            }
            if (curl == NO_CURL || pass == 3) break;
            boolean bad = false;
            for (int k = 2; k <= m; k++) {
                if (gR[k] < zr && gY[k] > under) {
                    bad = true;
                    break;
                }
            }
            if (!bad) break;
            for (int k = 1; k <= m; k++) curl[k] = pass == 2 ? 0 : curl[k] * 0.4;
        }
        if (anchored && sWi > 0 && m >= 3 && sCurve(hd, cy, m, aLim)) irr = true;
        rA0 = a0;
        rBend = bend;
        rS = s;
    }

    boolean sCurve(double hd, double cy, int m, double aTop) {
        double c = Math.sqrt(hd * hd + cy * cy);
        double R = c / (m * L * (0.92 + brS));
        double[] t = RT[m], cs = CS[m], tl = TL[m];
        if (R >= t[1] || c < 1e-4) return false;
        int j = 2;
        while (j < NA && t[j] > R) j++;
        double A = t[j] > R ? (NA - 1) * DA : (j - 2 + (t[j - 1] - R) / (t[j - 1] - t[j])) * DA;
        double th = Math.atan2(cy, hd);
        double X = 0, Y = 0, ph = 0;
        double tsv = 1;
        for (int it = 0; it < 4; it++) {
            X = 0;
            Y = 0;
            for (int k = 1; k <= m; k++) {
                double d = tl[k] * tsv + A * cs[k];
                CD[k] = Math.cos(d);
                SD[k] = Math.sin(d);
                X = X + CD[k];
                Y = Y + SD[k];
            }
            ph = th - Math.atan2(Y, X);
            boolean top = ph + tl[1] * tsv + A * cs[1] > aTop;
            boolean dip = ph + tl[m] * tsv + A * cs[m] > -0.12;
            if (!top && !dip) break;
            A = A * 0.6;
            if (dip) tsv = tsv * 0.5;
        }
        double seg = c / (L * Math.sqrt(X * X + Y * Y));
        double cp = Math.cos(ph) * seg * L, sp = Math.sin(ph) * seg * L;
        double w = sWi;
        double r = 0, y = 0;
        for (int k = 1; k <= m; k++) {
            r = r + cp * CD[k] - sp * SD[k];
            y = y + sp * CD[k] + cp * SD[k];
            gR[k] = gR[k] + (r - gR[k]) * w;
            gY[k] = gY[k] + (y - gY[k]) * w;
        }
        return true;
    }

    /** 이 다리 평면에서 엉덩이부터 몸통 옆벽 + 굵기까지 수평 거리 · 기울기는 zs 에 */
    double zone(int i, double ux, double uz, double bfx, double bfz, double brx, double brz) {
        double dxm = ux * brx + uz * brz, dzm = -(ux * bfx + uz * bfz);
        double z0 = dxm * sr0 - dzm * sp0;
        double z1 = dxm * sr1 - dzm * sp1;
        if (z1 < z0) z0 = z1;
        double cy = tc, sy = ts;
        double hxm = HX[i], hzm = HZ[i];
        double hx = hxm * cy - hzm * sy, hz = hxm * sy + hzm * cy;
        double dx = dxm * cy - dzm * sy, dz = dxm * sy + dzm * cy;
        double t = 99;
        if (dx > 1e-6) t = (BX - hx) / dx;
        else if (dx < -1e-6) t = (-BX - hx) / dx;
        if (dz > 1e-6) {
            double q = (BZ - hz) / dz;
            if (q < t) t = q;
        } else if (dz < -1e-6) {
            double q = (-BZ - hz) / dz;
            if (q < t) t = q;
        }
        zs = z0;
        return t;
    }

    void flipArc(double hd, double cy, int m, double w, boolean free) {
        double c = Math.sqrt(hd * hd + cy * cy);
        if (c < 1e-4) return;
        double ux = hd / c, uy = cy / c;
        for (int k = 1; k <= m - 1; k++) {
            double r = gR[k], y = gY[k];
            double t = r * ux + y * uy;
            double fr = 2 * t * ux - r, fy = 2 * t * uy - y;
            if (fr > hd && !free) fr = hd;
            gR[k] = r + (fr - r) * w;
            gY[k] = y + (fy - y) * w;
        }
        irr = true;
    }

    /** 벽에 붙은 다리의 다음 누울 자리 · 없으면 false · 자리는 hit[] 에 */
    boolean wallLay(int i, int n, boolean tip, double hx, double hz) {
        double mx = wnX[i], mz = wnZ[i];
        double ax = hx - nx[n], ay = hipY - ny[n], az = hz - nz[n];
        double k = ax * mx + az * mz;
        ax = ax - mx * k;
        az = az - mz * k;
        double d = Math.sqrt(ax * ax + ay * ay + az * az);
        if (d < L * 1.3) return false;
        double q = L * 0.95 / d;
        double qx = nx[n] + ax * q, qy = ny[n] + ay * q, qz = nz[n] + az * q;
        if (qy < baseY + 0.35) return false;
        if (!tip && (qx - nx[n]) * (nx[n] - nx[n + 1]) + (qy - ny[n]) * (ny[n] - ny[n + 1]) + (qz - nz[n]) * (nz[n] - nz[n + 1]) < 0) return false;
        // ⚠ Lua 는 여기서 벽면 뒤를 raycast:block 으로 보지만 그 함수는 안 맞아도 결과를 돌려줘 늘 통과한다 — 같은 동작으로 읽지 않는다
        hit[0] = qx;
        hit[1] = qy;
        hit[2] = qz;
        return true;
    }

    boolean pushHook(int i, int base, int b, double dx, double dz) {
        int sn = base + b, tip = base + SEGS, m = SEGS - PUSH_LAY;
        double vx = nx[sn + 1] - nx[sn], vz = nz[sn + 1] - nz[sn];
        double ang = Math.atan2(dx * vz - dz * vx, dx * vx + dz * vz);
        double c0 = hkC[i];
        double lo = c0 - PUSH_HOOK_LO / DEG, hi = c0 + PUSH_HOOK_HI / DEG;
        if (c0 < 0) {
            lo = c0 - PUSH_HOOK_HI / DEG;
            hi = c0 + PUSH_HOOK_LO / DEG;
        }
        double t = 0;
        boolean moved = false;
        if (ang < lo) t = lo - ang;
        else if (ang > hi) t = hi - ang;
        if (t != 0) {
            double lm = PUSH_TURN / DEG;
            if (t > lm) t = lm;
            else if (t < -lm) t = -lm;
            double c = Math.cos(t), s = Math.sin(t);
            moved = true;
            for (int n = sn + 1; n <= tip; n++) {
                double qx = nx[n] - nx[sn], qz = nz[n] - nz[sn];
                if (Math.abs(restY(groundT(nx[sn] + qx * c - qz * s, nz[sn] + qx * s + qz * c)) - ny[n]) > 0.02) moved = false;
            }
            if (moved) {
                for (int n = sn + 1; n <= tip; n++) {
                    double qx = nx[n] - nx[sn], qz = nz[n] - nz[sn];
                    nx[n] = nx[sn] + qx * c - qz * s;
                    nz[n] = nz[sn] + qx * s + qz * c;
                }
                ang = ang + t;
                vx = nx[sn + 1] - nx[sn];
                vz = nz[sn + 1] - nz[sn];
            }
        }
        double a2 = 0;
        if (sn + 2 <= tip) {
            double wx = nx[sn + 2] - nx[sn + 1], wz = nz[sn + 2] - nz[sn + 1];
            a2 = Math.atan2(vx * wz - vz * wx, vx * wx + vz * wz);
        }
        if (b == m) {
            hkA[i] = ang;
            hkB[i] = a2;
        } else {
            hkA[i] = 0;
            hkB[i] = ang;
        }
        return moved;
    }

    boolean collide(int i, double hx, double hz, double ux, double uz, int from, int to, int endN, double margin) {
        double th = THICK + margin;
        int base = (i - 1) * (SEGS + 1) + 1;
        int pb = (i - 1) * SEGS;
        boolean lifted = false;
        double wallY = baseY + WALL;
        double cap = LIFT_CAP;
        double rPrev = 0, yPrev = hipY;
        if (from > 1) {
            rPrev = pr[pb + from - 1];
            yPrev = hipY + py[pb + from - 1];
        }
        double hPrev = groundT(hx + ux * rPrev, hz + uz * rPrev);
        for (int j = from; j <= to; j++) {
            int n = pb + j;
            double rho = pr[n];
            double x = hx + ux * rho, z = hz + uz * rho;
            double h = groundT(x, z);
            if (h > wallY) {
                for (int k = 0; k < 8; k++) {
                    rho = rho - 0.25;
                    x = hx + ux * rho;
                    z = hz + uz * rho;
                    h = groundT(x, z);
                    if (h <= wallY || rho < 0.3) break;
                }
                pr[n] = rho;
                lifted = true;
                if (h > wallY) h = baseY;
            }
            double y = hipY + py[n];
            if (y < h + th) {
                y = h + th;
                lifted = true;
            }
            double hm = groundT(hx + ux * (rPrev + rho) * 0.5, hz + uz * (rPrev + rho) * 0.5);
            if (near && hm > wallY && rho > 0.3) {
                rho = rho - 0.2;
                x = hx + ux * rho;
                z = hz + uz * rho;
                h = groundT(x, z);
                if (h > wallY) h = baseY;
                if (y < h + th) y = h + th;
                pr[n] = rho;
                lifted = true;
                hm = groundT(hx + ux * (rPrev + rho) * 0.5, hz + uz * (rPrev + rho) * 0.5);
            }
            int q0 = 2, q1 = 2;
            if (!midLight && (hm != h || hm != hPrev)) {
                q0 = 1;
                q1 = 3;
            }
            double add = 0;
            for (int q = q0; q <= q1; q++) {
                double t = q * 0.25;
                double g = q == 2 ? hm : groundT(hx + ux * (rPrev + (rho - rPrev) * t), hz + uz * (rPrev + (rho - rPrev) * t));
                if (g <= wallY) {
                    double lack = g + th - (yPrev + (y - yPrev) * t);
                    if (lack > 0 && add < cap) {
                        double up = lack / t;
                        if (up > cap - add) up = cap - add;
                        y = y + up;
                        add = add + up;
                        lifted = true;
                    }
                }
            }
            py[n] = y - hipY;
            nx[base + j] = x;
            ny[base + j] = y;
            nz[base + j] = z;
            rPrev = rho;
            yPrev = y;
            hPrev = h;
        }
        if (endN > 0 && to >= from) {
            int n = base + to;
            double ax = nx[n], ay = ny[n], az = nz[n];
            double bx = nx[endN], by = ny[endN], bz = nz[endN];
            double hm = groundT((ax + bx) * 0.5, (az + bz) * 0.5);
            int q0 = 2, q1 = 2;
            if (!midLight && (hm != hPrev || hm != groundT(bx, bz))) {
                q0 = 1;
                q1 = 3;
            }
            double add = 0;
            for (int q = q0; q <= q1; q++) {
                double t = q * 0.25;
                double g = q == 2 ? hm : groundT(ax + (bx - ax) * t, az + (bz - az) * t);
                if (g <= wallY) {
                    double lack = g + th - (ay + (by - ay) * t);
                    if (lack > 0 && add < cap) {
                        double up = lack / (1 - t);
                        if (up > cap - add) up = cap - add;
                        ay = ay + up;
                        add = add + up;
                        lifted = true;
                    }
                }
            }
            ny[n] = ay;
            py[pb + to] = ay - hipY;
        }
        return lifted;
    }

    void spread(int i, double hx, double hz, double ux, double uz, int e, double tr, double ty) {
        int pb = (i - 1) * SEGS;
        int base = (i - 1) * (SEGS + 1) + 1;
        double need = L * 0.4, far = L * 1.85;
        for (int k = e - 1; k >= 1; k--) {
            int n = pb + k;
            double qr = pr[n] - tr, qy = py[n] - ty;
            double d = Math.sqrt(qr * qr + qy * qy);
            if (d < need || d > far) {
                if (d < 1e-4) {
                    qr = 0;
                    qy = 1;
                    d = 1;
                }
                double to = d < need ? need : far;
                pr[n] = tr + qr / d * to;
                py[n] = ty + qy / d * to;
                nx[base + k] = hx + ux * pr[n];
                ny[base + k] = hipY + py[n];
                nz[base + k] = hz + uz * pr[n];
            }
            tr = pr[n];
            ty = py[n];
        }
    }

    boolean drape(int i, double hx, double hz, double ux, double uz, int e, double hd, double cy) {
        int pb = (i - 1) * SEGS;
        double wallY = baseY + WALL;
        double cr = 0, cyy = 0, lackMax = 0;
        for (int q = 1; q <= 7; q++) {
            double t = q / 8.0;
            double r = hd * t;
            double g = groundT(hx + ux * r, hz + uz * r);
            if (g <= wallY) {
                double yy = g + THICK * 1.3 - hipY;
                double lack = yy - cy * t;
                if (lack > lackMax) {
                    cr = r;
                    cyy = yy;
                    lackMax = lack;
                }
            }
        }
        if (lackMax <= 0) return false;
        double a = Math.sqrt(cr * cr + cyy * cyy);
        double b = Math.sqrt(sq(hd - cr) + sq(cy - cyy));
        double total = a + b;
        for (int j = 1; j <= e - 1; j++) {
            double d = total * j / e;
            if (d <= a) {
                double k = d / a;
                pr[pb + j] = cr * k;
                py[pb + j] = cyy * k;
            } else {
                double k = (d - a) / b;
                pr[pb + j] = cr + (hd - cr) * k;
                py[pb + j] = cyy + (cy - cyy) * k;
            }
        }
        return total > e * L * 1.6;
    }

    // ── 회전 풀이 ──

    void planarFast(int i, int e, double ux, double uz, double a0, double bend, double s, double[] curl,
                    double lastR, double lastY, double endR, double endY, Pose out, Pose ref) {
        solves++;
        double[] oA = out.a, oC = out.c, oS = out.s, rA = ref.a;
        int sb = (i - 1) * SEGS;
        double yaw = Math.atan2(-(ux * wrx + uz * wrz), ux * wfx + uz * wfz);
        yaw = ref.yaw[i] + (mod(yaw - ref.yaw[i] + PI, TWO_PI) - PI);
        out.yaw[i] = yaw;
        double psi = -HALF_PI;
        if (e > 1) {
            int m = sb + 1;
            oA[m] = rA[m] + (mod(a0 + HALF_PI - rA[m] + PI, TWO_PI) - PI);
            oC[m] = 0;
            oS[m] = s;
            psi = a0;
            for (int k = 2; k <= e - 1; k++) {
                m = sb + k;
                double a = curl[k] - bend;
                oA[m] = rA[m] + (mod(a - rA[m] + PI, TWO_PI) - PI);
                oC[m] = 0;
                oS[m] = s;
                psi = psi + a;
            }
        }
        double dr = endR - lastR, dy = endY - lastY;
        double len = Math.sqrt(dr * dr + dy * dy);
        double psiE = len > 1e-6 ? Math.atan2(dy, dr) : psi;
        int m = sb + e;
        oA[m] = rA[m] + (mod(psiE - psi - rA[m] + PI, TWO_PI) - PI);
        oC[m] = 0;
        double st = len / L;
        oS[m] = st < 0.35 ? 0.35 : (st > 1.9 ? 1.9 : st);
        rYaw = yaw;
        rPsi = psiE;
    }

    void planarPos(int i, int e, double ux, double uz, Pose out, Pose ref) {
        solves++;
        double[] oA = out.a, oC = out.c, oS = out.s, rA = ref.a;
        int sb = (i - 1) * SEGS;
        double yaw = Math.atan2(-(ux * wrx + uz * wrz), ux * wfx + uz * wfz);
        yaw = ref.yaw[i] + (mod(yaw - ref.yaw[i] + PI, TWO_PI) - PI);
        out.yaw[i] = yaw;
        double lr = 0, ly = 0, psi0 = -HALF_PI;
        for (int k = 1; k <= e; k++) {
            double dr = qR[k] - lr, dy = qY[k] - ly;
            lr = qR[k];
            ly = qY[k];
            double len = Math.sqrt(dr * dr + dy * dy);
            double psi = len > 1e-6 ? Math.atan2(dy, dr) : psi0;
            int m = sb + k;
            oA[m] = rA[m] + (mod(psi - psi0 - rA[m] + PI, TWO_PI) - PI);
            oC[m] = 0;
            double st = len / L;
            oS[m] = st < 0.35 ? 0.35 : (st > 1.9 ? 1.9 : st);
            psi0 = psi;
        }
        rYaw = yaw;
        rPsi = psi0;
    }

    void lying(int i, int e, double yaw, double psiE, double ex, double ey, double ez, Pose out, Pose ref) {
        double[] oA = out.a, oC = out.c, oS = out.s, rA = ref.a, rC = ref.c;
        double A = psiE + HALF_PI;
        double cb = Math.cos(yaw), sn = Math.sin(yaw), cA = Math.cos(A), sA = Math.sin(A);
        double c11 = cb, c12 = sn * sA, c13 = sn * cA, c21 = 0, c22 = cA, c23 = -sA, c31 = -sn, c32 = cb * sA, c33 = cb * cA;
        int base = (i - 1) * (SEGS + 1) + 1;
        int sb = (i - 1) * SEGS;
        for (int k = e + 1; k <= SEGS; k++) {
            int n = base + k;
            double dx = nx[n] - ex, dy = ny[n] - ey, dz = nz[n] - ez;
            ex = nx[n];
            ey = ny[n];
            ez = nz[n];
            if (k == SEGS && tipC[i] != 0) {
                double t = tipC[i];
                double ct = Math.cos(t), st = Math.sin(t);
                double dx2 = dx * ct - dz * st;
                dz = dx * st + dz * ct;
                dx = dx2;
                dy = dy + Math.abs(t) * HANK_TIP_UP * L;
            }
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-5) {
                dx = 0;
                dy = -1e-5;
                dz = 0;
                len = 1e-5;
            }
            double mx = (dx * wrx + dz * wrz) / len, my = dy / len, mz = -(dx * wfx + dz * wfz) / len;
            double vx = c11 * mx + c21 * my + c31 * mz, vy = c12 * mx + c22 * my + c32 * mz, vz = c13 * mx + c23 * my + c33 * mz;
            int m = sb + k;
            double pa = rA[m], pc = rC[m];
            double a = Math.asin(vz > 1 ? -1 : (vz < -1 ? 1 : -vz));
            double c = (vx * vx + vy * vy > 1e-6) ? Math.atan2(vx, -vy) : pc;
            double da = mod(a - pa + PI, TWO_PI) - PI, dc = mod(c - pc + PI, TWO_PI) - PI;
            if (Math.abs(da) + Math.abs(dc) > HALF_PI) {
                double da2 = mod(TWO_PI - a - pa, TWO_PI) - PI, dc2 = mod(c - pc, TWO_PI) - PI;
                if (Math.abs(da2) + Math.abs(dc2) < Math.abs(da) + Math.abs(dc)) {
                    da = da2;
                    dc = dc2;
                }
            }
            a = pa + da;
            c = pc + dc;
            oA[m] = a;
            oC[m] = c;
            double st = len / L;
            oS[m] = st < 0.35 ? 0.35 : (st > 1.9 ? 1.9 : st);
            if (k < SEGS) {
                double ca = Math.cos(a), sa = Math.sin(a), cc = Math.cos(c), sc = Math.sin(c);
                double r12 = -ca * sc, r22 = ca * cc, r13 = sa * sc, r23 = -sa * cc;
                double n11 = c11 * cc + c12 * sc, n12 = c11 * r12 + c12 * r22 + c13 * sa, n13 = c11 * r13 + c12 * r23 + c13 * ca;
                double n21 = c21 * cc + c22 * sc, n22 = c21 * r12 + c22 * r22 + c23 * sa, n23 = c21 * r13 + c22 * r23 + c23 * ca;
                double n31 = c31 * cc + c32 * sc, n32 = c31 * r12 + c32 * r22 + c33 * sa, n33 = c31 * r13 + c32 * r23 + c33 * ca;
                c11 = n11;
                c12 = n12;
                c13 = n13;
                c21 = n21;
                c22 = n22;
                c23 = n23;
                c31 = n31;
                c32 = n32;
                c33 = n33;
            }
        }
    }

    // ── 붙은 다리 ──

    /** Lua tickAnchored — 0 = 안 풀었음 · 1 = 풀었음 · 3 = 풀었고 떨어진 마디 수가 바뀜 */
    public int anchored(int i, double hx, double hz, boolean hipMoved) {
        int base = (i - 1) * (SEGS + 1) + 1;
        int pb = (i - 1) * SEGS;
        double lw = legW[i];
        double w0 = light ? 0 : sW;
        if (w0 > lw + 0.2) w0 = lw + 0.2;
        boolean grow = w0 != lw;
        legW[i] = w0;
        sWi = w0;
        int b = firstStuck[i];
        if (knee || tipC[i] != 0) {
            double t = (knee && b < SEGS && !onWall[i]) ? (outR[i] >= 0 ? 1 : -1) * HANK_TIP_DEG / DEG * lim[i] : 0;
            double d = t - tipC[i];
            if (d != 0) {
                tipC[i] = (d < 0.02 && d > -0.02) ? t : tipC[i] + d * 0.25;
                grow = true;
            }
        }
        int sn = base + b;
        double dx = nx[sn] - hx, dy = ny[sn] - hipY, dz = nz[sn] - hz;
        boolean topo = false;
        int mode = laying[i];
        double lx0 = nx[sn - 1], ly0 = ny[sn - 1], lz0 = nz[sn - 1];
        if (mode == 0 && b < SEGS) {
            boolean peel = dx * dx + dy * dy + dz * dz > sq(b * L * (pushOn ? S_HARD : S_PEEL)) || dx * dx + dz * dz < 0.05;
            if (!peel && !onWall[i] && !pushOn) {
                double vx = nx[sn + 1] - nx[sn], vz = nz[sn + 1] - nz[sn];
                double dot = dx * vx + dz * vz;
                peel = dot < 0 || dot * dot < 0.25 * (dx * dx + dz * dz) * (vx * vx + vz * vz);
            }
            if (peel) {
                lx0 = nx[sn];
                ly0 = ny[sn];
                lz0 = nz[sn];
                b = b + 1;
                firstStuck[i] = b;
                laying[i] = 2;
                sn = base + b;
                dx = nx[sn] - hx;
                dy = ny[sn] - hipY;
                dz = nz[sn] - hz;
                mode = 2;
                topo = true;
            }
        }
        if (pushOn && mode == 0 && b < SEGS && !onWall[i] && pushHook(i, base, b, dx, dz)) grow = true;
        double hd = Math.sqrt(dx * dx + dz * dz);
        if (onWall[i]) {
            if (mode == 0 && b > 2 && (tickN + i) % 3 == 0 && dx * dx + dy * dy + dz * dz < sq(b * L * WALL_SLACK)) {
                if (wallLay(i, sn, b == SEGS, hx, hz)) {
                    double qx = hit[0], qy = hit[1], qz = hit[2];
                    if (sq(qx - hx) + sq(qy - hipY) + sq(qz - hz) < sq((b - 1) * L * 0.95)) {
                        laying[i] = 1;
                        mode = 1;
                        topo = true;
                        lay[i] = qx;
                        lay[i + 6] = qy;
                        lay[i + 12] = qz;
                        int n = base + b - 1;
                        double ux = planeX[i], uz = planeZ[i];
                        nx[n] = hx + ux * pr[pb + b - 1];
                        ny[n] = hipY + py[pb + b - 1];
                        nz[n] = hz + uz * pr[pb + b - 1];
                        lx0 = nx[n];
                        ly0 = ny[n];
                        lz0 = nz[n];
                    }
                }
            }
        } else if (mode == 0 && b > (layOn ? SEGS - layN : (expOn ? SEGS - 1 : 2))
                && hd > (standing ? L * 0.5 : (layOn ? L * TWO_LAY : (moving ? L * LAY_MOVE : L + 0.3)))) {
            double kx = -dx / hd, kz = -dz / hd;
            if (standing) {
                double a = (outR[i] >= 0 ? 1 : -1) * STAND_CURL_DEG / DEG;
                double k2 = kx * Math.cos(a) - kz * Math.sin(a);
                kz = kx * Math.sin(a) + kz * Math.cos(a);
                kx = k2;
            }
            double qx = nx[sn] + kx * L, qz = nz[sn] + kz * L;
            double h = ground(qx, qz);
            double rise = restY(h) - ny[sn];
            if (h < baseY + WALL && Math.abs(rise) < 0.4) {
                double run = Math.sqrt(L * L - rise * rise);
                double[] sp = spot;
                clearSpot(nx[sn] + kx * run, nz[sn] + kz * run, sp);
                qx = sp[0];
                qz = sp[1];
                double h2 = sp[2];
                double ex = qx - hx, ey = restY(h) - hipY, ez = qz - hz;
                double lx = qx - nx[sn], lz = qz - nz[sn];
                double seg2 = lx * lx + lz * lz + rise * rise;
                if (h2 == h && seg2 > sq(L * 0.75) && seg2 < sq(L * 1.1) && ex * ex + ey * ey + ez * ez < sq((b - 1) * L * 0.95)
                        && groundT(qx, qz) <= h + 0.02 && groundT((qx + nx[sn]) * 0.5, (qz + nz[sn]) * 0.5) <= h + 0.02) {
                    laying[i] = 1;
                    mode = 1;
                    topo = true;
                    lay[i] = qx;
                    lay[i + 6] = restY(h);
                    lay[i + 12] = qz;
                    int n = base + b - 1;
                    double ux = planeX[i], uz = planeZ[i];
                    nx[n] = hx + ux * pr[pb + b - 1];
                    ny[n] = hipY + py[pb + b - 1];
                    nz[n] = hz + uz * pr[pb + b - 1];
                    lx0 = nx[n];
                    ly0 = ny[n];
                    lz0 = nz[n];
                }
            }
        }
        int e = b;
        if (mode != 0) {
            e = b - 1;
            int n = base + e;
            double qx = 0, qy = 0, qz = 0;
            if (mode == 1) {
                qx = lay[i];
                qy = lay[i + 6];
                qz = lay[i + 12];
                double ex = qx - hx, ey = qy - hipY, ez = qz - hz;
                if (ex * ex + ey * ey + ez * ez > sq(e * L * 1.05)) {
                    laying[i] = 2;
                    mode = 2;
                }
            }
            if (mode == 2) {
                if (hd > 0.05) {
                    boolean z = !light;
                    double zr = z ? zone(i, dx / hd, dz / hd, fx, fz, rx, rz) : 0;
                    arc(hd, dy, b, NO_CURL, z, zr, true);
                } else {
                    arc(hd, dy, b, NO_CURL, false, 0, false);
                }
                if (onWall[i]) flipArc(hd, dy, b, 1, false);
                if (hd > 0.05) {
                    qx = hx + dx / hd * gR[e];
                    qy = hipY + gY[e];
                    qz = hz + dz / hd * gR[e];
                } else {
                    qx = hx + planeX[i] * gR[e];
                    qy = hipY + gY[e];
                    qz = hz + planeZ[i] * gR[e];
                }
            }
            qx = qx - nx[n];
            qy = qy - ny[n];
            qz = qz - nz[n];
            if (qx * qx + qy * qy + qz * qz < 0.0036) {
                nx[n] = nx[n] + qx;
                ny[n] = ny[n] + qy;
                nz[n] = nz[n] + qz;
                laying[i] = 0;
                if (mode == 1) firstStuck[i] = e;
            } else {
                double f = 0.3;
                nx[n] = nx[n] + qx * f;
                ny[n] = ny[n] + qy * f;
                nz[n] = nz[n] + qz * f;
                double h = groundT(nx[n], nz[n]);
                if (h <= baseY + WALL && ny[n] < restY(h)) ny[n] = restY(h);
            }
        }
        if (!hipMoved && !topo && mode == 0 && !grow) return 0;

        int en = base + e;
        double ex = nx[en], ey = ny[en], ez = nz[en];
        dx = ex - hx;
        dz = ez - hz;
        hd = Math.sqrt(dx * dx + dz * dz);
        if (hd > 0.05) {
            planeX[i] = dx / hd;
            planeZ[i] = dz / hd;
        }
        double ux = planeX[i], uz = planeZ[i];
        double cy = ey - hipY;
        if (hd < 0.2) blocked[i] = true;
        {
            boolean z = !light;
            double zr = z ? zone(i, ux, uz, fx, fz, rx, rz) : 0;
            arc(hd, cy, e, NO_CURL, z, zr, true);
        }
        double a0 = rA0, bend = rBend, s = rS;
        if (onWall[i]) flipArc(hd, cy, e, 1, false);
        boolean irr0 = irr;
        double lastR = 0, lastY = 0;
        boolean lifted = false;
        if (e > 1) {
            for (int j = 1; j <= e - 1; j++) {
                pr[pb + j] = gR[j];
                py[pb + j] = gY[j];
            }
            lastR = gR[e - 1];
            lastY = gY[e - 1];
            lifted = collide(i, hx, hz, ux, uz, 1, e - 1, en, 0);
            if (lifted) {
                for (int j = 1; j <= e - 1; j++) {
                    pr[pb + j] = gR[j];
                    py[pb + j] = gY[j];
                }
                if (drape(i, hx, hz, ux, uz, e, hd, cy)) blocked[i] = true;
                collide(i, hx, hz, ux, uz, 1, e - 1, en, 0);
                double len = 0, lr = 0, ly = 0;
                for (int j = 1; j <= e - 1; j++) {
                    int n = pb + j;
                    len = len + Math.sqrt(sq(pr[n] - lr) + sq(py[n] - ly));
                    lr = pr[n];
                    ly = py[n];
                }
                double last = Math.sqrt(sq(hd - lr) + sq(cy - ly));
                len = len + last;
                if (len > e * L * S_HARD * 1.05 || last > L * 1.8) blocked[i] = true;
                lr = 0;
                ly = 0;
                for (int j = 1; j <= e - 1; j++) {
                    int n = pb + j;
                    if (sq(pr[n] - lr) + sq(py[n] - ly) > sq(L * 1.8)) blocked[i] = true;
                    lr = pr[n];
                    ly = py[n];
                }
                spread(i, hx, hz, ux, uz, e, hd, cy);
            }
        }

        Pose ref = kp;
        if (midOk) {
            double mhx = midHX[i], mhz = midHZ[i], mhy = midHy;
            double mex = ex, mey = ey, mez = ez;
            if (e < b) {
                mex = (ex + lx0) * 0.5;
                mey = (ey + ly0) * 0.5;
                mez = (ez + lz0) * 0.5;
            }
            double mdx = mex - mhx, mdz = mez - mhz;
            double mhd = Math.sqrt(mdx * mdx + mdz * mdz);
            double mux = ux, muz = uz;
            if (mhd > 0.05) {
                mux = mdx / mhd;
                muz = mdz / mhd;
            }
            wfx = midFx;
            wfz = midFz;
            wrx = midRx;
            wrz = midRz;
            if (lifted) {
                for (int j = 1; j <= e - 1; j++) {
                    qR[j] = pr[pb + j];
                    qY[j] = py[pb + j];
                }
                qR[e] = mhd;
                qY[e] = mey - mhy;
                planarPos(i, e, mux, muz, km, kp);
            } else {
                boolean z = !light;
                double zr = z ? zone(i, mux, muz, midFx, midFz, midRx, midRz) : 0;
                arc(mhd, mey - mhy, e, NO_CURL, z, zr, true);
                double ma0 = rA0, mbend = rBend, ms = rS;
                if (onWall[i]) flipArc(mhd, mey - mhy, e, 1, false);
                if (irr) {
                    for (int j = 1; j <= e - 1; j++) {
                        qR[j] = gR[j];
                        qY[j] = gY[j];
                    }
                    qR[e] = mhd;
                    qY[e] = mey - mhy;
                    planarPos(i, e, mux, muz, km, kp);
                } else {
                    planarFast(i, e, mux, muz, ma0, mbend, ms, NO_CURL, e > 1 ? gR[e - 1] : 0, e > 1 ? gY[e - 1] : 0, mhd, mey - mhy, km, kp);
                }
            }
            if (e < SEGS) lying(i, e, rYaw, rPsi, mex, mey, mez, km, kp);
            hasMid[i] = true;
            ref = km;
        } else {
            hasMid[i] = false;
        }
        wfx = fx;
        wfz = fz;
        wrx = rx;
        wrz = rz;
        if (lifted || irr0) {
            for (int j = 1; j <= e - 1; j++) {
                qR[j] = pr[pb + j];
                qY[j] = py[pb + j];
            }
            qR[e] = hd;
            qY[e] = cy;
            planarPos(i, e, ux, uz, kc, ref);
        } else {
            planarFast(i, e, ux, uz, a0, bend, s, NO_CURL, lastR, lastY, hd, cy, kc, ref);
        }
        if (e < SEGS) lying(i, e, rYaw, rPsi, ex, ey, ez, kc, ref);
        boolean changed = e != eLast[i];
        eLast[i] = e;
        return changed ? 3 : 1;
    }

    // ── 옮기는 · 공중 · 촉수 다리 ──

    /** 마디 끝 자리를 틱마다 lag 만큼만 따라가게 하고(떼는 처음은 떼기 전 모양 t0 에서 w 로 섞는다) 같은 간격으로 다시 놓는다 */
    void soften(int i, double lag, double w, int lead) {
        int pb = (i - 1) * SEGS;
        for (int j = 1; j <= SEGS; j++) {
            double r = gR[j], y = gY[j];
            if (w < 1) {
                r = t0r[pb + j] + (r - t0r[pb + j]) * w;
                y = t0y[pb + j] + (y - t0y[pb + j]) * w;
            }
            double lg = (lead > 0 && j <= lead) ? 1 : lag;
            r = sr[pb + j] + (r - sr[pb + j]) * lg;
            y = sy[pb + j] + (y - sy[pb + j]) * lg;
            sr[pb + j] = r;
            sy[pb + j] = y;
            gR[j] = r;
            gY[j] = y;
        }
        double[] T = rs;
        double lr = 0, ly = 0, tot = 0;
        for (int j = 1; j <= SEGS; j++) {
            tot = tot + Math.sqrt(sq(gR[j] - lr) + sq(gY[j] - ly));
            T[j] = tot;
            T[j + SEGS] = gR[j];
            T[j + 2 * SEGS] = gY[j];
            lr = gR[j];
            ly = gY[j];
        }
        int q = 1;
        for (int j = 1; j <= SEGS - 1; j++) {
            double want = tot * j / SEGS;
            while (q < SEGS && T[q] < want) q++;
            double a0 = 0, r0 = 0, y0 = 0;
            if (q > 1) {
                a0 = T[q - 1];
                r0 = T[q - 1 + SEGS];
                y0 = T[q - 1 + 2 * SEGS];
            }
            double u = T[q] - a0 > 1e-9 ? (want - a0) / (T[q] - a0) : 0;
            gR[j] = r0 + (T[q + SEGS] - r0) * u;
            gY[j] = y0 + (T[q + 2 * SEGS] - y0) * u;
        }
        irr = true;
    }

    /** 끝에서 엉덩이 쪽으로 눕힐 수 있는 마디 수(want 까지) */
    int layFit(double dh, double dy, int want) {
        int n = 0;
        for (int q = 1; q <= want; q++) {
            double r = dh - q * L * 0.97;
            if (r < 0.3 || r * r + dy * dy > sq((SEGS - q) * L * 0.95)) break;
            n = q;
        }
        return n;
    }

    /** 내려딛는 동안 끝 마디들을 땅과 나란히 편다 */
    void flatFoot(double hd, double cy, double p, boolean hasZr, double zr, double fp) {
        int cnt = layFit(hd, cy, layN);
        if (cnt == 0) return;
        double[] A = ff;
        for (int j = 1; j <= SEGS; j++) {
            A[j] = gR[j];
            A[j + SEGS] = gY[j];
        }
        int m = SEGS - cnt;
        double r0 = hd - cnt * L * 0.97;
        arc(r0, cy, m, NO_CURL, hasZr, zr, false);
        gR[m] = r0;
        gY[m] = cy;
        for (int q = 1; q <= cnt; q++) {
            gR[m + q] = r0 + q * L * 0.97;
            gY[m + q] = cy;
        }
        double u = (p - fp) / (1 - fp) * 1.6;
        for (int j = 1; j <= SEGS - 1; j++) {
            double w = u - (j > m ? (j - m) * 0.2 : 0);
            if (w < 0) w = 0;
            else if (w > 1) w = 1;
            w = w * w * (3 - 2 * w);
            gR[j] = A[j] + (gR[j] - A[j]) * w;
            gY[j] = A[j + SEGS] + (gY[j] - A[j + SEGS]) * w;
        }
        gR[SEGS] = A[SEGS];
        gY[SEGS] = A[SEGS + SEGS];
        irr = true;
    }

    /** 밀기 걸음 갈고리가 딛을 자리(엉덩이 → px, pz)에서 바라는 두 각 — hwA · hwB */
    void hookWant(double px, double pz) {
        double d = Math.sqrt(px * px + pz * pz);
        if (d < 0.05) {
            hwA = 0;
            hwB = 0;
            return;
        }
        double s = (pz * dirX - px * dirZ >= 0) ? 1 : -1;
        double w = 1 + (px * dirX + pz * dirZ) / d / PUSH_HOOK_SPAN;
        if (w < 0) w = 0;
        else if (w > 1) w = 1;
        hwA = s * (PUSH_HOOK_REAR + (PUSH_HOOK - PUSH_HOOK_REAR) * w) / DEG;
        hwB = s * (PUSH_HOOK_TIP_REAR + (PUSH_HOOK_TIP - PUSH_HOOK_TIP_REAR) * w) / DEG;
    }

    /** 옮기는 동안 갈고리로 만 끝을 돌려 그린다 · 땅에 닿으면 그 다리는 갈고리를 끈다 */
    void hookAir(int i, double hx, double hz, double ux, double uz, Pose out, Pose ref) {
        int pb = (i - 1) * SEGS, base = (i - 1) * (SEGS + 1) + 1, m = SEGS - PUSH_LAY;
        double[] T = hkT;
        double mr = pr[pb + m], my = py[pb + m];
        double ex = hx + ux * mr, ey = hipY + my, ez = hz + uz * mr;
        double t = 0, lx = ex, lz = ez, lr = mr;
        for (int k = m + 1; k <= SEGS; k++) {
            t = t + hkUse[k - m];
            double dr = pr[pb + k] - lr;
            lr = pr[pb + k];
            double c = Math.cos(t), s = Math.sin(t);
            double qx = lx + (ux * c - uz * s) * dr, qz = lz + (ux * s + uz * c) * dr;
            double bottom = hipY + py[pb + k] - THICK + 0.02;
            if (bottom < groundT(qx, qz) || bottom < groundT((qx + lx) * 0.5, (qz + lz) * 0.5)) {
                hkOff[i] = true;
                hkA[i] = 0;
                hkB[i] = 0;
                for (int j = m + 1; j <= SEGS; j++) {
                    nx[base + j] = hx + ux * pr[pb + j];
                    ny[base + j] = hipY + py[pb + j];
                    nz[base + j] = hz + uz * pr[pb + j];
                }
                return;
            }
            lx = qx;
            lz = qz;
            T[k] = lx;
            T[k + SEGS] = lz;
        }
        for (int k = m + 1; k <= SEGS; k++) {
            nx[base + k] = T[k];
            ny[base + k] = hipY + py[pb + k];
            nz[base + k] = T[k + SEGS];
        }
        double qr = 0, qy = 0;
        if (m > 1) {
            qr = pr[pb + m - 1];
            qy = py[pb + m - 1];
        }
        lying(i, m, out.yaw[i], Math.atan2(my - qy, mr - qr), ex, ey, ez, out, ref);
    }

    /** 딛는 틱: 누운 끝을 발을 축으로 갈고리 각만큼 다시 만다 · 땅에 안 맞으면 갈고리를 푼다 */
    void hookDown(int i, double hx, double hz) {
        int base = (i - 1) * (SEGS + 1) + 1;
        int b = firstStuck[i], m = SEGS - PUSH_LAY;
        hookWant(nx[base + b] - hx, nz[base + b] - hz);
        hkC[i] = hwA;
        if (b >= SEGS) {
            hkA[i] = 0;
            hkB[i] = 0;
            return;
        }
        double[] T = hkT;
        double t = 0, lx = nx[base + b], lz = nz[base + b];
        for (int k = b + 1; k <= SEGS; k++) {
            int n = base + k;
            double wx = nx[n] - nx[n - 1], wz = nz[n] - nz[n - 1];
            t = t + (k == m + 1 ? hkA[i] : hkB[i]);
            double c = Math.cos(t), s = Math.sin(t);
            double qx = lx + wx * c - wz * s, qz = lz + wx * s + wz * c;
            if (Math.abs(restY(groundT(qx, qz)) - ny[n]) > 0.02 || groundT((qx + lx) * 0.5, (qz + lz) * 0.5) > ny[n] - THICK + 0.02) {
                hkA[i] = 0;
                hkB[i] = 0;
                return;
            }
            T[k] = qx;
            T[k + SEGS] = qz;
            lx = qx;
            lz = qz;
        }
        for (int k = b + 1; k <= SEGS; k++) {
            nx[base + k] = T[k];
            nz[base + k] = T[k + SEGS];
        }
    }

    /** 딛는 틱: 끝 마디들을 엉덩이 쪽으로 땅에 눕혀 붙인다(높이가 다른 칸이 나오면 거기서 멈춘다) */
    void footDown(int i, double hx, double hz) {
        int base = (i - 1) * (SEGS + 1) + 1, tip = base + SEGS;
        double dx = hx - nx[tip], dz = hz - nz[tip];
        double dh = Math.sqrt(dx * dx + dz * dz);
        if (dh < 0.3) return;
        dx = dx / dh;
        dz = dz / dh;
        double h0 = ground(nx[tip], nz[tip]);
        double y = restY(h0);
        int cnt = layFit(dh, y - hipY, layN);
        for (int q = 1; q <= cnt; q++) {
            double x = nx[tip] + dx * L * 0.97 * q, z = nz[tip] + dz * L * 0.97 * q;
            if (Math.abs(groundT(x, z) - h0) > 0.02) return;
            int n = tip - q;
            nx[n] = x;
            ny[n] = y;
            nz[n] = z;
            firstStuck[i] = SEGS - q;
        }
    }

    /** 땅에 붙지 않은 팔(옮기는 · 촉수 · 공중)의 마무리 — 부딪힘 · 딛기 · 각 풀이 · 갈고리 */
    boolean finishFree(int i, double hx, double hz, double a0, double bend, double s, double[] curl, boolean landing, boolean force, boolean mid, double margin) {
        int pb = (i - 1) * SEGS;
        boolean irr0 = irr;
        for (int j = 1; j <= SEGS; j++) {
            pr[pb + j] = gR[j];
            py[pb + j] = gY[j];
        }
        double ux = planeX[i], uz = planeZ[i];
        boolean lifted = collide(i, hx, hz, ux, uz, 1, SEGS, 0, margin);
        if (lifted) spread(i, hx, hz, ux, uz, SEGS, pr[pb + SEGS], py[pb + SEGS]);
        boolean landed = false;
        if (landing) {
            int n = pb + SEGS;
            double tr = (tgt[i] - hx) * ux + (tgt[i + 12] - hz) * uz;
            double ty = tgt[i + 6] - hipY;
            double dr = pr[n] - tr, dy = py[n] - ty;
            double qr = tr - pr[n - 1], qy = ty - py[n - 1];
            boolean reach = qr * qr + qy * qy < sq(L * 1.6);
            if (reach && dr * dr < 0.09 && dy < 0.07 && dy > -0.3) {
                pr[n] = tr;
                py[n] = ty;
                landed = true;
            } else if (force) {
                clearSpot(hx + ux * pr[n], hz + uz * pr[n], spot);
                double x = spot[0], z = spot[1], h = spot[2];
                if (h <= baseY + WALL && h > baseY - RAY_DOWN + 0.05) {
                    tgt[i] = x;
                    tgt[i + 6] = restY(h);
                    tgt[i + 12] = z;
                    tgtWall[i] = false;
                    pr[n] = (x - hx) * ux + (z - hz) * uz;
                    py[n] = restY(h) - hipY;
                    landed = true;
                }
            }
            if (landed) {
                int tip = (i - 1) * (SEGS + 1) + 1 + SEGS;
                nx[tip] = hx + ux * pr[n];
                ny[tip] = hipY + py[n];
                nz[tip] = hz + uz * pr[n];
                if (collide(i, hx, hz, ux, uz, 1, SEGS - 1, tip, 0.1)) {
                    drape(i, hx, hz, ux, uz, SEGS, pr[n], py[n]);
                    collide(i, hx, hz, ux, uz, 1, SEGS - 1, tip, 0.1);
                    lifted = true;
                }
                spread(i, hx, hz, ux, uz, SEGS, pr[n], py[n]);
            }
        }
        Pose out = kc, ref = hasMid[i] ? km : kp;
        if (mid) {
            out = km;
            ref = kp;
            wfx = midFx;
            wfz = midFz;
            wrx = midRx;
            wrz = midRz;
            hasMid[i] = true;
        } else {
            wfx = fx;
            wfz = fz;
            wrx = rx;
            wrz = rz;
        }
        if (lifted || landed || irr0) {
            for (int j = 1; j <= SEGS; j++) {
                qR[j] = pr[pb + j];
                qY[j] = py[pb + j];
            }
            planarPos(i, SEGS, ux, uz, out, ref);
        } else {
            planarFast(i, SEGS, ux, uz, a0, bend, s, curl, gR[SEGS - 1], gY[SEGS - 1], pr[pb + SEGS], py[pb + SEGS], out, ref);
        }
        if (hkUse[1] != 0 || hkUse[2] != 0) hookAir(i, hx, hz, ux, uz, out, ref);
        return landed;
    }

    /** 옮기는 팔의 자세 하나(진행 p) · mid 면 틱 중간 몸(midF · hipY 는 부르는 쪽이 바꿔 둔다) */
    boolean travelPose(int i, double hx, double hz, double p, boolean mid) {
        double ph = (p - 0.06) / 0.88;
        if (ph < 0) ph = 0;
        else if (ph > 1) ph = 1;
        double e = ph * ph * (3 - 2 * ph);
        double up = p / 0.3;
        if (up > 1) up = 1;
        up = up * up * (3 - 2 * up);
        double down = (p - 0.7) / 0.3;
        if (down < 0) down = 0;
        down = down * down * (3 - 2 * down);
        double tx = tgt[i], ty = tgt[i + 6], tz = tgt[i + 12];
        if (mid) {
            tx = (tx + pt[i]) * 0.5;
            ty = (ty + pt[i + 6]) * 0.5;
            tz = (tz + pt[i + 12]) * 0.5;
        }
        double sy = src[i + 6];
        double top = (sy > ty ? sy : ty) + clear[i];
        double by = sy + (top - sy) * up;
        by = by + (ty - by) * down;
        double bump = Math.sin(PI * p);
        double ex = src[i] + (tx - src[i]) * e - hx, ez = src[i + 12] + (tz - src[i + 12]) * e - hz;
        double ey = by + bump * LIFT * (lowLift[i] ? 0.25 : 1) * (knee ? HANK_LIFT : 1) * liftK[i];
        double hd = Math.sqrt(ex * ex + ez * ez);
        if (fixPlane[i]) {
            hd = ex * planeX[i] + ez * planeZ[i];
        } else if (hd > 0.05) {
            planeX[i] = ex / hd;
            planeZ[i] = ez / hd;
        }
        double cm = knee ? HANK_CURL : (pushOn ? PUSH_CURL : SWING_CURL);
        for (int k = 1; k <= SEGS; k++) {
            double cu = (p - CURL_IN[k]) * 4, cd = (CURL_OUT[k] - p) * 3.4;
            double amt = cu < cd ? cu : cd;
            if (amt < 0) amt = 0;
            else if (amt > 1) amt = 1;
            curlNow[k] = CURL[k] * amt * amt * (3 - 2 * amt) * cm;
        }
        boolean z = !light;
        double zr = 0;
        if (z) zr = mid ? zone(i, planeX[i], planeZ[i], midFx, midFz, midRx, midRz) : zone(i, planeX[i], planeZ[i], fx, fz, rx, rz);
        double hdA = pushOn ? hd : hd * (1 - 0.45 * bump);
        if (knee && !fixPlane[i]) hdA = hd < HANK_SWING_R ? hd + (HANK_SWING_R - hd) * bump : hd;
        double cy = ey - hipY;
        arc(hdA, cy, SEGS, curlNow, z, zr, false);
        double a0 = rA0, bend = rBend, s = rS;
        double fp = (knee || pushOn) ? 0.1 : FOOT_P;
        if (layOn && p > fp && !tgtWall[i] && !fixPlane[i]) flatFoot(hdA, cy, p, z, zr, fp);
        double fw = 0;
        if (tgtWall[i]) fw = (p - 0.5) / 0.3;
        else if (fromWall[i]) fw = 1 - p / 0.3;
        if (fw > 0) {
            if (fw > 1) fw = 1;
            flipArc(hdA, cy, SEGS, fw * fw * (3 - 2 * fw), true);
        }
        double rem = (1 - p) * tTot[i];
        double lag = rem >= 3 ? SWING_LAG : (rem <= 1 ? 1 : SWING_LAG + (1 - SWING_LAG) * (3 - rem) * 0.5);
        if (p < LIFT_BLEND || lag < 1) {
            double w = p / LIFT_BLEND;
            if (w > 1) w = 1;
            if (knee && lag < 1 && lag > HANK_LAG) lag = HANK_LAG + (lag - SWING_LAG) / (1 - SWING_LAG) * (1 - HANK_LAG);
            soften(i, lag, w * w * (3 - 2 * w), knee ? SEGS / 2 : 0);
        }
        return finishFree(i, hx, hz, a0, bend, s, curlNow, !mid && p >= 0.8, !mid && tt[i] >= tTot[i] + 3, mid, 0.2 * (1 - down));
    }

    /** tickTravel 의 붙일 자리를 정한 뒤 몫 — tt · tgt · pt 는 부르는 쪽(Lua 걸음 결정)이 이미 적었다 */
    public void travel(int i, double hx, double hz, boolean first) {
        if (first || mod(tt[i], 3) == 0) {
            double ax = src[i], az = src[i + 12], bx = tgt[i], bz = tgt[i + 12];
            double wallY = baseY + WALL, top = baseY - 9;
            double h = ground((ax + bx) * 0.5, (az + bz) * 0.5);
            if (h <= wallY) top = h;
            h = ground(ax * 0.75 + bx * 0.25, az * 0.75 + bz * 0.25);
            if (h > top && h <= wallY) top = h;
            h = ground(ax * 0.25 + bx * 0.75, az * 0.25 + bz * 0.75);
            if (h > top && h <= wallY) top = h;
            h = (src[i + 6] > tgt[i + 6] ? src[i + 6] : tgt[i + 6]) - THICK;
            clear[i] = top > h ? top - h + 0.15 : 0;
        }
        boolean hk = pushOn && !hkOff[i] && !tgtWall[i] && !fixPlane[i];
        double hk1 = hkA[i], hk2 = hkB[i];
        if (hk) {
            hookWant(tgt[i] - hx, tgt[i + 12] - hz);
            double m = PUSH_TURN / DEG;
            double wa = hwA - hk1, wb = hwB - hk2;
            hkA[i] = hk1 + (wa > m ? m : (wa < -m ? -m : wa));
            hkB[i] = hk2 + (wb > m ? m : (wb < -m ? -m : wb));
            hkUse[1] = (hk1 + hkA[i]) * 0.5;
            hkUse[2] = (hk2 + hkB[i]) * 0.5;
        }
        hasMid[i] = false;
        if ((midOk || !moving) && (!expOn || tt[i] <= 2 || tt[i] >= tTot[i] * 0.65)) {
            double p = (tt[i] - 0.5) / tTot[i];
            if (p > 1) p = 1;
            double hy0 = hipY;
            if (midOk) hipY = midHy;
            if (midOk) {
                travelPose(i, midHX[i], midHZ[i], p, true);
            } else {
                double f1 = midFx, f2 = midFz, f3 = midRx, f4 = midRz;
                midFx = fx;
                midFz = fz;
                midRx = rx;
                midRz = rz;
                travelPose(i, hx, hz, p, true);
                midFx = f1;
                midFz = f2;
                midRx = f3;
                midRz = f4;
            }
            hipY = hy0;
        }
        double p = tt[i] / tTot[i];
        if (p > 1) p = 1;
        hk = hk && !hkOff[i];
        if (hk) {
            hkUse[1] = hkA[i];
            hkUse[2] = hkB[i];
        } else {
            hkUse[1] = 0;
            hkUse[2] = 0;
        }
        boolean landed = travelPose(i, hx, hz, p, false);
        hkUse[1] = 0;
        hkUse[2] = 0;
        hk = hk && !hkOff[i];
        if (landed) {
            state[i] = 0;
            firstStuck[i] = SEGS;
            laying[i] = 0;
            wait[i] = 0;
            blocked[i] = false;
            onWall[i] = tgtWall[i];
            if (layOn && !onWall[i]) {
                if (hk) {
                    int tip = (i - 1) * (SEGS + 1) + 1 + SEGS, n = (i - 1) * SEGS + SEGS;
                    nx[tip] = hx + planeX[i] * pr[n];
                    ny[tip] = hipY + py[n];
                    nz[tip] = hz + planeZ[i] * pr[n];
                }
                footDown(i, hx, hz);
                if (hk) hookDown(i, hx, hz);
                else hkC[i] = 0;
                hkRe = hk && firstStuck[i] >= SEGS;
            }
        }
    }

    /** 슬렌더 걸음의 촉수(3 ~ 6) — 엉덩이 높이에 떠서 바깥 · 뒤로 뻗고 물결친다 */
    public void tentacle(int i, double hx, double hz) {
        double t = tickN * 0.16 + TENT_PHASE[i];
        double sway = Math.sin(t * 0.45) * 0.35;
        double bx = rx * outR[i] + fx * (outF[i] - 0.6), bz = rz * outR[i] + fz * (outF[i] - 0.6);
        double cs = Math.cos(sway), sn = Math.sin(sway);
        double ex = (bx * cs - bz * sn) * 1.1 - velX * 3, ez = (bx * sn + bz * cs) * 1.1 - velZ * 3;
        double hd = Math.sqrt(ex * ex + ez * ez);
        if (hd > 0.05) {
            double ux = planeX[i] + (ex / hd - planeX[i]) * 0.25, uz = planeZ[i] + (ez / hd - planeZ[i]) * 0.25;
            double ul = Math.sqrt(ux * ux + uz * uz);
            if (ul > 0.05) {
                planeX[i] = ux / ul;
                planeZ[i] = uz / ul;
            }
        }
        double r = tgt[i] + (hd - tgt[i]) * 0.25;
        double y = tgt[i + 6] + (-0.35 + 0.25 * Math.sin(t * 0.7) - tgt[i + 6]) * 0.25;
        tgt[i] = r;
        tgt[i + 6] = y;
        for (int k = 1; k <= SEGS; k++) curlNow[k] = 0.25 + 0.45 * Math.sin(t - k * 0.9);
        boolean z = !light;
        double zr = z ? zone(i, planeX[i], planeZ[i], fx, fz, rx, rz) : 0;
        arc(r, y, SEGS, curlNow, z, zr, false);
        double a0 = rA0, bend = rBend, s = rS;
        soften(i, FREE_LAG, 1, 0);
        hasMid[i] = false;
        finishFree(i, hx, hz, a0, bend, s, curlNow, false, false, false, 0.2);
    }

    /** 공중 팔 — 끝이 용수철 · 물 저항으로 쉬는 자리를 따라가고 착지가 가까우면 디딜 자리로 미리 뻗는다 */
    public void air(int i, double hx, double hz, double vy) {
        airT[i] = airT[i] + 1;
        double ox = rx * outR[i] + fx * outF[i], oz = rz * outR[i] + fz * outF[i];
        double fall = -vy;
        if (fall > 0.6) fall = 0.6;
        else if (fall < -0.45) fall = -0.45;
        double out = AIR_OUT + fall * AIR_FLARE, down = AIR_DOWN - fall * AIR_FLARE;
        double pu = mod(tickN / AIR_PULSE_T - i * 0.03, 1);
        pu = pu < 0.25 ? Math.sin(pu * 2 * PI) : Math.pow(1 - (pu - 0.25) / 0.75, 2);
        out = out * (1 - AIR_PULSE * pu);
        down = down + AIR_PULSE * 0.6 * pu;
        double t = tickN * AIR_WAVE + i * 1.7;
        double cw = Math.cos(t), sw = Math.sin(t);
        double gx = hx + ox * out + (rx * cw + fx * sw) * 0.12 - velX * AIR_TRAIL;
        double gy = hipY - down + sw * 0.1 - vy * AIR_TRAIL * 0.5;
        double gz = hz + oz * out + (rz * cw + fz * sw) * 0.12 - velZ * AIR_TRAIL;
        double k = AIR_K;
        if (vy < 0) {
            double px = hx + ox * homeR, pz = hz + oz * homeR;
            double h = ground(px, pz);
            if (h <= baseY + WALL && h > baseY - RAY_DOWN + 0.05) {
                double w = (AIR_LAND - (hipY - h)) / 0.8;
                if (w > 0) {
                    if (w > 1) w = 1;
                    gx = gx + (px - gx) * w;
                    gy = gy + (restY(h) - gy) * w;
                    gz = gz + (pz - gz) * w;
                    k = k + (0.35 - k) * w;
                }
            }
        }
        double d = AIR_DAMP;
        airVX[i] = airVX[i] * d + (gx - airX[i]) * k;
        airVY[i] = airVY[i] * d + (gy - airY[i]) * k - AIR_GRAV;
        airVZ[i] = airVZ[i] * d + (gz - airZ[i]) * k;
        double ax = airX[i] + airVX[i], ay = airY[i] + airVY[i], az = airZ[i] + airVZ[i];
        double dx = ax - hx, dy = ay - hipY, dz = az - hz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double maxD = SEGS * L * 0.96;
        if (len > maxD) {
            double q = maxD / len;
            dx = dx * q;
            dy = dy * q;
            dz = dz * q;
            ax = hx + dx;
            ay = hipY + dy;
            az = hz + dz;
            airVX[i] = airVX[i] * 0.5;
            airVY[i] = airVY[i] * 0.5;
            airVZ[i] = airVZ[i] * 0.5;
        }
        airX[i] = ax;
        airY[i] = ay;
        airZ[i] = az;
        double hd = Math.sqrt(dx * dx + dz * dz);
        if (hd > 0.05) {
            double ux = planeX[i] + (dx / hd - planeX[i]) * 0.4, uz = planeZ[i] + (dz / hd - planeZ[i]) * 0.4;
            double ul = Math.sqrt(ux * ux + uz * uz);
            if (ul > 0.05) {
                planeX[i] = ux / ul;
                planeZ[i] = uz / ul;
            }
        }
        for (int q = 1; q <= SEGS; q++) curlNow[q] = 0.03 * q + Math.sin(t * 1.6 - q * 0.9) * 0.08 * q / SEGS;
        arc(hd, dy, SEGS, curlNow, false, 0, false);
        double a0 = rA0, bend = rBend, s = rS;
        irr = false;
        soften(i, FREE_LAG, 1, 0);
        hasMid[i] = false;
        finishFree(i, hx, hz, a0, bend, s, curlNow, false, false, false, 0.2);
    }

    final double[] spot = new double[3];
}
