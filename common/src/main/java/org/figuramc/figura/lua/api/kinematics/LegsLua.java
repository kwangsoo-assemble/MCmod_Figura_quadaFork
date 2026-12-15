package org.figuramc.figura.lua.api.kinematics;

import org.figuramc.figura.lua.api.kinematics.solver.LegSolver;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

import java.util.Set;

/**
 * Lua 표 ↔ LegSolver — 다리 상태의 정본은 Lua 표다. 부를 때마다 그 다리 몫을 들여와 풀고 내보낸다.
 * LuaJ 만 쓴다(마인크래프트 없음) — 게임 밖 시험이 그대로 쓴다. 명령 수 매기기는 LegsAPI 몫.
 */
public final class LegsLua {

    static final String[] CFG_KEYS = {
            "STEP_UP_PX", "RAY_UP", "RAY_DOWN", "LIFT_CAP", "BODY_SLOPE", "S_PEEL", "WALL_SLACK", "TWO_LAY", "LAY_MOVE",
            "STAND_CURL_DEG", "HANK_TIP_DEG", "HANK_TIP_UP", "S_TILT", "PUSH_HOOK_LO", "PUSH_HOOK_HI", "PUSH_TURN", "PUSH_LAY",
            "BODY_X_PX", "BODY_Z_PX",
            "LIFT", "HANK_LIFT", "SWING_CURL", "PUSH_CURL", "HANK_CURL", "HANK_SWING_R", "FOOT_P", "LIFT_BLEND", "SWING_LAG", "HANK_LAG", "FREE_LAG",
            "PUSH_HOOK_SPAN", "PUSH_HOOK_REAR", "PUSH_HOOK", "PUSH_HOOK_TIP_REAR", "PUSH_HOOK_TIP",
            "AIR_OUT", "AIR_FLARE", "AIR_DOWN", "AIR_PULSE_T", "AIR_PULSE", "AIR_WAVE", "AIR_TRAIL", "AIR_K", "AIR_LAND", "AIR_DAMP", "AIR_GRAV"};
    static final Set<String> SETTING_KEYS = Set.of("legs", "segs", "segLen", "unit", "thick", "sMin", "sHard", "wall", "cell", "hips", "cfg",
            "curl", "curlIn", "curlOut");

    public final LegSolver S;
    final int LEGS, SEGS;

    // 묶은 Lua 표
    LuaTable nx, ny, nz, pr, py, firstStuck, laying, lay, planeX, planeZ, blocked, hasMid, eLast, lim, midHX, midHZ, anim, midF;
    LuaTable tt, tTot, src, tgt, clear, state, wait;
    LuaTable kp, km, kc;

