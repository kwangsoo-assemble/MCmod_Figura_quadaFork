package org.figuramc.figura.compat;

import org.figuramc.figura.utils.PlatformUtils;

// 셰이더 켬 엔드 포탈 — Iris 없는 클라에서도 부를 수 있는 입구(Iris 의존은 IrisCompat 에 가둔다)
public final class IrisPortal {
    private static final boolean IRIS = PlatformUtils.isModLoaded("iris");

    private IrisPortal() {
    }

    /** 지금 프레임에 쓸 엔드 포탈 블록 ID · 못 쓰면 -1(바닐라 엔드 포탈로 그린다) */
    public static int portalId() {
        return IRIS ? IrisCompat.endPortalId() : -1;
    }

    /** 지금 Iris 그림자 패스를 그리는 중인가 — 자동 컬링은 주 패스 시야만 본다(그림자는 그대로 남긴다) */
    public static boolean shadowPass() {
        return IRIS && IrisCompat.isShadowPass();
    }

    /** 정점에 실릴 블록 엔티티 ID 를 바꾸고 이전 값을 돌려준다 — portalId() 가 0 이상일 때만 부른다 */
    public static int swapBlockEntityId(int id) {
        return IrisCompat.swapBlockEntityId(id);
    }
}
