package org.figuramc.figura.lua.api.kinematics;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.figuramc.figura.lua.api.kinematics.solver.LegSolver;
import org.figuramc.figura.lua.api.world.WorldAPI;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

/**
 * 다리 풀이의 블록 읽기 — Lua 의 `anim.ray`(raycast:block COLLIDER) 와 같은 셈.
 * 면이 바닥이 아니면 가상 → 월드로 돌려 읽고 맞은 자리를 다시 가상으로 돌린다(anim.F 를 읽을 때마다 본다).
 * ⚠ 안 맞아도 끝 자리를 돌려준다(바닐라 clip 의 miss · Lua 도 같다).
 */
final class LevelGround implements LegSolver.Ground {

    static final LuaValue K_F = LuaValue.valueOf("F"), K_MODE = LuaValue.valueOf("mode"), K_M = LuaValue.valueOf("m"),
            K_OX = LuaValue.valueOf("ox"), K_OY = LuaValue.valueOf("oy"), K_OZ = LuaValue.valueOf("oz"), FLOOR = LuaValue.valueOf("floor");

    LuaTable anim;
    final double[] m = new double[10];
    double ox, oy, oz;
    private Level markerLevel;
    private Marker marker;

    @Override
    public void ray(double ax, double ay, double az, double bx, double by, double bz, boolean fluid, double[] out) {
        Level level = WorldAPI.getCurrentWorld();
        if (marker == null || markerLevel != level) {
            marker = new Marker(EntityTypes.MARKER, level);
            markerLevel = level;
        }
        ClipContext.Fluid f = fluid ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE;
        LuaValue F = anim == null ? LuaValue.NIL : anim.rawget(K_F);
        boolean floor = !F.istable() || F.rawget(K_MODE).raweq(FLOOR);
        if (floor) {
            BlockHitResult r = level.clip(new ClipContext(new Vec3(ax, ay, az), new Vec3(bx, by, bz), ClipContext.Block.COLLIDER, f, marker));
            Vec3 p = r.getLocation();
            out[0] = p.x;
            out[1] = p.y;
            out[2] = p.z;
            return;
        }
        LuaTable mt = (LuaTable) F.rawget(K_M);
        for (int k = 1; k <= 9; k++) m[k] = mt.rawget(k).todouble();
        ox = F.rawget(K_OX).todouble();
        oy = F.rawget(K_OY).todouble();
        oz = F.rawget(K_OZ).todouble();
        // anim.v2w
        double x = ax - ox, y = ay - oy, z = az - oz;
        double wax = m[1] * x + m[4] * y + m[7] * z + ox, way = m[2] * x + m[5] * y + m[8] * z + oy, waz = m[3] * x + m[6] * y + m[9] * z + oz;
        x = bx - ox;
        y = by - oy;
        z = bz - oz;
        double wbx = m[1] * x + m[4] * y + m[7] * z + ox, wby = m[2] * x + m[5] * y + m[8] * z + oy, wbz = m[3] * x + m[6] * y + m[9] * z + oz;
        BlockHitResult r = level.clip(new ClipContext(new Vec3(wax, way, waz), new Vec3(wbx, wby, wbz), ClipContext.Block.COLLIDER, f, marker));
        Vec3 p = r.getLocation();
        // anim.w2v
        x = p.x - ox;
        y = p.y - oy;
        z = p.z - oz;
        out[0] = m[1] * x + m[2] * y + m[3] * z + ox;
        out[1] = m[4] * x + m[5] * y + m[6] * z + oy;
        out[2] = m[7] * x + m[8] * y + m[9] * z + oz;
    }
}