    static final LuaValue
            K_LIGHT = LuaValue.valueOf("light"), K_SW = LuaValue.valueOf("sW"), K_KNEE = LuaValue.valueOf("knee"),
            K_PUSHON = LuaValue.valueOf("pushOn"), K_LAYON = LuaValue.valueOf("layOn"), K_LAY = LuaValue.valueOf("lay"),
            K_EXPON = LuaValue.valueOf("expOn"), K_STANDING = LuaValue.valueOf("standing"), K_NEAR = LuaValue.valueOf("near"),
            K_IRR = LuaValue.valueOf("irr"), K_BRS = LuaValue.valueOf("brS"), K_TC = LuaValue.valueOf("tc"), K_TS = LuaValue.valueOf("ts"),
            K_SP0 = LuaValue.valueOf("sp0"), K_SR0 = LuaValue.valueOf("sr0"), K_SP1 = LuaValue.valueOf("sp1"), K_SR1 = LuaValue.valueOf("sr1"),
            K_ZS = LuaValue.valueOf("zs"), K_SWI = LuaValue.valueOf("sWi"),
            K_LEGW = LuaValue.valueOf("legW"), K_TIPC = LuaValue.valueOf("tipC"), K_ONWALL = LuaValue.valueOf("onWall"),
            K_HKA = LuaValue.valueOf("hkA"), K_HKB = LuaValue.valueOf("hkB"), K_HKC = LuaValue.valueOf("hkC"),
            K_WNX = LuaValue.valueOf("wnX"), K_WNZ = LuaValue.valueOf("wnZ"),
            K_OK = LuaValue.valueOf("ok"), K_HY = LuaValue.valueOf("hy"), K_FX = LuaValue.valueOf("fx"), K_FZ = LuaValue.valueOf("fz"),
            K_RX = LuaValue.valueOf("rx"), K_RZ = LuaValue.valueOf("rz"),
            K_YAW = LuaValue.valueOf("yaw"), K_A = LuaValue.valueOf("a"), K_C = LuaValue.valueOf("c"), K_S = LuaValue.valueOf("s"),
            K_PT = LuaValue.valueOf("pt"), K_SR = LuaValue.valueOf("sr"), K_SY = LuaValue.valueOf("sy"), K_T0R = LuaValue.valueOf("t0r"),
            K_T0Y = LuaValue.valueOf("t0y"), K_HKOFF = LuaValue.valueOf("hkOff"), K_LOWLIFT = LuaValue.valueOf("lowLift"),
            K_LIFTK = LuaValue.valueOf("liftK"), K_FIXPLANE = LuaValue.valueOf("fixPlane"), K_TGTWALL = LuaValue.valueOf("tgtWall"),
            K_FROMWALL = LuaValue.valueOf("fromWall"), K_HKRE = LuaValue.valueOf("hkRe"), K_HOMER = LuaValue.valueOf("homeR"),
            K_AIR = LuaValue.valueOf("air"), K_AIRT = LuaValue.valueOf("airT"), K_X = LuaValue.valueOf("x"), K_Y = LuaValue.valueOf("y"),
            K_Z = LuaValue.valueOf("z"), K_VX = LuaValue.valueOf("vx"), K_VY = LuaValue.valueOf("vy"), K_VZ = LuaValue.valueOf("vz");

    public LegsLua(LuaTable settings, LegSolver.Ground ground) {
        for (LuaValue k = settings.next(LuaValue.NIL).arg1(); !k.isnil(); k = settings.next(k).arg1()) {
            if (!k.isstring() || !SETTING_KEYS.contains(k.tojstring()))
                throw new LuaError("newLegs: unknown setting " + k.tojstring());
        }
        int legs = settings.get("legs").checkint(), segs = settings.get("segs").checkint();
        // 누울 자리 표 lay 는 Lua 처럼 i · i + 6 · i + 12 칸을 쓴다 — 다리는 6 개까지
        if (legs < 1 || legs > 6 || segs < 2 || segs > 8) throw new LuaError("newLegs: legs 1 ~ 6 · segs 2 ~ 8");
        LuaTable hips = settings.get("hips").checktable();
        double[][] hipPx = new double[legs][2];
        for (int i = 0; i < legs; i++) {
            LuaTable h = hips.get(i + 1).checktable();
            hipPx[i][0] = h.get(1).checkdouble();
            hipPx[i][1] = h.get(2).checkdouble();
        }
        LuaTable cfgT = settings.get("cfg").checktable();
        double[] cfg = new double[CFG_KEYS.length];
        for (int c = 0; c < cfg.length; c++) {
            LuaValue v = cfgT.get(CFG_KEYS[c]);
            if (!v.isnumber()) throw new LuaError("newLegs: cfg." + CFG_KEYS[c] + " is not a number");
            cfg[c] = v.todouble();
        }
        double[][] curls = new double[3][segs + 2];
        String[] ck = {"curl", "curlIn", "curlOut"};
        for (int q = 0; q < 3; q++) {
            LuaTable t = settings.get(ck[q]).checktable();
            for (int k = 1; k <= segs; k++) curls[q][k] = t.get(k).checkdouble();
        }
        S = new LegSolver(legs, segs, settings.get("unit").checkdouble(), settings.get("segLen").checkdouble(),
                settings.get("thick").checkdouble(), settings.get("sMin").checkdouble(), settings.get("sHard").checkdouble(),
                settings.get("wall").checkdouble(), settings.get("cell").checkdouble(), hipPx, cfg, curls, ground);
        LEGS = legs;
        SEGS = segs;
        // Lua 와 같은 셈(outR · outF = hipR · hipF / |hip|)
        for (int i = 1; i <= legs; i++) {
            double r = hipPx[i - 1][0] * S_U(settings), f = -hipPx[i - 1][1] * S_U(settings);
            double len = Math.sqrt(r * r + f * f);
            S.outR[i] = r / len;
            S.outF[i] = f / len;
        }
    }

