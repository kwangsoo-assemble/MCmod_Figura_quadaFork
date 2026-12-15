package org.figuramc.figura.lua.api.kinematics;

import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.docs.LuaMethodDoc;
import org.figuramc.figura.lua.docs.LuaMethodOverload;
import org.figuramc.figura.lua.docs.LuaTypeDoc;
import org.luaj.vm2.LuaTable;

/**
 * 전역 `kinematics` — 자세 보간 · 다리 풀이를 자바로 계산한다(하네스 M96 O11).
 * 숫자 · 표만 주고받는다 · 모르는 칸은 오류 · 계산 본체는 마인크래프트와 무관한 `solver` 패키지.
 */
@LuaWhitelist
@LuaTypeDoc(
        name = "KinematicsAPI",
        value = "kinematics"
)
public class KinematicsAPI {

    /** 기능 판 — Lua 가 `kinematics.VERSION` 으로 가른다 */
    public static final int VERSION = 3;

    private final Avatar owner;

    public KinematicsAPI(Avatar owner) {
        this.owner = owner;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(argumentTypes = LuaTable.class, argumentNames = "slots"),
            value = "kinematics.new_pose"
    )
    public PoseAPI newPose(@LuaNotNil LuaTable slots) {
        return PoseAPI.build(owner, slots);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(argumentTypes = LuaTable.class, argumentNames = "settings"),
            value = "kinematics.new_legs"
    )
    public LegsAPI newLegs(@LuaNotNil LuaTable settings) {
        return LegsAPI.build(owner, settings);
    }

    @LuaWhitelist
    public Object __index(String key) {
        if ("VERSION".equals(key)) return VERSION;
        return null;
    }

    @Override
    public String toString() {
        return "KinematicsAPI";
    }
}
