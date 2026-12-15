package org.figuramc.figura.lua.api.kinematics;

import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.api.kinematics.solver.PoseBuffer;
import org.figuramc.figura.lua.docs.LuaMethodDoc;
import org.figuramc.figura.lua.docs.LuaMethodOverload;
import org.figuramc.figura.lua.docs.LuaTypeDoc;
import org.figuramc.figura.model.FiguraModelPart;
import org.figuramc.figura.model.PartCustomization;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaTable;
import org.luaj.vm2.LuaValue;

/**
 * `kinematics:newPose` 가 돌려주는 자세 묶음 — 두 자세 표를 섞어 파츠 여럿에 한 번에 쓴다.
 * 섞는 셈은 마인크래프트를 안 쓰는 `solver.PoseBuffer` 에 있다.
 */
@LuaWhitelist
@LuaTypeDoc(
        name = "Pose",
        value = "pose"
)
public class PoseAPI {

    /** 칸 하나를 섞어 쓸 때 아바타 명령 수로 매길 값 */
    static final int POSE_COST = 4;

    private final Avatar owner;
    private final PoseBuffer buffer;
    private final PartCustomization[] parts;
    private final LuaValue[] names;
    private final TableSource sa, sb;
    private final double[] out = new double[3];

    PoseAPI(Avatar owner, PoseBuffer buffer, PartCustomization[] parts, LuaValue[] names) {
        this.owner = owner;
        this.buffer = buffer;
        this.parts = parts;
        this.names = names;
        this.sa = new TableSource(names);
        this.sb = new TableSource(names);
    }

    /** Lua 표(이름 → 숫자 배열)에서 값을 읽는다 — 이름마다 배열 표를 한 번만 찾는다 */
    static final class TableSource implements PoseBuffer.Source {
        private final LuaValue[] names;
        private final LuaTable[] arrays;
        private LuaTable root;

        TableSource(LuaValue[] names) {
            this.names = names;
            this.arrays = new LuaTable[names.length];
        }

        void bind(LuaTable t) {
            root = t;
            java.util.Arrays.fill(arrays, null);
        }

        @Override
        public double get(int field, int index) {
            LuaTable arr = arrays[field];
            if (arr == null) {
                LuaValue v = root.get(names[field]);
                if (!v.istable()) throw new LuaError("pose: missing table " + names[field].tojstring());
                arrays[field] = arr = v.checktable();
            }
            LuaValue v = arr.rawget(index);
            if (!v.isnumber()) throw new LuaError("pose: " + names[field].tojstring() + "[" + index + "] is not a number");
            return v.todouble();
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(argumentTypes = {LuaTable.class, LuaTable.class, Double.class}, argumentNames = {"a", "b", "t"}),
            value = "pose.lerp"
    )
    public void lerp(@LuaNotNil LuaTable a, @LuaNotNil LuaTable b, double t) {
        owner.punish(buffer.size() * POSE_COST);
        sa.bind(a);
        sb.bind(b);
        for (int s = 0; s < parts.length; s++) {
            if (!buffer.mix(s, sa, sb, t, out)) continue;
            switch (buffer.kind(s)) {
                case PoseBuffer.ROT -> parts[s].offsetRot(out[0], out[1], out[2]);
                case PoseBuffer.POS -> parts[s].setPos(out[0], out[1], out[2]);
                default -> parts[s].setScale(out[0], out[1], out[2]);
            }
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = {}, value = "pose.invalidate")
    public void invalidate() {
        buffer.invalidate();
    }

    @Override
    public String toString() {
        return "Pose(" + parts.length + ")";
    }

    // ── newPose 의 칸 읽기 ──

    static PoseAPI build(Avatar owner, LuaTable slots) {
        int n = slots.length();
        if (n < 1 || n > 1024) throw new LuaError("kinematics.newPose: needs 1 to 1024 slots");
        PoseBuffer buf = new PoseBuffer(n);
        PartCustomization[] parts = new PartCustomization[n];
        java.util.List<LuaValue> names = new java.util.ArrayList<>();
        for (int s = 0; s < n; s++) {
            LuaValue sv = slots.get(s + 1);
            if (!sv.istable()) throw new LuaError("kinematics.newPose: slot " + (s + 1) + " must be a table");
            LuaTable t = sv.checktable();
            for (LuaValue k = t.next(LuaValue.NIL).arg1(); !k.isnil(); k = t.next(k).arg1()) {
                String key = k.tojstring();
                if (!key.equals("part") && !key.equals("set") && !key.equals("x") && !key.equals("y") && !key.equals("z") && !key.equals("eps"))
                    throw new LuaError("kinematics.newPose: slot " + (s + 1) + " has unknown key " + key);
            }
            Object p = t.get("part").touserdata();
            if (!(p instanceof FiguraModelPart part)) throw new LuaError("kinematics.newPose: slot " + (s + 1) + " needs a model part");
            if (!part.isOwnedBy(owner)) throw new LuaError("kinematics.newPose: slot " + (s + 1) + " part belongs to another avatar");
            parts[s] = part.customization;
            String set = t.get("set").optjstring("");
            int kind = switch (set) {
                case "rot" -> PoseBuffer.ROT;
                case "pos" -> PoseBuffer.POS;
                case "scale" -> PoseBuffer.SCALE;
                default -> throw new LuaError("kinematics.newPose: slot " + (s + 1) + " set must be rot, pos or scale");
            };
            LuaValue e = t.get("eps");
            double eps = e.isnil() ? 0 : e.checkdouble();
            if (!(eps >= 0)) throw new LuaError("kinematics.newPose: eps must be 0 or more");
            buf.setKind(s, kind, eps);
            String[] ax = {"x", "y", "z"};
            for (int a = 0; a < 3; a++) {
                LuaValue c = t.get(ax[a]);
                if (c.isnil()) {
                    buf.setConstant(s, a, kind == PoseBuffer.SCALE ? 1 : 0);
                } else if (c.isnumber()) {
                    buf.setConstant(s, a, c.todouble());
                } else if (c.istable()) {
                    LuaTable ct = c.checktable();
                    LuaValue name = ct.get(1);
                    if (!name.isstring() || name.isnumber()) throw new LuaError("kinematics.newPose: slot " + (s + 1) + "." + ax[a] + "[1] must be a table name");
                    int idx = ct.get(2).checkint();
                    if (idx < 1) throw new LuaError("kinematics.newPose: index must be 1 or more");
                    int f = names.indexOf(name);
                    if (f < 0) {
                        names.add(name);
                        f = names.size() - 1;
                    }
                    buf.setComponent(s, a, f, idx, ct.get(3).optdouble(1), ct.get(4).optdouble(0));
                } else {
                    throw new LuaError("kinematics.newPose: slot " + (s + 1) + "." + ax[a] + " must be a number or {name, index, mul, add}");
                }
            }
        }
        return new PoseAPI(owner, buf, parts, names.toArray(new LuaValue[0]));
    }
}