    static double S_U(LuaTable settings) {
        return settings.get("unit").checkdouble();
    }

    static LuaTable tbl(LuaTable t, String name) {
        LuaValue v = t.get(name);
        if (!v.istable()) throw new LuaError("legs:bind: missing table " + name);
        return (LuaTable) v;
    }

    static LuaTable tbl(LuaTable t, LuaValue name) {
        LuaValue v = t.rawget(name);
        if (!v.istable()) throw new LuaError("legs: missing table " + name.tojstring());
        return (LuaTable) v;
    }

    public void bind(LuaTable t) {
        nx = tbl(t, "nx");
        ny = tbl(t, "ny");
        nz = tbl(t, "nz");
        pr = tbl(t, "pr");
        py = tbl(t, "py");
        firstStuck = tbl(t, "firstStuck");
        laying = tbl(t, "laying");
        lay = tbl(t, "lay");
        planeX = tbl(t, "planeX");
        planeZ = tbl(t, "planeZ");
        blocked = tbl(t, "blocked");
        hasMid = tbl(t, "hasMid");
        eLast = tbl(t, "eLast");
        lim = tbl(t, "lim");
        midHX = tbl(t, "midHX");
        midHZ = tbl(t, "midHZ");
        anim = tbl(t, "anim");
        midF = tbl(t, "midF");
        tt = tbl(t, "tt");
        tTot = tbl(t, "tTot");
        src = tbl(t, "src");
        tgt = tbl(t, "tgt");
        clear = tbl(t, "clear");
        state = tbl(t, "state");
        wait = tbl(t, "wait");
    }

    public void begin(LuaTable KP, LuaTable KM, LuaTable KC, long tickN, boolean moving, double fx, double fz, double rx, double rz,
                      double dirX, double dirZ, double velX, double velZ) {
        if (anim == null) throw new LuaError("legs:begin before legs:bind");
        kp = KP;
        km = KM;
        kc = KC;
        S.tickN = tickN;
        S.moving = moving;
        S.fx = fx;
        S.fz = fz;
        S.rx = rx;
        S.rz = rz;
        S.dirX = dirX;
        S.dirZ = dirZ;
        S.velX = velX;
        S.velZ = velZ;
    }

    // ── 들여오기 · 내보내기 ──

    static double d(LuaTable t, int i) {
        return t.rawget(i).todouble();
    }

    static double d(LuaTable t, LuaValue k) {
        return t.rawget(k).todouble();
    }

    static boolean b(LuaTable t, LuaValue k) {
        return t.rawget(k).toboolean();
    }

    static boolean b(LuaTable t, int i) {
        return t.rawget(i).toboolean();
    }

    static LuaValue v(double x) {
        return LuaValue.valueOf(x);
    }

    void importK(LuaTable K, LegSolver.Pose P, int i) {
        LuaTable yaw = tbl(K, K_YAW), a = tbl(K, K_A), c = tbl(K, K_C), s = tbl(K, K_S);
        P.yaw[i] = d(yaw, i);
        int pb = (i - 1) * SEGS;
        for (int k = 1; k <= SEGS; k++) {
            int n = pb + k;
            P.a[n] = d(a, n);
            P.c[n] = d(c, n);
            P.s[n] = d(s, n);
        }
    }

    void exportK(LuaTable K, LegSolver.Pose P, int i) {
        LuaTable yaw = tbl(K, K_YAW), a = tbl(K, K_A), c = tbl(K, K_C), s = tbl(K, K_S);
        yaw.rawset(i, LuaValue.valueOf(P.yaw[i]));
        int pb = (i - 1) * SEGS;
        for (int k = 1; k <= SEGS; k++) {
            int n = pb + k;
            a.rawset(n, LuaValue.valueOf(P.a[n]));
            c.rawset(n, LuaValue.valueOf(P.c[n]));
            s.rawset(n, LuaValue.valueOf(P.s[n]));
        }
    }

