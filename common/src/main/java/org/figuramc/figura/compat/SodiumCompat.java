package org.figuramc.figura.compat;

import org.figuramc.figura.utils.PlatformUtils;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

// Sodium 가림 그래프 묻기 — 컴파일 의존 없이 리플렉션으로(Sodium 이 없거나 이름이 바뀌면 «모른다» = false)
public final class SodiumCompat {
    private static final MethodHandle INSTANCE;
    private static final MethodHandle BOX_VISIBLE;

    static {
        MethodHandle inst = null, box = null;
        if (PlatformUtils.isModLoaded("sodium")) {
            try {
                Class<?> c = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                inst = l.findStatic(c, "instanceNullable", MethodType.methodType(c));
                box = l.findVirtual(c, "isBoxVisible", MethodType.methodType(boolean.class, double.class, double.class, double.class, double.class, double.class, double.class));
            } catch (Throwable ignored) {
                inst = box = null;
            }
        }
        INSTANCE = inst;
        BOX_VISIBLE = box;
    }

    private SodiumCompat() {
    }

    /** Sodium 이 이 상자(월드 좌표)를 «안 보이는 구역» 으로 확실히 아는가 — 모르면 false */
    public static boolean boxHidden(double x1, double y1, double z1, double x2, double y2, double z2) {
        if (BOX_VISIBLE == null)
            return false;
        try {
            Object r = INSTANCE.invoke();
            return r != null && !(boolean) BOX_VISIBLE.invoke(r, x1, y1, z1, x2, y2, z2);
        } catch (Throwable t) {
            return false;
        }
    }
}
