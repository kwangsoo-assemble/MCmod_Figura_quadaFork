package org.figuramc.figura.utils;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/**
 * 아바타 «내용 지문» — 같은 파일 내용이면 누가 · 어디서 재든 같은 값이 나온다 (avatar:getContentHash · getContentSize).
 * <p>{@code avatar:getSize()} 는 NBT 를 통째로 gzip 한 크기라 올린 사람({@code uuid} — LocalAvatarLoader 가 넣는다) · 판({@code ver}) ·
 * 폴더 이름({@code name}) · 키 순서에 따라
 * 같은 아바타도 사람마다 달라진다. 무결성 검사에 쓰려고 그 셋을 걷어 낸 값을 따로 낸다.
 * <p>규칙 — 서버(FSB 플러그인 등)가 같은 값을 내려면 이대로 따라 한다:
 * <ul>
 *   <li>최상위 {@code metadata} 묶음에서 {@code name} · {@code ver} · {@code authors} · {@code id} · {@code uuid} 를 뺀다</li>
 *   <li>묶음 = [10][키 수 int]([키 writeUTF][값])… · 키는 {@code String.compareTo} 순</li>
 *   <li>목록 = [9][길이 int]([값])… · 순서 그대로</li>
 *   <li>그 밖 = [태그 id 1바이트][{@code Tag.write} 바이트]</li>
 *   <li>압축하지 않은 이 바이트열의 길이가 size, SHA-256 이 hash(소문자 16진수 64자)</li>
 * </ul>
 */
public final class AvatarFingerprint {

    /** 최상위 metadata 에서 빼는 키 — 같은 아바타라도 올린 사람 · 폴더 · 판에 따라 달라지는 값 */
    public static final Set<String> META_EXCLUDED = Set.of("name", "ver", "authors", "id", "uuid");

    public final String hash;
    public final int size;

    private AvatarFingerprint(String hash, int size) {
        this.hash = hash;
        this.size = size;
    }

    public static AvatarFingerprint of(CompoundTag nbt) throws IOException, NoSuchAlgorithmException {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        DigestCounter sink = new DigestCounter(md);
        DataOutputStream out = new DataOutputStream(sink);
        List<String> keys = sortedKeys(nbt, Set.of());
        out.writeByte(Tag.TAG_COMPOUND);
        out.writeInt(keys.size());
        for (String key : keys) {
            out.writeUTF(key);
            Tag child = nbt.get(key);
            if (key.equals("metadata") && child instanceof CompoundTag meta)
                writeCompound(out, meta, META_EXCLUDED);
            else
                writeTag(out, child);
        }
        out.flush();
        return new AvatarFingerprint(HexFormat.of().formatHex(md.digest()), (int) Math.min(Integer.MAX_VALUE, sink.count));
    }

    private static List<String> sortedKeys(CompoundTag tag, Set<String> skip) {
        List<String> keys = new ArrayList<>();
        for (String k : tag.keySet())
            if (!skip.contains(k))
                keys.add(k);
        Collections.sort(keys);
        return keys;
    }

    private static void writeCompound(DataOutputStream out, CompoundTag tag, Set<String> skip) throws IOException {
        List<String> keys = sortedKeys(tag, skip);
        out.writeByte(Tag.TAG_COMPOUND);
        out.writeInt(keys.size());
        for (String key : keys) {
            out.writeUTF(key);
            writeTag(out, tag.get(key));
        }
    }

    private static void writeTag(DataOutputStream out, Tag tag) throws IOException {
        if (tag instanceof CompoundTag compound) {
            writeCompound(out, compound, Set.of());
        } else if (tag instanceof ListTag list) {
            out.writeByte(Tag.TAG_LIST);
            out.writeInt(list.size());
            for (int i = 0; i < list.size(); i++)
                writeTag(out, list.get(i));
        } else {
            out.writeByte(tag.getId());
            tag.write(out);
        }
    }

    /** 받은 바이트를 해시에 넣고 수만 센다 — 바이트열을 메모리에 쌓지 않는다 */
    private static final class DigestCounter extends OutputStream {
        private final MessageDigest md;
        long count;

        DigestCounter(MessageDigest md) {
            this.md = md;
        }

        @Override
        public void write(int b) {
            md.update((byte) b);
            count++;
        }

        @Override
        public void write(byte[] b, int off, int len) {
            md.update(b, off, len);
            count += len;
        }
    }
}
