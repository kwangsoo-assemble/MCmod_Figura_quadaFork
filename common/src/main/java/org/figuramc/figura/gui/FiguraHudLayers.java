package org.figuramc.figura.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.world.entity.Entity;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.mixin.gui.GuiGraphicsExtractorAccessor;
import org.figuramc.figura.model.HudLevel;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

/**
 * HUD 부모 파츠 층 넣기 — 바닐라 GUI 묶음을 모으는 호출 «끝 직후» 마다 그 층 그림(화면 전체)을 GUI 상태에 넣는다
 * 하네스 `projects/mc_repositories/design/26.4_I_HUD파츠층/brief.md` · 1.21.8 설계 `design/HUD_GUI_층/plan.md` D5 · D10 · D11
 *
 * ★ 화면 전체 크기라 바닐라 겹침 규칙이 «같은 층(stratum)에서 앞에 넣은 모든 칸 맨 위 + 1» 에 놓는다(GuiRenderState.findAppropriateNode) —
 *   하트처럼 칸이 몇 단 쌓였든, 채팅 글이든 그 위 · 뒤에 넣는 바닐라 요소는 모두 그 위
 * ★ 자리마다 «자기 층 + 이번 프레임에 아직 못 넣은 더 낮은 층» 을 함께 넣는다 —
 *   F1 · 관전 · 화면 없음 · 스크립트가 바닐라 HUD 를 끈 때처럼 바닐라가 호출을 건너뛰어도 파츠가 사라지지 않는다
 * ★ VanillaHUD 가 있으면 그 모드가 가로챈 요소의 층은 미뤘다가 OneConfig 가 HUD 를 다시 그린 직후(release)에 넣는다 —
 *   바닐라 자리에서는 요소가 기록만 되고 그 뒤에 그려지므로 그 자리에 넣으면 요소 밑에 깔린다
 *   하네스 `projects/mc_repositories/design/26.4_K_VanillaHUD층/brief.md`
 */
public final class FiguraHudLayers {

    private static Avatar avatar;
    private static Entity entity;
    private static float tickDelta;
    private static int used, submitted, deferred;
    private static boolean active;

    private FiguraHudLayers() {}

    /** Hud.extractRenderState 첫머리 — 이번 프레임에 쓰이는 층을 계산하고 BOTTOM 을 넣는다 */
    public static void begin(GuiGraphicsExtractor graphics, Avatar target, Entity camera, float delta) {
        active = false;
        submitted = 0;
        used = 0;
        deferred = 0;
        avatar = null;
        entity = camera;
        if (AvatarManager.panic || camera == null || target == null || target.renderer == null || !target.loaded)
            return;
        avatar = target;
        tickDelta = delta;
        used = avatar.renderer.prepareHudLevels();
        active = used != 0;
        upTo(graphics, HudLevel.BOTTOM);
    }

    public static void upTo(GuiGraphicsExtractor graphics, HudLevel level) {
        if (!active)
            return;
        upTo(((GuiGraphicsExtractorAccessor) graphics).figura$getRenderState(), graphics.pose(), graphics.guiWidth(), graphics.guiHeight(), level);
    }

    public static void upTo(GuiRenderState renderState, Matrix3x2fc pose, int width, int height, HudLevel level) {
        if (!active)
            return;
        // 미룬 층은 OneConfig 가 못 불렀을 때를 위해 TOOLTIP 자리(저장 표시 앞)부터는 함께 넣는다
        boolean flush = level.ordinal() >= HudLevel.TOOLTIP.ordinal();
        for (HudLevel l : HudLevel.values()) {
            if (l.ordinal() > level.ordinal())
                break;
            int bit = 1 << l.ordinal();
            if ((used & bit) == 0 || (submitted & bit) != 0 || (!flush && (deferred & bit) != 0))
                continue;
            submitted |= bit;
            renderState.addPicturesInPictureState(new FiguraHudRenderState(avatar, entity, tickDelta, l, new Matrix3x2f(pose), width, height));
        }
    }

    /** VanillaHUD 가 그 요소의 그리기를 가로챘다(HudCapture.begin) — 그 층을 release 까지 미룬다 · 이미 넣은 층은 그대로 */
    public static void deferVanillaHud(String hudClass) {
        HudLevel level = vanillaHudLevel(hudClass);
        if (level != null)
            deferred |= 1 << level.ordinal();
    }

    /** OneConfig 가 HUD 요소를 다 다시 그린 직후(OneConfig.submitHud 끝) — 미룬 층을 차례대로 넣는다 */
    public static void release(GuiGraphicsExtractor graphics) {
        if (!active || deferred == 0)
            return;
        int pending = deferred;
        deferred = 0;
        HudLevel top = null;
        for (HudLevel l : HudLevel.values())
            if ((pending & (1 << l.ordinal())) != 0)
                top = l;
        // 미룬 층만 넣는다 — 그 사이 아직 바닐라 자리가 안 온 층(화면 · 채팅 창 …)은 건드리지 않는다
        int keep = submitted | ~pending;
        int saved = submitted;
        submitted = keep;
        upTo(graphics, top);
        submitted = saved | pending;
    }

    /** VanillaHUD 요소 클래스(단순 이름) → 층 · 자막은 화면 뒤 자리라 짝짓지 않는다 */
    private static HudLevel vanillaHudLevel(String hudClass) {
        return switch (hudClass) {
            case "HealthHud", "ArmorHud", "HungerHud", "AirHud" -> HudLevel.STATUS_BARS;
            case "ExperienceBarHud", "ExperienceLevelHud" -> HudLevel.EXPERIENCE;
            case "HotbarHud" -> HudLevel.HOTBAR;
            case "HeldItemTooltipHud" -> HudLevel.ITEM_NAME;
            case "StatusEffectsHud" -> HudLevel.EFFECTS;
            case "BossBarHud" -> HudLevel.BOSS_BAR;
            case "ScoreboardHud" -> HudLevel.SCOREBOARD;
            case "ActionBarHud" -> HudLevel.ACTIONBAR;
            case "TitleHud", "SubtitleHud", "TitleLineHud" -> HudLevel.TITLE;
            case "TabListHud" -> HudLevel.PLAYER_LIST;
            default -> null;
        };
    }

    /** 바닐라가 모은 GUI 를 그리기 직전(GameRenderer) — 남은 층(TOP 포함)을 다 넣고 이번 프레임을 닫는다 */
    public static void finish() {
        if (active) {
            Minecraft mc = Minecraft.getInstance();
            var window = mc.getWindow();
            upTo(mc.gameRenderer.gameRenderState().guiRenderState, new Matrix3x2f(), window.getGuiScaledWidth(), window.getGuiScaledHeight(), HudLevel.TOP);
        }
        active = false;
        avatar = null;
        entity = null;
    }
}