    void importLeg(int i, double hipY) {
        LegSolver s = S;
        s.hipY = hipY;
        LuaTable A = anim;
        s.light = b(A, K_LIGHT);
        s.sW = d(A, K_SW);
        s.knee = b(A, K_KNEE);
        s.pushOn = b(A, K_PUSHON);
        s.layOn = b(A, K_LAYON);
        s.layN = (int) d(A, K_LAY);
        s.expOn = b(A, K_EXPON);
        s.standing = b(A, K_STANDING);
        s.near = b(A, K_NEAR);
        s.irr = b(A, K_IRR);
        s.brS = d(A, K_BRS);
        s.tc = d(A, K_TC);
        s.ts = d(A, K_TS);
        s.sp0 = d(A, K_SP0);
        s.sr0 = d(A, K_SR0);
        s.sp1 = d(A, K_SP1);
        s.sr1 = d(A, K_SR1);
        s.zs = d(A, K_ZS);
        s.sWi = d(A, K_SWI);
        s.legW[i] = d(tbl(A, K_LEGW), i);
        s.tipC[i] = d(tbl(A, K_TIPC), i);
        s.onWall[i] = tbl(A, K_ONWALL).rawget(i).toboolean();
        LuaTable hkA = tbl(A, K_HKA), hkB = tbl(A, K_HKB), hkC = tbl(A, K_HKC);
        s.hkA[i] = d(hkA, i);
        s.hkB[i] = d(hkB, i);
        s.hkC[i] = d(hkC, i);
        LuaValue wn = A.rawget(K_WNX);
        if (wn.istable()) {
            s.wnX[i] = d((LuaTable) wn, i);
            s.wnZ[i] = d(tbl(A, K_WNZ), i);
        }
        LuaTable M = midF;
        s.midOk = b(M, K_OK);
        s.midHy = d(M, K_HY);
        s.midFx = d(M, K_FX);
        s.midFz = d(M, K_FZ);
        s.midRx = d(M, K_RX);
        s.midRz = d(M, K_RZ);
        s.midLight = b(M, K_LIGHT);
        s.midHX[i] = d(midHX, i);
        s.midHZ[i] = d(midHZ, i);
        int base = (i - 1) * (SEGS + 1) + 1, pb = (i - 1) * SEGS;
        for (int k = 0; k <= SEGS; k++) {
            int n = base + k;
            s.nx[n] = d(nx, n);
            s.ny[n] = d(ny, n);
            s.nz[n] = d(nz, n);
        }
        for (int k = 1; k <= SEGS; k++) {
            s.pr[pb + k] = d(pr, pb + k);
            s.py[pb + k] = d(py, pb + k);
        }
        s.firstStuck[i] = (int) d(firstStuck, i);
        LuaValue ly = laying.rawget(i);
        s.laying[i] = ly.isnumber() ? ly.toint() : 0;
        s.lay[i] = d(lay, i);
        s.lay[i + 6] = d(lay, i + 6);
        s.lay[i + 12] = d(lay, i + 12);
        s.planeX[i] = d(planeX, i);
        s.planeZ[i] = d(planeZ, i);
        s.blocked[i] = blocked.rawget(i).toboolean();
        s.hasMid[i] = hasMid.rawget(i).toboolean();
        LuaValue el = eLast.rawget(i);
        s.eLast[i] = el.isnumber() ? el.toint() : -1;
        s.lim[i] = d(lim, i);
        importK(kp, s.kp, i);
        importK(km, s.km, i);
        importK(kc, s.kc, i);
    }

