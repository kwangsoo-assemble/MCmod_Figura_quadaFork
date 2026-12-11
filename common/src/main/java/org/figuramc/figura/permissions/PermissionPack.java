package org.figuramc.figura.permissions;

/**
 * 권한 값 — 이 포크는 <b>모든 아바타가 MAX 로 돈다</b>(하네스 M79 구조개편 T2 · 촬영 · 서버 전용).
 * 등급 · 플레이어별 값 · 저장 · 화면 · 애드온 권한 진입점은 없다. 한도 칸(텍스처 크기 · 버퍼 수 등)은
 * {@link Permissions} 의 MAX 열 그대로라 그것을 넘는 아바타는 여전히 «권한 부족» 배지를 받는다.
 *
 * <p>호출 자리의 {@code avatar.permissions.get(X)} 는 그대로 둔다 — 60곳을 고치면 업스트림 병합 충돌이 그만큼 는다.
 */
public final class PermissionPack {

    public static final PermissionPack MAX = new PermissionPack();

    private PermissionPack() {}

    public int get(Permissions permission) {
        return permission.getDefault(Permissions.Category.MAX);
    }

    public Permissions.Category getCategory() {
        return Permissions.Category.MAX;
    }
}
