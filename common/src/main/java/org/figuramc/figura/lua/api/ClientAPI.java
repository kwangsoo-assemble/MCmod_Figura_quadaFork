package org.figuramc.figura.lua.api;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.ClientBrandRetriever;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.*;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.backend2.FSB;
import org.figuramc.figura.backend2.NetworkStuff;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.api.entity.EntityAPI;
import org.figuramc.figura.lua.api.entity.ViewerAPI;
import org.figuramc.figura.lua.api.world.WorldAPI;
import org.figuramc.figura.lua.docs.FiguraListDocs;
import org.figuramc.figura.lua.docs.LuaMethodDoc;
import org.figuramc.figura.lua.docs.LuaMethodOverload;
import org.figuramc.figura.lua.docs.LuaTypeDoc;
import org.figuramc.figura.math.vector.FiguraVec2;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.mixin.gui.HudAccessor;
import org.figuramc.figura.mixin.gui.PlayerTabOverlayAccessor;
import org.figuramc.figura.mixin.render.AtlasManagerAccessor;
import org.figuramc.figura.utils.*;
import org.joml.Vector3f;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaValue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@LuaWhitelist
@LuaTypeDoc(
        name = "ClientAPI",
        value = "client"
)
public class ClientAPI {

    public static final ClientAPI INSTANCE = new ClientAPI();
    private static final HashMap<String, Boolean> LOADED_MODS = new HashMap<>();
    private static final boolean HAS_IRIS = PlatformUtils.isModLoaded("iris") || PlatformUtils.isModLoaded("oculus"); // separated to avoid indexing the list every frame
    public static final Supplier<Boolean> OPTIFINE_LOADED = Suppliers.memoize(() ->
    {
        try
        {
            Class.forName("net.optifine.Config");
            return true;
        }
        catch (ClassNotFoundException ignored)
        {
            return false;
        }
    });
    public static boolean hasOptifineShader() {
        try
        {
            Field shaderPackLoadedField = Class.forName("net.optifine.shaders.Shaders").getField("shaderPackLoaded");
            Class<?> shaderClass = shaderPackLoadedField.getType();
            if (shaderClass == boolean.class)
                return shaderPackLoadedField.getBoolean(null);
        }
        catch (ClassNotFoundException | NoSuchFieldException | IllegalAccessException ignored) {}
        return false;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_fps")
    public static int getFPS() {
        String s = getFPSString();
        if (s.length() == 0)
            return 0;
        return Integer.parseInt(s.split(" ")[0]);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_fps_string")
    public static String getFPSString() {
        int fps = Minecraft.getInstance().getFps();
        int maxFps = Minecraft.getInstance().getFramerateLimitTracker().getFramerateLimit();
        String gpuUtilization;
        if (Minecraft.getInstance().getGpuUtilization() > 0.0) {
            gpuUtilization = " GPU: " + (Minecraft.getInstance().getGpuUtilization() > 100.0 ? ChatFormatting.RED + "100%" :
                    Math.round(Minecraft.getInstance().getGpuUtilization()) + "%");
        } else {
            gpuUtilization = "";
        }

        return String.format(
                Locale.ROOT,
                "%d fps T: %s%s%s%s B: %d%s",
                fps,
                maxFps == 260 ? "inf" : maxFps,
                Minecraft.getInstance().options.enableVsync().get() ? " vsync " : " ",
                Minecraft.getInstance().options.graphicsPreset().get(),
                Minecraft.getInstance().options.cloudStatus().get() == CloudStatus.OFF ? "" :
                        (Minecraft.getInstance().options.cloudStatus().get() == CloudStatus.FAST ? " fast-clouds" : " fancy-clouds"),
                Minecraft.getInstance().options.biomeBlendRadius().get(),
                gpuUtilization
        );
    }

    @LuaWhitelist
    @LuaMethodDoc("client.is_paused")
    public static boolean isPaused() {
        return Minecraft.getInstance().isPaused();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_version")
    public static String getVersion() {
        return SharedConstants.getCurrentVersion().id();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_version_name")
    public static String getVersionName() {
        return SharedConstants.getCurrentVersion().name();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.is_snapshot")
    public static boolean isSnapshot() {
        return !SharedConstants.getCurrentVersion().stable();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_client_brand")
    public static String getClientBrand() {
        return ClientBrandRetriever.getClientModName();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_server_brand")
    public static String getServerBrand() {
        if (Minecraft.getInstance().player == null)
            return null;

        return Minecraft.getInstance().getSingleplayerServer() == null ? Minecraft.getInstance().player.connection.serverBrand() : "Integrated";
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_chunk_statistics")
    public static String getChunkStatistics() {
        // 26.4 — 디버그 글이 «사실(DebugFact)» 묶음으로 바뀌었다 · 이름: 값 을 이어 붙인다
        StringBuilder builder = new StringBuilder();
        Minecraft.getInstance().levelExtractor.sectionStatistics((name, provider) -> {
            net.minecraft.client.gui.components.debug.DebugFact fact = new net.minecraft.client.gui.components.debug.DebugFact();
            provider.accept(fact);
            if (!builder.isEmpty())
                builder.append(", ");
            builder.append(name).append(": ").append(fact.result().getString());
        });
        return builder.toString();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_entity_statistics")
    public static String getEntityStatistics() {
        // 26.4 — 바닐라 엔티티 통계 글이 없어졌다 · 엔티티 수만 준다
        return "E: " + getEntityCount();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_sound_statistics")
    public static String getSoundStatistics() {
        net.minecraft.client.gui.components.debug.DebugFact fact = new net.minecraft.client.gui.components.debug.DebugFact();
        Minecraft.getInstance().getSoundManager().fillChannelDebug(fact);
        return fact.result().getString();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_entity_count")
    public static int getEntityCount() {
        if (Minecraft.getInstance().level == null)
            return 0;

        return Minecraft.getInstance().level.getEntityCount();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_particle_count")
    public static String getParticleCount() {
        return Minecraft.getInstance().particleEngine.countParticles();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_current_effect")
    public static String getCurrentEffect() {
        List<Identifier> applied = Minecraft.getInstance().gameRenderer.getAppliedPostEffects();
        return applied.isEmpty() ? null : applied.getFirst().toString();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_java_version")
    public static String getJavaVersion() {
        return System.getProperty("java.version");
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_used_memory")
    public static long getUsedMemory() {
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_max_memory")
    public static long getMaxMemory() {
        return Runtime.getRuntime().maxMemory();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_allocated_memory")
    public static long getAllocatedMemory() {
        return Runtime.getRuntime().totalMemory();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.is_window_focused")
    public static boolean isWindowFocused() {
        return Minecraft.getInstance().isWindowActive();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.is_hud_enabled")
    public static boolean isHudEnabled() { return !Minecraft.getInstance().gui.hud.isHidden(); }

    @LuaWhitelist
    @LuaMethodDoc("client.is_debug_overlay_enabled")
    public static boolean isDebugOverlayEnabled() {
        return Minecraft.getInstance().getDebugOverlay().showDebugScreen();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_window_size")
    public static FiguraVec2 getWindowSize() {
        Window window = Minecraft.getInstance().getWindow();
        return FiguraVec2.of(window.getWidth(), window.getHeight());
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_fov")
    public static double getFOV() {
        return Minecraft.getInstance().options.fov().get();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_system_time")
    public static long getSystemTime() {
        return System.currentTimeMillis();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_mouse_pos")
    public static FiguraVec2 getMousePos() {
        // 26.4 — 날 좌표 접근자가 없어졌다 · 축척 좌표를 화면 픽셀로 되돌린다
        MouseHandler mouse = Minecraft.getInstance().mouseHandler;
        com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();
        return FiguraVec2.of(mouse.getScaledXPos(window) * window.getScreenWidth() / window.getGuiScaledWidth(),
                mouse.getScaledYPos(window) * window.getScreenHeight() / window.getGuiScaledHeight());
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_scaled_window_size")
    public static FiguraVec2 getScaledWindowSize() {
        Window window = Minecraft.getInstance().getWindow();
        return FiguraVec2.of(window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_gui_scale")
    public static double getGuiScale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.fsb_connected")
    public static boolean fsbConnected() {
        return FSB.instance().connected();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.ping_rate_limit")
    public static int pingRateLimit() {
        return NetworkStuff.pingsRateLimit();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.ping_size_limit")
    public static int pingSizeLimit() {
        return NetworkStuff.pingsSizeLimit();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_camera_pos")
    public static FiguraVec3 getCameraPos() {
        Vec3 pos = Minecraft.getInstance().gameRenderer.mainCamera().position();
        return FiguraVec3.fromVec3(pos);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_camera_rot")
    public static FiguraVec3 getCameraRot() {
        var quaternion = Minecraft.getInstance().gameRenderer.mainCamera().rotation();
        Vector3f vec = new Vector3f();
        quaternion.getEulerAnglesYXZ(vec);
        double f = 180d / Math.PI;
        // Before when the player faced 0, the value was actually 180, we must revert to this or avatars break
        // Thanks Mojang...
        vec.y = (float) (Math.PI - vec.y);

        if (vec.y > Math.PI) {
            vec.y -= (float) (Math.PI*2);
        } else if (vec.y < -Math.PI) {
            vec.y += (float) (Math.PI*2);
        } // I hate that this works, rotating Y by 2*PI didn't, i tried, if someone has a better solution, feel free to open a PR
        return FiguraVec3.fromVec3f(vec).multiply(-f, f, f);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_camera_dir")
    public static FiguraVec3 getCameraDir() {
        return FiguraVec3.fromVec3f(Minecraft.getInstance().gameRenderer.mainCamera().forwardVector());
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "text"
            ),
            value = "client.get_text_width"
    )
    public static int getTextWidth(@LuaNotNil String text) {
        return TextUtils.getWidth(TextUtils.splitText(TextUtils.tryParseJson(text), "\n"), Minecraft.getInstance().font);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "text"
            ),
            value = "client.get_text_height"
    )
    public static int getTextHeight(String text) {
        return TextUtils.getHeight(TextUtils.splitText(TextUtils.tryParseJson(text), "\n"), Minecraft.getInstance().font);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = String.class,
                            argumentNames = "text"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {String.class, Integer.class, Boolean.class},
                            argumentNames = {"text", "maxWidth", "wrap"}
                    )
            },
            value = "client.get_text_dimensions"
    )
    public static FiguraVec2 getTextDimensions(@LuaNotNil String text, int maxWidth, Boolean wrap) {
        Component component = TextUtils.tryParseJson(text);
        Font font = Minecraft.getInstance().font;
        List<Component> list = TextUtils.formatInBounds(component, font, maxWidth, wrap == null || wrap);
        int x = TextUtils.getWidth(list, font);
        int y = TextUtils.getHeight(list, font);
        return FiguraVec2.of(x, y);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_active_lang")
    public static String getActiveLang() {
        return Minecraft.getInstance().options.languageCode;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "modID"
            ),
            value = "client.is_mod_loaded"
    )
    public static boolean isModLoaded(String id) {
        if (Objects.equals(id, "optifine") || Objects.equals(id, "optifabric"))
            return OPTIFINE_LOADED.get();

        LOADED_MODS.putIfAbsent(id, PlatformUtils.isModLoaded(id));
        return LOADED_MODS.get(id);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.has_shader_pack_mod")
    public static boolean hasShaderPackMod() {
        return HAS_IRIS || OPTIFINE_LOADED.get();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.has_shader_pack")
    public static boolean hasShaderPack() {
        return HAS_IRIS && net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse() || OPTIFINE_LOADED.get() && hasOptifineShader();
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_shader_pack_name")
    public static String getShaderPackName() {
        try {
            if (HAS_IRIS) {
                Method shaderNameField = Class.forName("net.coderbot.iris.Iris").getMethod("getCurrentPackName");
                shaderNameField.setAccessible(true);
                return shaderNameField.invoke(null).toString();
            } else if (OPTIFINE_LOADED.get()) {
                Field shaderNameField = Class.forName("net.optifine.shaders.Shaders").getField("currentShaderName");
                Class<?> shaderClass = shaderNameField.getType();
                if (shaderClass == String.class)
                    return (String) shaderNameField.get(null);
            }
        } catch (ClassNotFoundException | NoSuchFieldException | IllegalAccessException |
                 InvocationTargetException | NoSuchMethodException ignored) {
           try {
               return net.irisshaders.iris.Iris.getCurrentPackName();
           }catch (Exception ignored1) {
           }
        }
        return "";
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "path"
            ),
            value = "client.has_resource"
    )
    public static boolean hasResource(@LuaNotNil String path) {
        Identifier resource = LuaUtils.parsePath(path);
        try {
            return Minecraft.getInstance().getResourceManager().getResource(resource).isPresent();
        } catch (Exception ignored) {
            return false;
        }
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_active_resource_packs")
    public static List<String> getActiveResourcePacks() {
        List<String> list = new ArrayList<>();

        for (Pack pack : Minecraft.getInstance().getResourcePackRepository().getSelectedPacks())
            list.add(pack.getTitle().getString());

        return list;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_figura_version")
    public static String getFiguraVersion() {
        return FiguraMod.VERSION.toString();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = {String.class, String.class},
                    argumentNames = {"version1", "version2"}
            ),
            value = "client.compare_versions")
    public static int compareVersions(@LuaNotNil String ver1, @LuaNotNil String ver2) {
        Version v1 = new Version(ver1);
        Version v2 = new Version(ver2);

        if (v1.invalid)
            throw new LuaError("Cannot parse version " + "\"" + ver1 + "\"");
        if (v2.invalid)
            throw new LuaError("Cannot parse version " + "\"" + ver2 + "\"");

        return v1.compareTo(v2);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.generate_uuid")
    public static int[] generateUUID(){
        return UUIDUtil.uuidToIntArray(UUID.randomUUID());
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = {Integer.class, Integer.class, Integer.class, Integer.class},
                    argumentNames = {"a", "b", "c", "d"}
            ),
            value = "client.int_uuid_to_string")
    public static String intUUIDToString(int a, int b, int c, int d) {
        try {
            UUID uuid = UUIDUtil.uuidFromIntArray(new int[]{a, b, c, d});
            return uuid.toString();
        } catch (Exception ignored) {
            throw new LuaError("Failed to parse uuid");
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "uuid"
            ),
            value = "client.uuid_to_int_array")
    public static int[] uuidToIntArray(String uuid) {
        try {
            UUID id = UUID.fromString(uuid);
            return UUIDUtil.uuidToIntArray(id);
        } catch (Exception ignored) {
            throw new LuaError("Failed to parse uuid");
        }
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_viewer")
    public static ViewerAPI getViewer() {
        return new ViewerAPI(Minecraft.getInstance().player);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_camera_entity")
    public static EntityAPI<?> getCameraEntity() {
        return EntityAPI.wrap(Minecraft.getInstance().getCameraEntity());
    }

    @LuaWhitelist
    @LuaMethodDoc("client.is_integrated_server")
    public static Boolean isIntegratedServer() {
    	return Minecraft.getInstance().getSingleplayerServer() != null;
    }
    @LuaWhitelist
    @LuaMethodDoc("client.get_server_data")
    public static Map<String, String> getServerData() {
        Map<String, String> map = new HashMap<>();

        IntegratedServer iServer = Minecraft.getInstance().getSingleplayerServer();
        if (iServer != null) {
            map.put("name", iServer.getWorldData().getLevelName());
            map.put("ip", iServer.getLocalIp());
            map.put("motd", iServer.getMotd());
            return map;
        }

        ServerData mServer = Minecraft.getInstance().getCurrentServer();
        if (mServer != null) {
            if (mServer.name != null)
                map.put("name", mServer.name);
            if (mServer.ip != null)
                map.put("ip", mServer.ip);
            if (mServer.motd != null)
                map.put("motd", mServer.motd.getString());
        }

        return map;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_date")
    public static Map<String, Object> getDate() {
        Map<String, Object> map = new HashMap<>();

        Calendar calendar = FiguraMod.CALENDAR;
        Date date = new Date();
        calendar.setTime(date);

        map.put("day", calendar.get(Calendar.DAY_OF_MONTH));
        map.put("month", calendar.get(Calendar.MONTH) + 1);
        map.put("year", calendar.get(Calendar.YEAR));
        map.put("hour", calendar.get(Calendar.HOUR_OF_DAY));
        map.put("minute", calendar.get(Calendar.MINUTE));
        map.put("second", calendar.get(Calendar.SECOND));
        map.put("millisecond", calendar.get(Calendar.MILLISECOND));
        map.put("week", calendar.get(Calendar.WEEK_OF_YEAR));
        map.put("year_day", calendar.get(Calendar.DAY_OF_YEAR));
        map.put("week_day", calendar.get(Calendar.DAY_OF_WEEK));
        map.put("daylight_saving", calendar.getTimeZone().inDaylightTime(date));

        SimpleDateFormat format = new SimpleDateFormat("Z|zzzz|G|MMMM|EEEE", Locale.US);
        String[] f = format.format(date).split("\\|");

        map.put("timezone", f[0]);
        map.put("timezone_name", f[1]);
        map.put("era", f[2]);
        map.put("month_name", f[3]);
        map.put("day_name", f[4]);

        return map;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_frame_time")
    public static double getFrameTime() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_actionbar")
    public static Component getActionbar() {
        Hud hud = Minecraft.getInstance().gui.hud;
        return ((HudAccessor) hud).getActionbarTime() > 0 ? ((HudAccessor) hud).getActionbar() : null;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_title")
    public static Component getTitle() {
        Hud hud = Minecraft.getInstance().gui.hud;
        return ((HudAccessor) hud).getTime() > 0 ? ((HudAccessor) hud).getTitle() : null;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_subtitle")
    public static Component getSubtitle() {
        Hud hud = Minecraft.getInstance().gui.hud;
        return ((HudAccessor) hud).getTime() > 0 ? ((HudAccessor) hud).getSubtitle() : null;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_scoreboard")
    public static Map<String, Map<String, Object>> getScoreboard() {
        Map<String, Map<String, Object>> map = new HashMap<>();

        assert Minecraft.getInstance().level != null;
        Scoreboard scoreboard = Minecraft.getInstance().level.getScoreboard();

        Map<String, Objective> objectives = new HashMap<>();

        // sidebars for different team colours
        assert Minecraft.getInstance().player != null;
        PlayerTeam playerTeam = scoreboard.getPlayersTeam(Minecraft.getInstance().player.getScoreboardName());
        if (playerTeam != null) {
            int id = playerTeam.getColor().map(TeamColor::ordinal).orElse(-1);
            String name = playerTeam.getColor().map(TeamColor::getSerializedName).orElse(null);
            if (id >= 0) {
                objectives.put("sidebar_team_" + name, scoreboard.getDisplayObjective(DisplaySlot.BY_ID.apply(3 + id)));
            }
        }

        objectives.put("list", scoreboard.getDisplayObjective(DisplaySlot.LIST));
        objectives.put("sidebar", scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR));
        objectives.put("below_name", scoreboard.getDisplayObjective(DisplaySlot.BELOW_NAME));

        for (Map.Entry<String, Objective> entry : objectives.entrySet()) {
            String key = entry.getKey();
            Objective objective = entry.getValue();

            if (objective != null) {
                Map<String, Object> objectiveMap = new HashMap<>();

                objectiveMap.put("name", objective.getName());
                objectiveMap.put("display_name", objective.getFormattedDisplayName());
                objectiveMap.put("criteria", objective.getCriteria().getName());
                objectiveMap.put("render_type", objective.getRenderType().getSerializedName());

                Map<String, Integer> scoreMap = new HashMap<>();
                for (PlayerScoreEntry score : scoreboard.listPlayerScores(objective)) {
                    scoreMap.put(score.owner(), score.value());
                }

                objectiveMap.put("scores", scoreMap);

                map.put(key, objectiveMap);
            }
        }

        return map;
    }

    @LuaWhitelist
    @LuaMethodDoc("client.list_atlases")
    public static List<String> listAtlases() {
        List<String> list = new ArrayList<>();
        for (AtlasManager.AtlasConfig config : AtlasManagerAccessor.getVanillaAtlases())
            list.add(config.textureId().toString());
        return list;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "path"
            ),
            value = "client.get_atlas"
    )
    public static TextureAtlasAPI getAtlas(@LuaNotNil String atlas) {
        Identifier path = LuaUtils.parsePath(atlas);
        try {
            return new TextureAtlasAPI(Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(path));
        } catch (Exception ignored) {
            return null;
        }
    }

    @LuaWhitelist
    @LuaMethodDoc("client.get_tab_list")
    public static Map<String, Object> getTabList() {
        Map<String, Object> map = new HashMap<>();
        PlayerTabOverlayAccessor accessor = (PlayerTabOverlayAccessor) Minecraft.getInstance().gui.hud.getTabList();

        // header
        Component header = accessor.getHeader();
        if (header != null) {
            map.put("header", header.getString());
            map.put("headerJson", header);
        }

        // players
        List<String> list = new ArrayList<>();
        for (PlayerInfo entry : EntityUtils.getTabList())
            list.add(entry.getTabListDisplayName() != null ? entry.getTabListDisplayName().getString() : entry.getProfile().name());
        map.put("players", list);

        // footer
        Component footer = accessor.getFooter();
        if (footer != null) {
            map.put("footer", footer.getString());
            map.put("footerJson", footer);
        }

        return map;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "text"),
                    @LuaMethodOverload(argumentTypes = {String.class, LuaValue.class}, argumentNames = {"text", "args"})
            },
            value = "client.get_translated_string"
    )
    public static String getTranslatedString(@LuaNotNil String text, LuaValue args) {
        Component component;

        if (args == null) {
            component = Component.translatable(text);
        } else if (!args.istable()) {
            component = Component.translatable(text, args.tojstring());
        } else {
            int len = args.length();
            Object[] arguments = new Object[len];

            for (int i = 0; i < len; i++)
                arguments[i] = args.get(i + 1).tojstring();

            component = Component.translatable(text, arguments);
        }

        return component.getString();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "registryName"),
            },
            value = "client.get_registry"
    )
    public static List<String> getRegistry(@LuaNotNil String registryName) {
        Registry<?> registry;
        try {
            registry = BuiltInRegistries.REGISTRY.getValue(Identifier.parse(registryName));
        } catch (Error e) {
            throw new LuaError("Registry " + registryName + " does not exist");
        }

        if (registry != null) {
            return registry.filterFeatures(WorldAPI.getCurrentWorld().enabledFeatures()).listElementIds().map(ResourceKey::identifier)
                    .map(Identifier::toString)
                    .collect(Collectors.toList());
        } else {
            throw new LuaError("Registry " + registryName + " does not exist");
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "enumName"),
            },
            value = "client.getEnum"
    )
    public static List<String> getEnum(@LuaNotNil String enumName) {
        try {
            return FiguraListDocs.getEnumValues(enumName);
        } catch (Exception e) {
            throw new LuaError("Enum " + enumName + " does not exist");
        }
    }

    // ════ 스킨 (0.1.6.27 · 하네스 M90 S2 — SillyPlugin silly:getSkin · getSkinModel 을 코어로) ════
    // 엔티티 없이 이름 · UUID 로 스킨을 찾는다. 26.x PlayerSkin(body · model) 을 읽는다.
    // 찾는 차례: 플레이어 엔티티 → 탭 목록(PlayerInfo) → 프로필 받기(비동기 · 프로필 캐시 → 세션 서버).
    // ⚠ 받기는 비동기다 — 처음 부르면 받기를 시작하고 nil · 받아 오면 다음 호출부터 값이다(틱마다 다시 불러 본다).
    //   못 찾으면 nil 이고 10초 뒤에 다시 받아 본다. SillyPlugin 의 콜백 · 아바타 텍스처 등록은 옮기지 않았다(client 는 아바타를 모른다) —
    //   돌려준 Identifier 를 그대로 `part:setPrimaryTexture("RESOURCE", id)` 에 준다.

    private record SkinLookup(java.util.concurrent.CompletableFuture<Optional<net.minecraft.world.entity.player.PlayerSkin>> future, long startedAt) {}
    private static final Map<String, SkinLookup> SKIN_LOOKUPS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long SKIN_RETRY_MS = 10_000L;

    // ⚠ 인자는 LuaValue 로 받는다 — Object 로 받으면 정적 메서드의 «client 자신 건너뛰기»(LuaTypeManager)가 안 돌아 client 가 인자로 들어온다
    private static Object skinArg(LuaValue v) {
        if (v.isuserdata())
            return v.checkuserdata();
        return v.isstring() ? v.checkjstring() : v;
    }

    private static net.minecraft.world.entity.player.PlayerSkin findSkin(String method, Object param) {
        if (param instanceof EntityAPI<?> entityAPI) {
            if (!entityAPI.isLoaded())
                return null;
            return entityAPI.getEntity() instanceof net.minecraft.client.player.AbstractClientPlayer player ? player.getSkin() : null;
        }
        if (!(param instanceof String text))
            throw new LuaError(method + ": expected a player name, a UUID string or a player");

        String key = text.trim();
        if (key.isEmpty())
            return null;
        UUID uuid = null;
        if (key.length() == 36 && key.indexOf('-') > 0) {
            try {
                uuid = UUID.fromString(key);
            } catch (IllegalArgumentException ignored) {}
        }

        Minecraft minecraft = Minecraft.getInstance();
        net.minecraft.client.multiplayer.ClientPacketListener connection = minecraft.getConnection();
        if (connection != null) {
            PlayerInfo info = uuid != null ? connection.getPlayerInfo(uuid) : connection.getPlayerInfoIgnoreCase(key);
            if (info != null)
                return info.getSkin();
        }

        // 탭 목록에 없다 — 프로필을 받아 온다
        String cacheKey = uuid != null ? uuid.toString() : key.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        SkinLookup lookup = SKIN_LOOKUPS.get(cacheKey);
        if (lookup != null) {
            if (!lookup.future().isDone())
                return null;
            Optional<net.minecraft.world.entity.player.PlayerSkin> result = lookup.future().getNow(Optional.empty());
            if (result.isPresent())
                return result.get();
            if (now - lookup.startedAt() < SKIN_RETRY_MS)
                return null;
        }

        final UUID id = uuid;
        var future = java.util.concurrent.CompletableFuture
                .supplyAsync(() -> {
                    var resolver = minecraft.services().profileResolver();
                    return id != null ? resolver.fetchById(id) : resolver.fetchByName(key);
                }, net.minecraft.util.Util.backgroundExecutor())
                .thenCompose(profile -> profile.isPresent()
                        ? minecraft.getSkinManager().get(profile.get())
                        : java.util.concurrent.CompletableFuture.completedFuture(Optional.<net.minecraft.world.entity.player.PlayerSkin>empty()))
                .exceptionally(e -> {
                    FiguraMod.LOGGER.warn("Could not load the skin of {}", key, e);
                    return Optional.empty();
                });
        SKIN_LOOKUPS.put(cacheKey, new SkinLookup(future, now));
        return null;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "nameOrUUID"),
                    @LuaMethodOverload(argumentTypes = EntityAPI.class, argumentNames = "player")
            },
            value = "client.get_skin"
    )
    public static String getSkin(@LuaNotNil LuaValue player) {
        var skin = findSkin("getSkin", skinArg(player));
        return skin == null || skin.body() == null ? null : skin.body().texturePath().toString();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "nameOrUUID"),
                    @LuaMethodOverload(argumentTypes = EntityAPI.class, argumentNames = "player")
            },
            value = "client.get_skin_model"
    )
    public static String getSkinModel(@LuaNotNil LuaValue player) {
        var skin = findSkin("getSkinModel", skinArg(player));
        return skin == null || skin.model() == null ? null : skin.model().name().toUpperCase(Locale.US);
    }

    @Override
    public String toString() {
        return "ClientAPI";
    }
}
