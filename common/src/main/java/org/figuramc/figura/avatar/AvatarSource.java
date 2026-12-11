package org.figuramc.figura.avatar;

/**
 * 아바타 해시의 출처. 다운로드 경로와 캐시 네임스페이스를 <b>동시에</b> 결정한다 —
 * 해시를 만든 쪽이 받을 곳을 정해야 남의 해시로 엉뚱한 곳을 치지 않는다.
 *
 * <p>캐시 파일명은 접두어 + 해시다. 접두어 없는 파일은 아무 출처도 읽지 않고 캐시 청소(7일)가 지운다.
 */
public enum AvatarSource {
    /** FSB 서버 발급. 압축된 와이어 바이트의 SHA-256({@code Utils.getHash}) 이라 검증 가능하다. */
    FSB("fsb_");

    private final String cachePrefix;

    AvatarSource(String cachePrefix) {
        this.cachePrefix = cachePrefix;
    }

    /** 캐시 파일명 접두어. */
    public String cachePrefix() {
        return cachePrefix;
    }
}