    void exportLeg(int i, int r) {
        LegSolver s = S;
        LuaTable A = anim;
        A.rawset(K_SWI, LuaValue.valueOf(s.sWi));
        A.rawset(K_IRR, LuaValue.valueOf(s.irr));
        A.rawset(K_ZS, LuaValue.valueOf(s.zs));
        tbl(A, K_LEGW).rawset(i, LuaValue.valueOf(s.legW[i]));
        tbl(A, K_TIPC).rawset(i, LuaValue.valueOf(s.tipC[i]));
        tbl(A, K_HKA).rawset(i, LuaValue.valueOf(s.hkA[i]));
        tbl(A, K_HKB).rawset(i, LuaValue.valueOf(s.hkB[i]));
        int base = (i - 1) * (SEGS + 1) + 1, pb = (i - 1) * SEGS;
        for (int k = 0; k <= SEGS; k++) {
            int n = base + k;
            nx.rawset(n, LuaValue.valueOf(s.nx[n]));
            ny.rawset(n, LuaValue.valueOf(s.ny[n]));
            nz.rawset(n, LuaValue.valueOf(s.nz[n]));
        }
        for (int k = 1; k <= SEGS; k++) {
            pr.rawset(pb + k, LuaValue.valueOf(s.pr[pb + k]));
            py.rawset(pb + k, LuaValue.valueOf(s.py[pb + k]));
        }
        firstStuck.rawset(i, LuaValue.valueOf(s.firstStuck[i]));
        laying.rawset(i, s.laying[i] == 0 ? LuaValue.FALSE : LuaValue.valueOf(s.laying[i]));
        lay.rawset(i, LuaValue.valueOf(s.lay[i]));
        lay.rawset(i + 6, LuaValue.valueOf(s.lay[i + 6]));
        lay.rawset(i + 12, LuaValue.valueOf(s.lay[i + 12]));
        planeX.rawset(i, LuaValue.valueOf(s.planeX[i]));
        planeZ.rawset(i, LuaValue.valueOf(s.planeZ[i]));
        if (s.blocked[i]) blocked.rawset(i, LuaValue.TRUE);
        if (r == 0) return;
        hasMid.rawset(i, LuaValue.valueOf(s.hasMid[i]));
        eLast.rawset(i, LuaValue.valueOf(s.eLast[i]));
        if (s.midOk) exportK(km, s.km, i);
        exportK(kc, s.kc, i);
    }


    // ── 옮기는 · 공중 · 촉수 다리의 들여오기 · 내보내기 ──

    public static final int TRAVEL = 1, AIR = 2, TENTACLE = 3;

    void importFree(int i) {
        LegSolver s = S;
        LuaTable A = anim;
        s.tt[i] = d(tt, i);
        s.tTot[i] = d(tTot, i);
        LuaTable pt = tbl(A, K_PT);
        for (int q = i; q <= i + 12; q += 6) {
            s.src[q] = d(src, q);
            s.tgt[q] = d(tgt, q);
            s.pt[q] = d(pt, q);
        }
        s.clear[i] = d(clear, i);
        s.state[i] = (int) d(state, i);
        s.wait[i] = d(wait, i);
        LuaTable sr = tbl(A, K_SR), sy = tbl(A, K_SY), t0r = tbl(A, K_T0R), t0y = tbl(A, K_T0Y);
        int pb = (i - 1) * SEGS;
        for (int k = pb + 1; k <= pb + SEGS; k++) {
            s.sr[k] = d(sr, k);
            s.sy[k] = d(sy, k);
            s.t0r[k] = d(t0r, k);
            s.t0y[k] = d(t0y, k);
        }
        s.hkOff[i] = b(tbl(A, K_HKOFF), i);
        s.lowLift[i] = b(tbl(A, K_LOWLIFT), i);
        LuaValue lk = tbl(A, K_LIFTK).rawget(i);
        s.liftK[i] = lk.isnumber() ? lk.todouble() : 1;
        s.fixPlane[i] = b(tbl(A, K_FIXPLANE), i);
        s.tgtWall[i] = b(tbl(A, K_TGTWALL), i);
        s.fromWall[i] = b(tbl(A, K_FROMWALL), i);
        s.hkRe = b(A, K_HKRE);
        s.homeR = d(A, K_HOMER);
        LuaTable air = tbl(A, K_AIR);
        s.airX[i] = d(tbl(air, K_X), i);
        s.airY[i] = d(tbl(air, K_Y), i);
        s.airZ[i] = d(tbl(air, K_Z), i);
        s.airVX[i] = d(tbl(air, K_VX), i);
        s.airVY[i] = d(tbl(air, K_VY), i);
        s.airVZ[i] = d(tbl(air, K_VZ), i);
        s.airT[i] = d(tbl(A, K_AIRT), i);
    }

