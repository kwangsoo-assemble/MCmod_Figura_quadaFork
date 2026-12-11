package org.figuramc.figura.backend2;

import com.mojang.datafixers.util.Pair;
import net.minecraft.nbt.NbtIo;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.avatar.UserData;
import org.figuramc.figura.gui.FiguraToast;
import org.figuramc.figura.server.avatars.EHashPair;
import org.figuramc.figura.server.packets.c2s.C2SPingPacket;
import org.figuramc.figura.server.packets.s2c.S2CAvatarReadyPacket;
import org.figuramc.figura.server.utils.Hash;
import org.figuramc.figura.serverdata.LocalServerData;
import org.figuramc.figura.utils.FiguraText;

import java.io.ByteArrayOutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.figuramc.figura.server.utils.Utils.getHash;

// 아바타 주고받기 · 핑은 FSB(서버 플러그인)로만 오간다 — 공식 클라우드에는 붙지 않는다
public class NetworkStuff {

    // FSB 는 사람마다 아바타 한 칸 — 이름은 늘 이것
    private static final String AVATAR_ID = "avatar";

    public static int lastPing, pingsSent, pingsReceived;

    private static final Set<Hash> hashesAwaitingUpload = new HashSet<>();

    public static void tick() {
        FSB fsb = fsb();
        if (fsb.connected()) {
            S2CAvatarReadyPacket h;
            while ((h = fsb.nextReadyAvatar()) != null) {
                fsbAvatarUploadCompleted(h.avatarId, h.ref);
            }
            if (fsb.pollAvatarDeleted()) {
                fsbDeleteAvatarCompleted();
            }
        }

        //pings counter
        if (lastPing > 0 && FiguraMod.ticks - lastPing >= 20)
            lastPing = pingsSent = pingsReceived = 0;
    }

    public static int pingsRateLimit() {
        if (LocalServerData.active()) return LocalServerData.pings().rateLimit();
        return fsb().connected() ? fsb().handshake().pingsRateLimit() : Integer.MAX_VALUE;
    }

    public static int pingsSizeLimit() {
        if (LocalServerData.active()) return LocalServerData.pings().sizeLimit();
        return fsb().connected() ? fsb().handshake().pingsSizeLimit() : Integer.MAX_VALUE;
    }

    public static void getUser(UserData user) {
        if (fsb().connected() && (fsb().isPlayerConnected(user.id) || FiguraMod.isOffline(user.id)))
            fsb().getUserAndApply(user);
    }

    public static void getAvatar(UserData target, String hash) {
        fsb().getAvatar(target, hash);
    }

    public static void fsbAvatarUploadCompleted(String avatarId, EHashPair target) {
        // 서버가 우리가 올리지 않은 해시로 «다 올라갔다» 를 보내도 입히지 않는다
        if (!hashesAwaitingUpload.remove(target.hash())) return;
        FSB fsb = fsb();
        if (fsb.connected()) {
            FiguraToast.sendToast(FiguraText.of("backend.upload_success"));
            fsb.equipAvatar(List.of(Pair.of(avatarId, target.hash())));
            AvatarManager.localUploaded = true;
        }
    }

    // 옷장 버튼만이 아니라 명령 · 애드온 · 하네스 링크도 이 길로 온다 — FSB 연결 검사는 여기서 한다
    public static void uploadAvatar(Avatar avatar) {
        if (avatar == null || avatar.nbt == null)
            return;

        if (!canUpload()) {
            FiguraToast.sendToast(FiguraText.of("backend.upload_fsb_offline"), FiguraToast.ToastType.ERROR);
            return;
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            NbtIo.writeCompressed(avatar.nbt, baos);
            byte[] data = baos.toByteArray();
            hashesAwaitingUpload.add(getHash(data));
            fsb().uploadAvatar(AVATAR_ID, data);
        } catch (Exception e) {
            FiguraMod.LOGGER.error("", e);
        }
    }

    public static void fsbDeleteAvatarCompleted() {
        FiguraToast.sendToast(FiguraText.of("backend.delete_success"));
    }

    public static void deleteAvatar() {
        if (!canUpload()) {
            FiguraToast.sendToast(FiguraText.of("backend.delete_fsb_offline"), FiguraToast.ToastType.ERROR);
            return;
        }
        fsb().deleteAvatar(AVATAR_ID);
    }

    public static void sendPing(int id, boolean sync, byte[] data) {
        if (!AvatarManager.localUploaded || !fsb().connected())
            return;

        try {
            fsb().sendPacket(new C2SPingPacket(id, sync, data));

            pingsSent++;
            if (lastPing == 0) lastPing = FiguraMod.ticks;
        } catch (Exception e) {
            FiguraMod.LOGGER.error("Failed to send ping", e);
        }
    }

    private static FSB fsb() {
        return FSB.instance();
    }

    public static boolean canUpload() {
        return fsb().connected();
    }

    public static int getSizeLimit() {
        return fsb().connected() ? fsb().handshake().maxAvatarSize() : Integer.MAX_VALUE;
    }
}
