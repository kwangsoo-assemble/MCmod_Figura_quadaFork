package org.figuramc.figura.lua.api.kinematics;

import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.docs.LuaMethodDoc;
import org.figuramc.figura.lua.docs.LuaMethodOverload;
import org.figuramc.figura.lua.docs.LuaTypeDoc;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;

/**
 * `kinematics:newLegs` 가 돌려주는 다리 풀이기 — 붙은 다리 풀이(tickAnchored)와 땅 표를 자바로 한다.
 * 상태는 Lua 표에 있고(bind), 부를 때마다 그 다리 몫만 들여와 풀고 내보낸다(LegsLua).
 */
@LuaWhitelist
@LuaTypeDoc(
        name = "Legs",
        value = "legs"
)
public class LegsAPI {

    /** 다리 한 번 풀기(틱 중간 · 틱 끝 따로) · 땅 높이 한 번 묻기 — 아바타 명령 수로 매길 값(Plan §3.4) */
    static final int SOLVE_COST = 370, GROUND_COST = 12;

    private final Avatar owner;
    private final LegsLua L;
    private final LevelGround ground;
    private final double[] spot = new double[3];

    private LegsAPI(Avatar owner, LegsLua l, LevelGround ground) {
        this.owner = owner;
        this.L = l;
        this.ground = ground;
    }

    static LegsAPI build(Avatar owner, LuaTable settings) {
        LevelGround g = new LevelGround();
        return new LegsAPI(owner, new LegsLua(settings, g), g);
    }

    private void charge() {
        int n = L.S.solves * SOLVE_COST + L.S.groundCalls * GROUND_COST;
        L.S.solves = 0;
        L.S.groundCalls = 0;
        if (n > 0) owner.punish(n);
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = LuaTable.class, argumentNames = "state"), value = "legs.bind")
    public void bind(@LuaNotNil LuaTable state) {
        L.bind(state);
        ground.anim = L.anim;
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(
            argumentTypes = {LuaTable.class, LuaTable.class, LuaTable.class, Double.class, Boolean.class, Double.class, Double.class, Double.class, Double.class,
                    Double.class, Double.class, Double.class, Double.class},
            argumentNames = {"kp", "km", "kc", "tick", "moving", "fx", "fz", "rx", "rz", "dirX", "dirZ", "velX", "velZ"}), value = "legs.begin")
    public void begin(@LuaNotNil LuaTable kp, @LuaNotNil LuaTable km, @LuaNotNil LuaTable kc, double tick, boolean moving, double fx, double fz, double rx, double rz,
                      double dirX, double dirZ, double velX, double velZ) {
        L.begin(kp, km, kc, (long) tick, moving, fx, fz, rx, rz, dirX, dirZ, velX, velZ);
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(
            argumentTypes = {Integer.class, Double.class, Double.class, Boolean.class, Double.class},
            argumentNames = {"leg", "hx", "hz", "first", "hipY"}), value = "legs.travel")
    public void travel(int i, double hx, double hz, boolean first, double hipY) {
        L.free(LegsLua.TRAVEL, i, hx, hz, LuaValue.valueOf(first), hipY);
        charge();
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(
            argumentTypes = {Integer.class, Double.class, Double.class, Double.class, Double.class},
            argumentNames = {"leg", "hx", "hz", "vy", "hipY"}), value = "legs.air")
    public void air(int i, double hx, double hz, double vy, double hipY) {
        L.free(LegsLua.AIR, i, hx, hz, LuaValue.valueOf(vy), hipY);
        charge();
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(
            argumentTypes = {Integer.class, Double.class, Double.class, Double.class},
            argumentNames = {"leg", "hx", "hz", "hipY"}), value = "legs.tentacle")
    public void tentacle(int i, double hx, double hz, double hipY) {
        L.free(LegsLua.TENTACLE, i, hx, hz, LuaValue.NIL, hipY);
        charge();
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(
            argumentTypes = {Integer.class, Integer.class, Double.class, Double.class, Object.class, Double.class},
            argumentNames = {"kind", "leg", "hx", "hz", "x", "hipY"}), value = "legs.check_free")
    public void checkFree(int kind, int i, double hx, double hz, LuaValue x, double hipY) {
        if (kind < LegsLua.TRAVEL || kind > LegsLua.TENTACLE) throw new org.luaj.vm2.LuaError("legs:checkFree: kind 1 ~ 3");
        L.checkFree(kind, i, hx, hz, x, hipY);
        L.S.solves = 0;
        L.S.groundCalls = 0;
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(
            argumentTypes = {Integer.class, Double.class, Double.class, Boolean.class, Double.class},
            argumentNames = {"leg", "hx", "hz", "hipMoved", "hipY"}), value = "legs.anchored")
    public Varargs anchored(int i, double hx, double hz, boolean hipMoved, double hipY) {
        int r = L.anchored(i, hx, hz, hipMoved, hipY);
        charge();
        if (r == 0) return LuaValue.FALSE;
        return LuaValue.varargsOf(LuaValue.TRUE, LuaValue.valueOf((r & 2) != 0));
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = {Integer.class, Double.class}, argumentNames = {"leg", "hipY"}), value = "legs.snap")
    public void snap(int i, double hipY) {
        L.snap(i, hipY);
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(
            argumentTypes = {Integer.class, Double.class, Double.class, Boolean.class, Double.class, Boolean.class, Boolean.class},
            argumentNames = {"leg", "hx", "hz", "hipMoved", "hipY", "moved", "changed"}), value = "legs.check")
    public void check(int i, double hx, double hz, boolean hipMoved, double hipY, boolean moved, boolean changed) {
        L.check(i, hx, hz, hipMoved, hipY, moved, changed);
        L.S.solves = 0;
        L.S.groundCalls = 0;
    }

    @LuaWhitelist
    @LuaMethodDoc(value = "legs.check_stats")
    public Varargs checkStats() {
        return LuaValue.varargsOf(new LuaValue[]{LuaValue.valueOf(L.checks), LuaValue.valueOf(L.bad), LuaValue.valueOf(L.worst), LuaValue.valueOf(L.worstName)});
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"x", "z"}), value = "legs.ground")
    public double ground(double x, double z) {
        double h = L.S.ground(x, z);
        charge();
        return h;
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"x", "z"}), value = "legs.ground_t")
    public double groundT(double x, double z) {
        double h = L.S.groundT(x, z);
        charge();
        return h;
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"x", "z"}), value = "legs.clear_spot")
    public Varargs clearSpot(double x, double z) {
        L.S.clearSpot(x, z, spot);
        charge();
        return LuaValue.varargsOf(LuaValue.valueOf(spot[0]), LuaValue.valueOf(spot[1]), LuaValue.valueOf(spot[2]));
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"y", "tick"}), value = "legs.refresh")
    public void refresh(double y, double tick) {
        L.S.refreshGround(y, (long) tick);
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = Double.class, argumentNames = "tick"), value = "legs.clear")
    public void clear(double tick) {
        L.S.clearGround((long) tick);
    }

    @Override
    public String toString() {
        return "Legs";
    }
}