    /** 그 몫이 바꿀 수 있는 칸만 쓴다(안 바뀌는 nil 칸을 값으로 바꾸지 않게) */
    void exportFree(int i, int kind) {
        LegSolver s = S;
        LuaTable A = anim;
        A.rawset(K_IRR, LuaValue.valueOf(s.irr));
        A.rawset(K_ZS, v(s.zs));
        int base = (i - 1) * (SEGS + 1) + 1, pb = (i - 1) * SEGS;
        for (int k = 0; k <= SEGS; k++) {
            int n = base + k;
            nx.rawset(n, v(s.nx[n]));
            ny.rawset(n, v(s.ny[n]));
            nz.rawset(n, v(s.nz[n]));
        }
        LuaTable sr = tbl(A, K_SR), sy = tbl(A, K_SY);
        for (int k = pb + 1; k <= pb + SEGS; k++) {
            pr.rawset(k, v(s.pr[k]));
            py.rawset(k, v(s.py[k]));
            sr.rawset(k, v(s.sr[k]));
            sy.rawset(k, v(s.sy[k]));
        }
        planeX.rawset(i, v(s.planeX[i]));
        planeZ.rawset(i, v(s.planeZ[i]));
        hasMid.rawset(i, LuaValue.valueOf(s.hasMid[i]));
        exportK(km, s.km, i);
        exportK(kc, s.kc, i);
        if (kind == TRAVEL) {
            tbl(A, K_HKA).rawset(i, v(s.hkA[i]));
            tbl(A, K_HKB).rawset(i, v(s.hkB[i]));
            tbl(A, K_HKC).rawset(i, v(s.hkC[i]));
            tbl(A, K_HKOFF).rawset(i, LuaValue.valueOf(s.hkOff[i]));
            for (int q = i; q <= i + 12; q += 6) tgt.rawset(q, v(s.tgt[q]));
            tbl(A, K_TGTWALL).rawset(i, LuaValue.valueOf(s.tgtWall[i]));
            clear.rawset(i, v(s.clear[i]));
            state.rawset(i, LuaValue.valueOf(s.state[i]));
            wait.rawset(i, v(s.wait[i]));
            firstStuck.rawset(i, LuaValue.valueOf(s.firstStuck[i]));
            laying.rawset(i, s.laying[i] == 0 ? LuaValue.FALSE : LuaValue.valueOf(s.laying[i]));
            blocked.rawset(i, LuaValue.valueOf(s.blocked[i]));
            tbl(A, K_ONWALL).rawset(i, LuaValue.valueOf(s.onWall[i]));
            A.rawset(K_HKRE, LuaValue.valueOf(s.hkRe));
        } else if (kind == TENTACLE) {
            tgt.rawset(i, v(s.tgt[i]));
            tgt.rawset(i + 6, v(s.tgt[i + 6]));
        } else {
            LuaTable air = tbl(A, K_AIR);
            tbl(air, K_X).rawset(i, v(s.airX[i]));
            tbl(air, K_Y).rawset(i, v(s.airY[i]));
            tbl(air, K_Z).rawset(i, v(s.airZ[i]));
            tbl(air, K_VX).rawset(i, v(s.airVX[i]));
            tbl(air, K_VY).rawset(i, v(s.airVY[i]));
            tbl(air, K_VZ).rawset(i, v(s.airVZ[i]));
            tbl(A, K_AIRT).rawset(i, v(s.airT[i]));
        }
    }

    void solveFree(int kind, int i, double hx, double hz, LuaValue x) {
        if (kind == TRAVEL) S.travel(i, hx, hz, x.toboolean());
        else if (kind == AIR) S.air(i, hx, hz, x.todouble());
        else S.tentacle(i, hx, hz);
    }

    /** tickTravel(붙일 자리 뒤) · tickAir · tickTentacle 하나 — x 는 travel 이면 first, air 면 vy */
    public void free(int kind, int i, double hx, double hz, LuaValue x, double hipY) {
        if (kp == null) throw new LuaError("legs: free leg before legs:begin");
        if (i < 1 || i > LEGS) throw new LuaError("legs: leg " + i);
        importLeg(i, hipY);
        importFree(i);
        solveFree(kind, i, hx, hz, x);
        exportFree(i, kind);
    }

    /** tickAnchored — 0 = 안 풀었음(false) · 1 = 풀었음 · 3 = 풀었고 떨어진 마디 수가 바뀜 */
    public int anchored(int i, double hx, double hz, boolean hipMoved, double hipY) {
        if (kp == null) throw new LuaError("legs:anchored before legs:begin");
        if (i < 1 || i > LEGS) throw new LuaError("legs:anchored: leg " + i);
        importLeg(i, hipY);
        int r = S.anchored(i, hx, hz, hipMoved);
        exportLeg(i, r);
        return r;
    }

    // ── 맞대기(JAVA_CHECK) — Lua 가 푼 뒤 같은 입력으로 자바를 돌려 견준다 · Lua 결과가 남는다 ──

    double[] before, after, javaOut;
    public long checks, bad;
    public double worst;
    public String worstName = "";

    /** 다리 i 의 들고 나는 값을 한 줄로 — 쓰기(write)면 buf 에서 풀이기로, 아니면 풀이기에서 buf 로 */
    int visit(int i, double[] buf, boolean write, String[] names) {
        LegSolver s = S;
        int[] c = {0};
        int base = (i - 1) * (SEGS + 1) + 1, pb = (i - 1) * SEGS;
        for (int k = 0; k <= SEGS; k++) {
            int n = base + k;
            s.nx[n] = v(buf, c, write, s.nx[n], names, "nx" + k);
            s.ny[n] = v(buf, c, write, s.ny[n], names, "ny" + k);
            s.nz[n] = v(buf, c, write, s.nz[n], names, "nz" + k);
        }
        for (int k = 1; k <= SEGS; k++) {
            s.pr[pb + k] = v(buf, c, write, s.pr[pb + k], names, "pr" + k);
            s.py[pb + k] = v(buf, c, write, s.py[pb + k], names, "py" + k);
        }
        s.firstStuck[i] = (int) v(buf, c, write, s.firstStuck[i], names, "firstStuck");
        s.laying[i] = (int) v(buf, c, write, s.laying[i], names, "laying");
        s.lay[i] = v(buf, c, write, s.lay[i], names, "layX");
        s.lay[i + 6] = v(buf, c, write, s.lay[i + 6], names, "layY");
        s.lay[i + 12] = v(buf, c, write, s.lay[i + 12], names, "layZ");
        s.planeX[i] = v(buf, c, write, s.planeX[i], names, "planeX");
        s.planeZ[i] = v(buf, c, write, s.planeZ[i], names, "planeZ");
        s.blocked[i] = v(buf, c, write, s.blocked[i] ? 1 : 0, names, "blocked") != 0;
        s.hasMid[i] = v(buf, c, write, s.hasMid[i] ? 1 : 0, names, "hasMid") != 0;
        s.eLast[i] = (int) v(buf, c, write, s.eLast[i], names, "eLast");
        s.legW[i] = v(buf, c, write, s.legW[i], names, "legW");
        s.tipC[i] = v(buf, c, write, s.tipC[i], names, "tipC");
        s.hkA[i] = v(buf, c, write, s.hkA[i], names, "hkA");
        s.hkB[i] = v(buf, c, write, s.hkB[i], names, "hkB");
        s.sWi = v(buf, c, write, s.sWi, names, "sWi");
        s.irr = v(buf, c, write, s.irr ? 1 : 0, names, "irr") != 0;
        s.zs = v(buf, c, write, s.zs, names, "zs");
        for (int q = i; q <= i + 12; q += 6) s.tgt[q] = v(buf, c, write, s.tgt[q], names, "tgt" + q);
        s.clear[i] = v(buf, c, write, s.clear[i], names, "clear");
        s.state[i] = (int) v(buf, c, write, s.state[i], names, "state");
        s.wait[i] = v(buf, c, write, s.wait[i], names, "wait");
        for (int k = pb + 1; k <= pb + SEGS; k++) {
            s.sr[k] = v(buf, c, write, s.sr[k], names, "sr" + (k - pb));
            s.sy[k] = v(buf, c, write, s.sy[k], names, "sy" + (k - pb));
        }
        s.hkC[i] = v(buf, c, write, s.hkC[i], names, "hkC");
        s.hkOff[i] = v(buf, c, write, s.hkOff[i] ? 1 : 0, names, "hkOff") != 0;
        s.tgtWall[i] = v(buf, c, write, s.tgtWall[i] ? 1 : 0, names, "tgtWall") != 0;
        s.onWall[i] = v(buf, c, write, s.onWall[i] ? 1 : 0, names, "onWall") != 0;
        s.hkRe = v(buf, c, write, s.hkRe ? 1 : 0, names, "hkRe") != 0;
        s.airX[i] = v(buf, c, write, s.airX[i], names, "airX");
        s.airY[i] = v(buf, c, write, s.airY[i], names, "airY");
        s.airZ[i] = v(buf, c, write, s.airZ[i], names, "airZ");
        s.airVX[i] = v(buf, c, write, s.airVX[i], names, "airVX");
        s.airVY[i] = v(buf, c, write, s.airVY[i], names, "airVY");
        s.airVZ[i] = v(buf, c, write, s.airVZ[i], names, "airVZ");
        s.airT[i] = v(buf, c, write, s.airT[i], names, "airT");
        for (LegSolver.Pose P : new LegSolver.Pose[]{s.km, s.kc}) {
            String p = P == s.km ? "KM." : "KC.";
            P.yaw[i] = v(buf, c, write, P.yaw[i], names, p + "yaw");
            for (int k = 1; k <= SEGS; k++) {
                P.a[pb + k] = v(buf, c, write, P.a[pb + k], names, p + "a" + k);
                P.c[pb + k] = v(buf, c, write, P.c[pb + k], names, p + "c" + k);
                P.s[pb + k] = v(buf, c, write, P.s[pb + k], names, p + "s" + k);
            }
        }
        return c[0];
    }

    static double v(double[] buf, int[] c, boolean write, double cur, String[] names, String name) {
        int k = c[0]++;
        if (names != null) names[k] = name;
        if (buf == null) return cur;
        if (write) return buf[k];
        buf[k] = cur;
        return cur;
    }

    /** Lua 가 풀기 전 — 그 다리의 들어갈 값을 적어 둔다 */
    public void snap(int i, double hipY) {
        if (before == null) {
            int n = visit(i, null, false, null);
            before = new double[n];
            after = new double[n];
            javaOut = new double[n];
        }
        importLeg(i, hipY);
        importFree(i);
        visit(i, before, false, null);
    }

    /** Lua 가 푼 뒤 — 같은 입력으로 자바를 풀어 견준다(Lua 표는 그대로 둔다) */
    public void check(int i, double hx, double hz, boolean hipMoved, double hipY, boolean luaMoved, boolean luaChanged) {
        importLeg(i, hipY);
        importFree(i);
        visit(i, after, false, null);
        // 들어갈 값은 Lua 가 풀기 전의 것(anim · 다리 상태) — 나머지 입력(KP · 몸 · midF)은 Lua 가 바꾸지 않는다
        visit(i, before, true, null);
        int r = S.anchored(i, hx, hz, hipMoved);
        visit(i, javaOut, false, null);
        judge(i, (r != 0) != luaMoved || ((r & 2) != 0) != luaChanged);
    }

    /** 옮기는 · 공중 · 촉수 맞대기 — Lua 가 푼 뒤 같은 입력으로 자바를 푼다 */
    public void checkFree(int kind, int i, double hx, double hz, LuaValue x, double hipY) {
        importLeg(i, hipY);
        importFree(i);
        visit(i, after, false, null);
        visit(i, before, true, null);
        solveFree(kind, i, hx, hz, x);
        visit(i, javaOut, false, null);
        judge(i, false);
    }

    void judge(int i, boolean flagBad) {
        checks++;
        String[] names = null;
        boolean anyBad = flagBad;
        double w = 0;
        int wk = -1;
        for (int k = 0; k < after.length; k++) {
            double dd = Math.abs(after[k] - javaOut[k]);
            if (!(dd <= 1e-9)) anyBad = true;
            if (!(dd <= w)) {
                w = dd;
                wk = k;
            }
        }
        if (anyBad) bad++;
        if (wk >= 0 && !(w <= worst)) {
            worst = w;
            names = new String[after.length];
            visit(i, null, false, names);
            worstName = "leg" + i + "." + names[wk];
        }
        if (flagBad) worstName = "leg" + i + ".moved/changed";
    }
}
