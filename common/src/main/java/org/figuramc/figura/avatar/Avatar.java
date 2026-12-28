package org.figuramc.figura.avatar;

import com.mojang.blaze3d.audio.SoundBuffer;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.animation.Animation;
import org.figuramc.figura.animation.AnimationPlayer;
import org.figuramc.figura.config.Configs;
import org.figuramc.figura.ducks.FiguraEntityRenderStateExtension;
import org.figuramc.figura.gui.FiguraPortraitRenderState;
import org.figuramc.figura.lua.FiguraLuaPrinter;
import org.figuramc.figura.lua.FiguraLuaRuntime;
import org.figuramc.figura.lua.api.TextureAPI;
import org.figuramc.figura.lua.api.data.FiguraBuffer;
import org.figuramc.figura.lua.api.data.FiguraInputStream;
import org.figuramc.figura.lua.api.data.FiguraOutputStream;
import org.figuramc.figura.lua.api.entity.EntityAPI;
import org.figuramc.figura.lua.api.particle.ParticleAPI;
import org.figuramc.figura.lua.api.ping.PingArg;
import org.figuramc.figura.lua.api.ping.PingFunction;
import org.figuramc.figura.lua.api.sound.SoundAPI;
import org.figuramc.figura.lua.api.world.BlockStateAPI;
import org.figuramc.figura.lua.api.world.ItemStackAPI;
import org.figuramc.figura.lua.api.world.WorldAPI;
import org.figuramc.figura.math.matrix.FiguraMat3;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.mixin.gui.GuiGraphicsExtractorAccessor;
import org.figuramc.figura.model.FiguraModelPart;
import org.figuramc.figura.model.FiguraVertexConsumerProvider;
import org.figuramc.figura.model.ParentType;
import org.figuramc.figura.model.PartCustomization;
import org.figuramc.figura.model.rendering.*;
import org.figuramc.figura.model.rendering.texture.FiguraTexture;
import org.figuramc.figura.permissions.PermissionPack;
import org.figuramc.figura.permissions.Permissions;
import org.figuramc.figura.utils.*;
import org.figuramc.figura.utils.ui.UIHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

// the avatar class
// contains all things related to the avatar
// and also related to the owner, like its permissions
public class Avatar {

    private static CompletableFuture<Void> tasks;
    public static boolean firstPerson;

    // properties
    public final UUID owner;
    public final EntityType<?> entityType;
    public CompoundTag nbt;
    public boolean loaded = true;
    public final boolean isHost;

    //metadata
    public String name, entityName;
    public String authors;
    public Version version;
    public String id;
    public int fileSize;
    // 내용 지문 — 메타의 이름 · 판 · 작가 · id 를 빼고 키를 정렬해 압축 없이 잰다(utils/AvatarFingerprint) · 못 재면 null · 0
    public String contentHash;
    public int contentSize;
    public String color;
    public Map<String, String> badgeToColor = new HashMap<>();
    public Map<String, byte[]> resources = new HashMap<>();

    public boolean minify;

    // Runtime data
    private final Queue<Runnable> events = new ConcurrentLinkedQueue<>();
    public final ArrayList<FiguraBuffer> openBuffers = new ArrayList<>();
    public final ArrayList<FiguraInputStream> openInputStreams = new ArrayList<>();
    public final ArrayList<FiguraOutputStream> openOutputStreams = new ArrayList<>();

    public FiguraRenderer renderer;
    public FiguraLuaRuntime luaRuntime;
    public EntityRenderMode renderMode = EntityRenderMode.OTHER;

    public final PermissionPack permissions;

    public final Map<String, SoundBuffer> customSounds = new HashMap<>();
    private final Map<String, byte[]> customSoundData = new ConcurrentHashMap<>();
    public final Map<Integer, Animation> animations = new HashMap<>();

    // runtime status
    public boolean hasTexture, scriptError;
    public Component errorText;
    public Set<Permissions> noPermissions = new HashSet<>();
    public Set<Permissions> permissionsToTick = new HashSet<>();
    public int lastPlayingSound = 0;
    public int versionStatus = 0;

    // limits
    public int animationComplexity;
    public final Instructions complexity;
    public final Instructions init, render, worldRender, tick, worldTick, animation;
    public final Map<String, Instructions> customInstructions = new HashMap<>();
    public final RefilledNumber particlesRemaining, soundsRemaining;
    private Avatar(UUID owner, EntityType<?> type, String name) {
        this.owner = owner;
        this.entityType = type;
        this.isHost = type == EntityTypes.PLAYER && FiguraMod.isLocal(owner);
        this.permissions = PermissionPack.MAX;
        this.complexity = new Instructions(permissions.get(Permissions.COMPLEXITY));
        this.init = new Instructions(permissions.get(Permissions.INIT_INST));
        this.render = new Instructions(permissions.get(Permissions.RENDER_INST));
        this.worldRender = new Instructions(permissions.get(Permissions.WORLD_RENDER_INST));
        this.tick = new Instructions(permissions.get(Permissions.TICK_INST));
        this.worldTick = new Instructions(permissions.get(Permissions.WORLD_TICK_INST));
        this.animation = new Instructions(permissions.get(Permissions.ANIMATION_INST));
        this.particlesRemaining = new RefilledNumber(permissions.get(Permissions.PARTICLES));
        this.soundsRemaining = new RefilledNumber(permissions.get(Permissions.SOUNDS));
        this.entityName = name == null ? "" : name;

    }

    public Avatar(UUID owner) {
        this(owner, EntityTypes.PLAYER, EntityUtils.getNameForUUID(owner));
    }

    public Avatar(Entity entity) {
        this(entity.getUUID(), entity.getType(), entity.getName().getString());
    }

    public Avatar(EntityRenderState entity) {
        this(AvatarManager.ENTITY_CACHE.computeIfAbsent((int)(entity instanceof AvatarRenderState playerRenderState ? playerRenderState.id : ((FiguraEntityRenderStateExtension)entity).figura$getEntityId()), (id2) -> WorldAPI.getCurrentWorld().getEntity(id2)));
    }

    public void load(CompoundTag nbt) {
        Runnable toRun = () -> {
            this.nbt = nbt;
            loaded = false;
        };

        if (tasks == null || tasks.isDone()) {
            tasks = CompletableFuture.runAsync(toRun);
        } else {
            tasks.thenRun(toRun);
        }

        tasks.join();

        if (nbt == null) {
            loaded = true;
            return;
        }

        tasks.thenRun(() -> {
            try {
                // metadata
                CompoundTag metadata = nbt.getCompoundOrEmpty("metadata");
                name = metadata.getStringOr("name", "");
                authors = metadata.getStringOr("authors", "");
                version = new Version(metadata.getStringOr("ver", ""));
                if (metadata.contains("id"))
                    id = metadata.getStringOr("id", "");
                if (metadata.contains("color"))
                    color = metadata.getStringOr("color", "");
                if (metadata.contains("minify"))
                    minify = metadata.getBooleanOr("minify", false);
                if (nbt.contains("resources")) {
                    CompoundTag res = nbt.getCompoundOrEmpty("resources");
                    for (String k :
                            res.keySet()) {
                        resources.put(k, res.getByteArray(k).orElse(new byte[0]));
                    }
                }
                for (String key : metadata.keySet()) {
                    if (key.contains("badge_color_")) {
                        badgeToColor.put(key.replace("badge_color_", ""), metadata.getStringOr(key, ""));
                    }
                }
                fileSize = getFileSize();
                computeContentFingerprint();
                versionStatus = getVersionStatus();
                if (entityName.isBlank())
                    entityName = name;

                // animations and models
                loadAnimations();
                renderer = new ImmediateFiguraRenderer(this);

                // sounds and script
                loadCustomSounds();
                createLuaRuntime();
            } catch (Exception e) {
                FiguraMod.LOGGER.error("", e);
                clean();
                this.nbt = null;
                this.renderer = null;
                this.luaRuntime = null;
            }

            loaded = true;
            // 읽는 동안 이미 내려졌다 — 방금 만든 텍스처 · 버퍼는 닫아 줄 사람이 없다
            if (cleaned) clean();
        });
    }

    public void tick() {
        if (scriptError || luaRuntime == null || !loaded)
            return;

        // fetch this avatar entity
        if (luaRuntime.getUser() == null) {
            Entity entity = EntityUtils.getEntityByUUID(owner);
            if (entity != null) {
                luaRuntime.setUser(entity);
                run("ENTITY_INIT", init.post());
                // server_data — 지금 값을 «처음»(initial = true) 으로 한 번씩 (다음 run 에서 돈다)
                org.figuramc.figura.serverdata.ServerDataStore.onAvatarInit(this);
            }
        }

        // tick permissions
        for (Permissions t : permissionsToTick) {
            if (permissions.get(t) > 0) {
                noPermissions.remove(t);
            } else {
                noPermissions.add(t);
            }
        }
        if (lastPlayingSound > 0)
            lastPlayingSound--;

        // sound
        particlesRemaining.set(permissions.get(Permissions.PARTICLES));
        particlesRemaining.tick();

        // particles
        soundsRemaining.set(permissions.get(Permissions.SOUNDS));
        soundsRemaining.tick();

        // call events
        FiguraMod.pushProfiler("worldTick");
        worldTick.reset(permissions.get(Permissions.WORLD_TICK_INST));
        run("WORLD_TICK", worldTick);

        FiguraMod.popPushProfiler("tick");
        tick.reset(permissions.get(Permissions.TICK_INST));
        tickEvent();

        FiguraMod.popProfiler();
    }

    public void render(float delta) {
        if (complexity.remaining <= 0) {
            noPermissions.add(Permissions.COMPLEXITY);
        } else {
            noPermissions.remove(Permissions.COMPLEXITY);
        }

        complexity.reset(permissions.get(Permissions.COMPLEXITY));

        if (scriptError || luaRuntime == null || !loaded)
            return;

        render.reset(permissions.get(Permissions.RENDER_INST));
        worldRender.reset(permissions.get(Permissions.WORLD_RENDER_INST));
        long perf = org.figuramc.figura.utils.PerfProbe.start();
        run("WORLD_RENDER", worldRender, delta);
        org.figuramc.figura.utils.PerfProbe.stop(this, org.figuramc.figura.utils.PerfProbe.Slot.WORLD_RENDER_LUA, perf);
    }

    public void runPing(int id, byte[] data) {
        events.offer(() -> {
            if (scriptError || luaRuntime == null || !loaded)
                return;

            LuaValue[] args = PingArg.fromByteArray(data, this);
            String name = luaRuntime.ping.getName(id);
            PingFunction function = luaRuntime.ping.get(name);
            if (args == null || function == null)
                return;

            FiguraLuaPrinter.sendPingMessage(this, name, data.length, args);
            luaRuntime.run(function.func, tick, (Object[]) args);
        });
    }

    /**
     * 다음 {@code run} 에서 이 아바타의 Lua 이벤트를 부른다 — 핑과 같은 대기열 · 같은 틱 예산(server_data 가 쓴다).
     * 아바타가 안 실렸거나 오류로 멈췄으면 버린다. {@code target} 이 null 을 주면 안 부른다.
     */
    public void queueLuaCall(java.util.function.Function<FiguraLuaRuntime, Object> target, Object... args) {
        events.offer(() -> {
            if (scriptError || luaRuntime == null || !loaded)
                return;
            Object t = target.apply(luaRuntime);
            if (t != null)
                luaRuntime.run(t, tick, args);
        });
    }

    public LuaValue loadScript(String name, String chunk) {
        return scriptError || luaRuntime == null || !loaded ? null : luaRuntime.load(name, chunk);
    }

    private void flushQueuedEvents() {
        // run all queued events
        Runnable e;
        long perf = org.figuramc.figura.utils.PerfProbe.start();
        int ran = 0;
        while ((e = events.poll()) != null) {
            ran++;
            try {
                e.run();
            } catch (Exception | StackOverflowError ex) {
                if (luaRuntime != null)
                    luaRuntime.error(ex);
            }
        }
        if (ran > 0) {
            org.figuramc.figura.utils.PerfProbe.stop(this, org.figuramc.figura.utils.PerfProbe.Slot.EVENTS, perf);
            org.figuramc.figura.utils.PerfProbe.count(this, org.figuramc.figura.utils.PerfProbe.Count.EVENTS, ran);
        }
    }

    @Nullable
    public Varargs run(Object toRun, Instructions limit, Object... args) {
        // stuff that was not run yet
        flushQueuedEvents();

        if (scriptError || luaRuntime == null || !loaded)
            return null;

        // run event
        Varargs ret = luaRuntime.run(toRun, limit, args);

        // stuff that this run produced
        flushQueuedEvents();

        // return
        return ret;
    }

    public void punish(int amount) {
        if (luaRuntime != null)
            luaRuntime.takeInstructions(amount);
    }

    // -- script events -- // 

    private boolean isCancelled(Varargs args) {
        if (args == null)
            return false;
        for (int i = 1; i <= args.narg(); i++) {
            if (args.arg(i).isboolean() && args.arg(i).checkboolean())
                return true;
        }
        return false;
    }

    public void tickEvent() {
        if (loaded && luaRuntime != null && luaRuntime.getUser() != null)
            run("TICK", tick);
    }

    public void renderEvent(float delta, FiguraMat4 poseMatrix) {
        if (loaded && luaRuntime != null && luaRuntime.getUser() != null) {
            long perf = org.figuramc.figura.utils.PerfProbe.start();
            run("RENDER", render, delta, renderMode.name(), poseMatrix);
            org.figuramc.figura.utils.PerfProbe.stop(this, org.figuramc.figura.utils.PerfProbe.Slot.RENDER_LUA, perf);
        }
    }

    public void postRenderEvent(float delta, FiguraMat4 poseMatrix) {
        if (loaded && luaRuntime != null && luaRuntime.getUser() != null) {
            long perf = org.figuramc.figura.utils.PerfProbe.start();
            run("POST_RENDER", render.post(), delta, renderMode.name(), poseMatrix);
            org.figuramc.figura.utils.PerfProbe.stop(this, org.figuramc.figura.utils.PerfProbe.Slot.RENDER_LUA, perf);
        }
        renderMode = EntityRenderMode.OTHER;
    }

    public void postWorldRenderEvent(float delta) {
        if (!loaded)
            return;

        if (renderer != null)
            renderer.allowMatrixUpdate = false;

        long perf = org.figuramc.figura.utils.PerfProbe.start();
        run("POST_WORLD_RENDER", worldRender.post(), delta);
        org.figuramc.figura.utils.PerfProbe.stop(this, org.figuramc.figura.utils.PerfProbe.Slot.WORLD_RENDER_LUA, perf);
    }

    public boolean skullRenderEvent(float delta, BlockStateAPI block, ItemStackAPI item, EntityAPI<?> entity, String mode) {
        Varargs result = null;
        if (loaded && renderer != null && renderer.interceptRendersIntoFigura)
            result = run("SKULL_RENDER", render, delta, block, item, entity, mode);
        return isCancelled(result);
    }

    public boolean useItemEvent(ItemStackAPI stack, String type, int particleCount) {
        Varargs result = loaded ? run("USE_ITEM", tick, stack, type, particleCount) : null;
        return isCancelled(result);
    }

    public boolean arrowRenderEvent(float delta, EntityAPI<?> arrow) {
        Varargs result = null;
        if (loaded) result = run("ARROW_RENDER", render, delta, arrow);
        return isCancelled(result);
    }

    public boolean tridentRenderEvent(float delta, EntityAPI<?> trident) {
        Varargs result = null;
        if (loaded) result = run("TRIDENT_RENDER", render, delta, trident);
        return isCancelled(result);
    }

    public boolean itemRenderEvent(ItemStackAPI item, String mode, FiguraVec3 pos, FiguraVec3 rot, FiguraVec3 scale, boolean leftHanded, PoseStack stack, SubmitNodeCollector nodeCollector, int light, int overlay) {
        if (!loaded || renderer == null || !renderer.interceptRendersIntoFigura) {
            return false;
        }
        Varargs result = run("ITEM_RENDER", render, item, mode, pos, rot, scale, leftHanded);

        if(result == null)
            return false;
        PoseStack copy = new PoseStack();
        copy.pushPose();
        copy.last().set(stack.last());

        boolean rendered = false;
        for (int i = 1; i <= result.narg(); i++) {
            if (result.arg(i).isuserdata(FiguraModelPart.class)) {
                FiguraModelPart modelPart = (FiguraModelPart) result.arg(i).checkuserdata(FiguraModelPart.class);

                boolean renderedPart = figuraItemRendered(modelPart);
                rendered |= renderedPart;
                if (renderedPart) {
                    copy.pushPose();
                    if ("GUI".equals(mode))
                        fitItemIntoSlot(copy, modelPart);

                    renderItem(copy, nodeCollector, modelPart, light, overlay); // синхронно, без буфера
                    copy.popPose();
                }
            }

        }
        return rendered;
    }

    private static void fitItemIntoSlot(PoseStack stack, FiguraModelPart part) {
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        collectItemBounds(part, b);
        if (b[0] > b[3])
            return; // no geometry

        float dx = b[3] - b[0], dy = b[4] - b[1];
        boolean tilt = dy >= dx * 1.5f;
        float extent = tilt ? (dx + dy) * 0.70710678f : Math.max(dx, dy);

        if (!tilt && extent <= 16f)
            return;

        float s = tilt ? Math.min(1f, 15f / extent) : 14f / extent;
        if (tilt)
            stack.rotateDegrees(Axis.ZP, -45f);

        stack.scale(s, s, s);
        stack.translate(-(b[0] + b[3]) / 32f, -(b[1] + b[4]) / 32f, -(b[2] + b[5]) / 32f);
    }

    private static void collectItemBounds(FiguraModelPart part, float[] b) {
        for (List<Vertex> list : part.vertices.values()) {
            for (Vertex v : list) {
                b[0] = Math.min(b[0], v.x); b[1] = Math.min(b[1], v.y); b[2] = Math.min(b[2], v.z);
                b[3] = Math.max(b[3], v.x); b[4] = Math.max(b[4], v.y); b[5] = Math.max(b[5], v.z);
            }
        }

        for (FiguraModelPart child : part.children)
            collectItemBounds(child, b);
    }

    public boolean playSoundEvent(String id, FiguraVec3 pos, float vol, float pitch, boolean loop, String category, String file) {
        Varargs result = null;
        if (loaded) result = run("ON_PLAY_SOUND", tick, id, pos, vol, pitch, loop, category, file);
        return isCancelled(result);
    }

    public void resourceReloadEvent() {
        if (loaded) run("RESOURCE_RELOAD", tick);
    }

    public void damageEvent(String sourceType, EntityAPI<?> sourceCause, EntityAPI<?> sourceDirect, FiguraVec3 sourcePosition) {
        if (loaded) run("DAMAGE", tick, sourceType, sourceCause, sourceDirect, sourcePosition);
    }

    // -- host only events -- //

    public String chatSendMessageEvent(String message) { // piped event
        Varargs val = loaded ? run("CHAT_SEND_MESSAGE", tick, message) : null;
        return val == null || (!val.isnil(1) && !Configs.CHAT_MESSAGES.value) ? message : val.isnil(1) ? "" : val.arg(1).tojstring();
    }

    public Pair<String, Integer> chatReceivedMessageEvent(String message, String json) { // special case
        Varargs val = loaded ? run("CHAT_RECEIVE_MESSAGE", tick, message, json) : null;
        if (val == null)
            return null;

        if (val.arg(1).isboolean() && !val.arg(1).checkboolean())
            return Pair.of(null, null);

        String msg = val.isnil(1) ? json : val.arg(1).tojstring();
        Integer color = null;
        if (val.arg(2).isuserdata(FiguraVec3.class))
            color = ColorUtils.rgbToInt((FiguraVec3) val.arg(2).checkuserdata(FiguraVec3.class));

        return Pair.of(msg, color);
    }

    public boolean mouseScrollEvent(double delta) {
        Varargs result = loaded ? run("MOUSE_SCROLL", tick, delta) : null;
        return isCancelled(result);
    }

    public boolean mouseMoveEvent(double x, double y) {
        Varargs result = loaded ? run("MOUSE_MOVE", tick, x, y) : null;
        return isCancelled(result);
    }

    public boolean mousePressEvent(int button, int action, int modifiers) {
        Varargs result = loaded ? run("MOUSE_PRESS", tick, button, action, modifiers) : null;
        return isCancelled(result);
    }

    public boolean keyPressEvent(int key, int action, int modifiers) {
        Varargs result = loaded ? run("KEY_PRESS", tick, key, action, modifiers) : null;
        return isCancelled(result);
    }

    public void charTypedEvent(String chars, int modifiers, int codePoint) {
        if (loaded) run("CHAR_TYPED", tick, chars, modifiers, codePoint);
    }

    public boolean totemEvent() {
        return isCancelled(loaded ? run("TOTEM",tick) : null);
    }

    // -- rendering events -- //

    private void render() {
        if (renderMode == EntityRenderMode.RENDER || renderMode == EntityRenderMode.FIRST_PERSON) {
            complexity.use(renderer.render());
            return;
        }

        int prev = complexity.remaining;
        complexity.remaining = permissions.get(Permissions.COMPLEXITY);
        renderer.render();
        complexity.remaining = prev;
    }

    public void render(Entity entity, float yaw, float delta, float alpha, PoseStack stack, SubmitNodeCollector collector, int light, int overlay, EntityModel<?> entityModel, PartFilterScheme filter, boolean translucent, boolean glowing, int outlineColor) {
        if (renderer == null || !loaded)
            return;

        renderer.vanillaModelData.update(entityModel);
        renderer.yaw = yaw;
        renderer.entity = entity;
        renderer.vanillaPartGlow.clear();

        renderer.setupRenderer(
            filter, collector, stack,
            delta, light, alpha, overlay,
            translucent, glowing, outlineColor
        );

        render();
    }

    public synchronized void worldRender(Entity entity, double camX, double camY, double camZ, PoseStack stack, SubmitNodeCollector collector, int lightFallback, float tickDelta, EntityRenderMode mode, int outlineColor) {
        if (renderer == null || !loaded)
            return;

        EntityRenderMode prevRenderMode = renderMode;
        renderMode = mode;
        boolean update = prevRenderMode != EntityRenderMode.OTHER || renderMode == EntityRenderMode.FIRST_PERSON_WORLD;

        renderer.pivotCustomizations.values().clear();
        // 디스플레이 CEM(가구) — 파츠마다 빛을 읽지 않고 엔티티 빛(lightFallback · NBT brightness 포함) 하나 · WORLD 파츠는 자동 컬링 기본
        boolean display = entity instanceof net.minecraft.world.entity.Display;
        renderer.allowMatrixUpdate = update;
        renderer.updateLight = update && !display;
        renderer.displayWorldCull = display;
        renderer.entity = entity;

        renderer.setupRenderer(
            PartFilterScheme.WORLD, collector, stack,
            tickDelta, lightFallback, 1f, OverlayTexture.NO_OVERLAY,
            false, false, outlineColor,
            camX, camY, camZ
        );

        complexity.use(renderer.renderSpecialParts());

        renderMode = prevRenderMode;
        renderer.updateLight = false;
        renderer.displayWorldCull = false;
    }

    public void capeRender(Entity entity, PoseStack stack, SubmitNodeCollector collector, int light, float tickDelta, ModelPart cloak) {
        if (renderer == null || !loaded)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(this);
        FiguraMod.pushProfiler("capeRender");

        renderer.vanillaModelData.update(ParentType.Cape, cloak);
        renderer.entity = entity;

        renderer.setupRenderer(
            PartFilterScheme.CAPE, collector, stack,
            tickDelta, light, 1f, OverlayTexture.NO_OVERLAY,
            renderer.translucent, renderer.glowing, 0
        );

        render();

        FiguraMod.popProfiler(3);
    }

    public void elytraRender(Entity entity, PoseStack stack, SubmitNodeCollector collector, int light, float tickDelta, EntityModel<?> model) {
        if (renderer == null || !loaded)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(this);
        FiguraMod.pushProfiler("elytraRender");

        renderer.entity = entity;

        renderer.setupRenderer(
            PartFilterScheme.LEFT_ELYTRA, collector, stack,
            tickDelta, light, 1f, OverlayTexture.NO_OVERLAY,
            renderer.translucent, renderer.glowing, 0
        );

        // left
        FiguraMod.pushProfiler("leftWing");
        renderer.vanillaModelData.update(ParentType.LeftElytra, model);
        renderer.renderSpecialParts();

        // right
        FiguraMod.popPushProfiler("rightWing");
        renderer.vanillaModelData.update(ParentType.RightElytra, model);
        renderer.currentFilterScheme = PartFilterScheme.RIGHT_ELYTRA;
        renderer.renderSpecialParts();

        FiguraMod.popProfiler(4);
    }

    public void firstPersonWorldRender(Entity watcher, PoseStack matrices, SubmitNodeCollector collector, Camera camera, float tickDelta) {
        if (renderer == null || !loaded)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(this);
        FiguraMod.pushProfiler("firstPersonWorldRender");

        int light = Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(watcher, tickDelta);
        Vec3 camPos = camera.position();

        worldRender(watcher, camPos.x, camPos.y, camPos.z, matrices, collector, light, tickDelta, EntityRenderMode.FIRST_PERSON_WORLD, firstPersonOutlineColor(watcher));

        FiguraMod.popProfiler(3);
    }

    // 아바타 전체 바깥선 색(1인칭 월드) — 3인칭(LevelRendererMixin)과 같은 규칙: 발광 중일 때만 · renderer:setOutlineColor › 팀 색 · 1.21.8 은 여기서 안 빛났다
    public int firstPersonOutlineColor(Entity watcher) {
        if (!Minecraft.getInstance().shouldEntityAppearGlowing(watcher))
            return 0;
        return (RenderUtils.vanillaModelAndScript(this) && luaRuntime.renderer.outlineColor != null)
                ? ColorUtils.rgbToInt(luaRuntime.renderer.outlineColor)
                : watcher.getTeamColor();
    }

    public void firstPersonRender(PoseStack stack, SubmitNodeCollector collector, Player player, PlayerModel playerModel, ModelPart arm, int light, float tickDelta) {
        if (renderer == null || !loaded)
            return;

        boolean lefty = arm == playerModel.leftArm;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(this);
        FiguraMod.pushProfiler("firstPersonRender");
        FiguraMod.pushProfiler(lefty ? "leftArm" : "rightArm");

        PartFilterScheme filter = lefty ? PartFilterScheme.LEFT_ARM : PartFilterScheme.RIGHT_ARM;
        boolean config = Configs.ALLOW_FP_HANDS.value;
        renderer.allowHiddenTransforms = config;
        renderer.allowMatrixUpdate = false;
        renderer.ignoreVanillaVisibility = true;

        stack.pushPose();
        if (!config) {
            // ⚠ ModelPart 회전은 라디안 — rotateDegrees 로 넘기면 팔 회전이 거의 사라진다(1.21.8 은 Axis.rotation(라디안))
            stack.rotate(Axis.ZP, arm.zRot);
            stack.rotate(Axis.YP, arm.yRot);
            stack.rotate(Axis.XP, arm.xRot);
        }
        render(player, 0f, tickDelta, 1f, stack, collector, light, OverlayTexture.NO_OVERLAY, playerModel, filter, false, false, 0);
        stack.popPose();

        renderer.allowHiddenTransforms = true;
        renderer.ignoreVanillaVisibility = false;

        FiguraMod.popProfiler(4);
    }

    // ★ FirstPerson 부모 — 바닐라 손 패스의 포즈(피격 · 걷기 흔들림 · 시선 지연이 곱해진 눈)와 제출기로 그린다.
    //   그래서 바닐라 손처럼 흔들리고, 셰이더팩의 손 프로그램을 탄다.
    //   scale(-1, -1, 1) 은 뿌리 행렬의 Z축 180° 를 되돌린다(World 의 setMatrices(cam …) 와 같은 수)
    //   → 파츠 좌표계 = 카메라 공간(픽셀 · +X 오른쪽 · +Y 위 · −Z 앞).
    //   ⚠ 이 포즈는 월드 좌표가 아니라 partToWorldMatrix 갱신을 끈다.
    public void firstPersonPartsRender(PoseStack stack, SubmitNodeCollector collector, Entity entity, int light, float tickDelta) {
        if (renderer == null || !loaded)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(this);
        FiguraMod.pushProfiler("firstPersonPartsRender");

        boolean prevAllowMatrixUpdate = renderer.allowMatrixUpdate;
        renderer.allowMatrixUpdate = false;
        renderer.entity = entity;

        // ★ 이 패스의 시각 · 투영을 남긴다 — 파츠의 손 패스 행렬(savedFirstPersonMat)을 화면 위치로 바꿀 때 쓴다(getFirstPersonScreenPos)
        //   26.4 — 손 패스 투영은 GameRenderer.hudProjection(render3dHud 가 이 패스 앞에 세운다). getMatrix 는 판 · 더러움 표시를 건드리므로
        //   같은 값(fov · 너비 · 높이)으로 따로 만든다 · x · y 만 쓰므로 깊이 꼴(역 Z · 0 ~ 1)은 상관없다
        net.minecraft.client.renderer.Projection hud = ((org.figuramc.figura.ducks.GameRendererAccessor) Minecraft.getInstance().gameRenderer).figura$getHudProjection();
        if (hud.height() > 0)
            fpProjection.setPerspective(hud.fov() * (float) (Math.PI / 180.0), hud.width() / hud.height(), Math.max(hud.zNear(), 0.01f), Math.max(hud.zFar(), 1f));
        fpRenderStamp = System.nanoTime();

        stack.pushPose();
        stack.scale(-1, -1, 1);
        renderer.setupRenderer(
            PartFilterScheme.FIRST_PERSON, collector, stack,
            tickDelta, light, 1f, OverlayTexture.NO_OVERLAY,
            false, false, 0
        );
        complexity.use(renderer.renderSpecialParts());
        stack.popPose();

        renderer.allowMatrixUpdate = prevAllowMatrixUpdate;

        FiguraMod.popProfiler(3);
    }

    /** HUD 부모 파츠 중 그 층(HudLevel)만 그린다 — FiguraHudRenderer 가 층마다 부른다 */
    public void hudRender(PoseStack stack, SubmitNodeCollector collector, Entity entity, float tickDelta, org.figuramc.figura.model.HudLevel level) {
        if (renderer == null || !loaded)
            return;
        renderer.hudLevelFilter = level;
        try {
            hudRender(stack, collector, entity, tickDelta);
        } finally {
            renderer.hudLevelFilter = null;
        }
    }

    public void hudRender(PoseStack stack, SubmitNodeCollector collector, Entity entity, float tickDelta) {
        if (renderer == null || !loaded)
            return;

        FiguraMod.pushProfiler(this);
        FiguraMod.pushProfiler("hudRender");

        stack.pushPose();
        stack.last().pose().scale(16, 16, -16);
        stack.last().normal().scale(1, 1, -1);

        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_FLAT);

        renderer.entity = entity;

        renderer.setupRenderer(
            PartFilterScheme.HUD, collector, stack,
            tickDelta, LightCoordsUtil.FULL_BRIGHT, 1f, OverlayTexture.NO_OVERLAY,
            false, false, 0
        );

        renderer.renderSpecialParts();
        collectHudPivotItems(entity);

        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
        stack.popPose();

        FiguraMod.popProfiler(2);
    }

    // HUD 손 아이템 피벗 — 자리와 GUI 표시 아이템을 모아 두기만 한다 · FiguraHudRenderer 가 파츠 뒤에 조명별로 그린다
    public record HudPivotItem(PoseStack.Pose pose, ItemStackRenderState item) {}
    public final List<HudPivotItem> hudPivotItems = new ArrayList<>();

    private void collectHudPivotItems(Entity entity) {
        hudPivotItems.clear();
        if (!(entity instanceof LivingEntity living))
            return;

        boolean rightMain = living.getMainArm() == HumanoidArm.RIGHT;
        collectHudPivotItem(ParentType.RightItemPivot, rightMain ? living.getMainHandItem() : living.getOffhandItem(), living);
        collectHudPivotItem(ParentType.LeftItemPivot, rightMain ? living.getOffhandItem() : living.getMainHandItem(), living);
    }

    private void collectHudPivotItem(ParentType pivot, ItemStack stack, LivingEntity owner) {
        if (stack.isEmpty())
            return;

        ItemStackRenderState item = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.GUI, owner.level(), owner, 0);
        if (item.isEmpty())
            return;

        pivotPartRender(pivot, poseStack -> {
            poseStack.scale(16f, 16f, 16f);
            hudPivotItems.add(new HudPivotItem(poseStack.last().copy(), item));
        });
    }

    // 1인칭 손 아이템 피벗 — 이번 프레임에 피벗이 그 손 아이템을 그렸나(바닐라 1인칭 손 아이템을 끈다 · ItemInHandRendererMixin)
    // ⚠ 1인칭 월드 패스(LevelRendererMixinFabric)가 매 프레임 먼저 끈다 — 손 패스보다 앞이라 같은 프레임에 맞는다
    public boolean fpPivotItemLeft, fpPivotItemRight;

    /**
     * 마지막 FirstPerson 패스 시각(System.nanoTime · 0 = 아직 없음)과 그 패스의 투영 — 26.4 바닐라 손 패스(hudProjection)와 같은 원근.
     * 파츠는 그 패스에서 그려질 때 같은 시각을 savedFirstPersonStamp 에 남긴다 → ModelPart:getFirstPersonScreenPos().
     */
    public long fpRenderStamp;
    public final org.joml.Matrix4f fpProjection = new org.joml.Matrix4f();

    /** 손 아이템을 그 손 피벗 자리에 제출한다(3인칭 ItemInHandLayerMixin 과 같은 자세) — 그렸으면 참 */
    public boolean submitPivotHandItem(ParentType pivot, ItemStackRenderState item, SubmitNodeCollector collector, int light, int outlineColor) {
        if (item == null || item.isEmpty())
            return false;

        return pivotPartRender(pivot, poseStack -> {
            poseStack.scale(16f, 16f, 16f);
            poseStack.rotateDegrees(Axis.XP, -90f);
            item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, pivotOutlineOr(outlineColor));
        });
    }

    public boolean skullRender(PoseStack stack, FiguraVertexConsumerProvider bufferProvider, int light, Direction direction, float yaw) {
        if (renderer == null || !loaded || !renderer.interceptRendersIntoFigura)
            return false;

        stack.pushPose();

        /*
        if (direction == null)
            stack.translate(0.5d, 0d, 0.5d);
        else
            stack.translate((0.5d - direction.getStepX() * 0.25d), 0.25d, (0.5d - direction.getStepZ() * 0.25d));

        stack.scale(-1f, -1f, 1f);
        */

        stack.rotateDegrees(Axis.YP, yaw);

        renderer.allowPivotParts = false;

        renderer.setupRenderer(
            PartFilterScheme.SKULL, bufferProvider, stack,
            1f, light, 1f, OverlayTexture.NO_OVERLAY,
            false, false
        );

        int comp = renderer.renderSpecialParts();
        complexity.use(comp);

        // head
        boolean bool = comp > 0 || headRender(stack, bufferProvider, light, true);

        renderer.allowPivotParts = true;
        stack.popPose();
        return bool;
    }

    public boolean skullRender(PoseStack stack, SubmitNodeCollector submitNodeCollector, int light, Direction direction, float yaw) {
        if (renderer == null || !loaded || !renderer.interceptRendersIntoFigura)
            return false;

        stack.pushPose();
        stack.rotateDegrees(Axis.YP, yaw);

        renderer.allowPivotParts = false;

        // 행렬 갱신 허락을 직전 패스에서 물려받지 않고 «레벨 렌더 안인가» 로 정한다 — 물려받으면 1인칭에서
        // 엔티티 속 스컬(아이템 디스플레이 · 액자 · 떨어진 아이템)의 partToWorldMatrix 가 지난 3인칭 값에 멈춘다
        // ⚠ GUI · 인벤토리 · 1인칭 손 아이템의 스컬은 이 밖이라 갱신하지 않는다 — 화면 좌표가 월드 위치를 오염시킨다
        boolean prevAllowMatrixUpdate = renderer.allowMatrixUpdate;
        renderer.allowMatrixUpdate = prevAllowMatrixUpdate || RenderUtils.inLevelPass;

        renderer.setupRenderer(
                PartFilterScheme.SKULL, submitNodeCollector, stack,
                1f, light, 1f, OverlayTexture.NO_OVERLAY,
                false, false, 0
        );

        int comp = renderer.renderSpecialParts();
        complexity.use(comp);

        boolean bool = comp > 0 || headRender(stack, submitNodeCollector, light, true);

        renderer.allowMatrixUpdate = prevAllowMatrixUpdate;
        renderer.allowPivotParts = true;
        stack.popPose();
        return bool;
    }

    public boolean headRender(PoseStack stack, FiguraVertexConsumerProvider bufferProvider, int light, boolean useComplexity) {
        if (renderer == null || !loaded)
            return false;

        boolean oldMat = renderer.allowMatrixUpdate;

        // pre render
        renderer.setupRenderer(
            PartFilterScheme.HEAD, bufferProvider, stack,
            1f, light, 1f, OverlayTexture.NO_OVERLAY,
            false, false
        );

        renderer.allowHiddenTransforms = false;
        renderer.allowMatrixUpdate = false;
        renderer.ignoreVanillaVisibility = true;

        // render
        int comp = renderer.render();
        if (useComplexity)
            complexity.use(comp);

        // pos render
        renderer.allowMatrixUpdate = oldMat;
        renderer.allowHiddenTransforms = true;
        renderer.ignoreVanillaVisibility = false;

        return comp > 0 && luaRuntime != null && !luaRuntime.vanilla_model.HEAD.checkVisible();
    }

    public boolean headRender(PoseStack stack, SubmitNodeCollector collector, int light, boolean useComplexity) {
        if (renderer == null || !loaded) return false;
        boolean oldMat = renderer.allowMatrixUpdate;

        renderer.setupRenderer(
            PartFilterScheme.HEAD, collector, stack,
            1f, light, 1f, OverlayTexture.NO_OVERLAY,
            false, false, 0
        );
        renderer.allowHiddenTransforms = false;
        renderer.allowMatrixUpdate = false;
        renderer.ignoreVanillaVisibility = true;

        int comp = renderer.render();
        if (useComplexity) complexity.use(comp);

        renderer.allowMatrixUpdate = oldMat;
        renderer.allowHiddenTransforms = true;
        renderer.ignoreVanillaVisibility = false;

        return comp > 0 && luaRuntime != null && !luaRuntime.vanilla_model.HEAD.checkVisible();
    }

    public boolean submitPortraitDraw(GuiGraphicsExtractor gui, Identifier fallback, int x, int y, int size, float modelScale, boolean upsideDown) {
        if (!Configs.AVATAR_PORTRAIT.value || renderer == null || !loaded)
            return false;

        // matrices
        Matrix3x2fStack pose = gui.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        //pose.scale(modelScale, modelScale * (upsideDown ? 1 : -1));
        pose.rotate(180f * (float) (Math.PI / 180.0));

        // scissors
        Vector2f pos = pose.transformPosition(new Vector2f());

        int x1 = (int) pos.x;
        int y1 = (int) pos.y;
        int x2 = (int) pos.x + size;
        int y2 = (int) pos.y + size;

        gui.pose().pushMatrix();
        gui.pose().identity();
        gui.enableScissor(x1, y1, x2, y2);
        gui.pose().popMatrix();


        // setup render
        pose.translate((float)(4d / 16d), (float) (upsideDown ? 0 : (8d / 16d)));


        var accessor = (GuiGraphicsExtractorAccessor)gui;
        FiguraPortraitRenderState state = new FiguraPortraitRenderState(this, fallback, modelScale, upsideDown, x1, y1, x2, y2, size, accessor.figura$getScissorStack().peek());
        gui.fill(x1, y1, x2, y2, -1);
        accessor.figura$getRenderState().addPicturesInPictureState(state);
        gui.pose().popMatrix();

        gui.disableScissor();

        // return
        return true;
    }

    public boolean renderHeadForPortrait(SubmitNodeCollector submitNodeCollector, PoseStack stack, int light, float modelScale, boolean upsideDown) {
        stack.pushPose();
        stack.scale(2, 2, 2); // i have no clue why it's exactly 2x smaller than it should be
        //stack.scale(modelScale, modelScale * (upsideDown ? 1 : -1), modelScale);
        renderer.allowPivotParts = false;

        UIHelper.paperdoll = true;
        UIHelper.dollScale = 16f;

        renderer.setupRenderer(
            PartFilterScheme.PORTRAIT, submitNodeCollector, stack,
            1f, light, 1f, OverlayTexture.NO_OVERLAY,
            false, false, 0
        );

        // render
        int comp = renderer.renderSpecialParts();
        boolean ret = comp > 0 || headRender(stack, submitNodeCollector, light, false);

        // after render
        stack.popPose();
        UIHelper.paperdoll = false;

        renderer.allowPivotParts = true;

        // return
        return ret;
    }

    public boolean renderArrow(PoseStack stack, SubmitNodeCollector collector, float delta, int light, int outlineColor) {
        if (renderer == null || !loaded)
            return false;

        stack.pushPose();
        Quaternionf quaternionf = Axis.XP.rotationDegrees(135f);
        Quaternionf quaternionf2 = Axis.YP.rotationDegrees(-90f);
        quaternionf.mul(quaternionf2);
        stack.rotate(quaternionf);

        renderer.setupRenderer(
            PartFilterScheme.ARROW, collector, stack,
            delta, light, 1f, OverlayTexture.NO_OVERLAY,
            false, false, outlineColor
        );

        int comp = renderer.renderSpecialParts();

        stack.popPose();
        return comp > 0;
    }

    public boolean renderTrident(PoseStack stack, SubmitNodeCollector collector, float delta, int light, int outlineColor) {
        if (renderer == null || !loaded)
            return false;

        stack.pushPose();
        Quaternionf quaternionf = Axis.ZP.rotationDegrees(90f);
        Quaternionf quaternionf2 = Axis.YP.rotationDegrees(90f);
        quaternionf.mul(quaternionf2);
        stack.rotate(quaternionf);

        renderer.setupRenderer(
            PartFilterScheme.TRIDENT, collector, stack,
            delta, light, 1f, OverlayTexture.NO_OVERLAY,
            false, false, outlineColor
        );

        int comp = renderer.renderSpecialParts();

        stack.popPose();
        return comp > 0;
    }

    public boolean isItemPart(FiguraModelPart modelPart) {
        return renderer != null && loaded && modelPart.parentType == ParentType.Item;
    }

    public boolean renderItem(PoseStack stack, SubmitNodeCollector collector, FiguraModelPart part, int light, int overlay) {
        if (!isItemPart(part))
            return false;

        stack.pushPose();
        stack.rotateDegrees(Axis.ZP, 180f);

        renderer.setupRenderer(
            PartFilterScheme.ITEM, collector, stack,
            1f, light, 1f, overlay,
            false, false, 0
        );

        renderer.itemToRender = part;

        int ret = renderer.renderSpecialParts();

        stack.popPose();
        return ret > 0;
    }

    public boolean figuraItemRendered(FiguraModelPart part) {
        if (!isItemPart(part))
            return false;
        // save current filter scheme, set it to item, get complexity, and then set it back
        PartFilterScheme partFilterScheme = renderer.currentFilterScheme;
        renderer.currentFilterScheme = PartFilterScheme.ITEM;
        renderer.itemToRender = part;
        int ret = renderer.getComplexity();
        renderer.currentFilterScheme = partFilterScheme;

        return ret > 0;
    }

    private static final PartCustomization PIVOT_PART_RENDERING_CUSTOMIZATION = new PartCustomization();
    public synchronized boolean pivotPartRender(ParentType parent, Consumer<PoseStack> consumer) {
        if (renderer == null || !loaded || !parent.isPivot)
            return false;

        Queue<FiguraRenderer.PivotTransform> queue = renderer.pivotCustomizations.computeIfAbsent(parent, p -> new ConcurrentLinkedQueue<>());

        // ★ 비었어도 «숨어서» 비었고 아바타가 스위치를 켰으면 참 — 부른 쪽이 바닐라 그리기를 끈다
        //   (손 아이템 피벗만 · renderer:setHiddenItemPivotsHideVanilla · 기본 꺼짐 = 원래 Figura)
        // ⚠ 기본으로 켜지 마라 — 피벗을 숨겨 바닐라 손 아이템을 쓰는 아바타가 있다(탤런트 customItem · 1.21.8 2026-12-03 실측)
        if (queue.isEmpty())
            return renderer.isPivotCulled(parent) || (luaRuntime != null && luaRuntime.renderer.hiddenItemPivotsHideVanilla && renderer.isPivotHidden(parent));

        int i = 0;
        while (!queue.isEmpty() && i++ < 1000) { // limit of 1000 pivot part renders, just in case something goes infinitely somehow
            FiguraRenderer.PivotTransform pivot = queue.poll();
            PIVOT_PART_RENDERING_CUSTOMIZATION.setPositionMatrix(pivot.pos());
            PIVOT_PART_RENDERING_CUSTOMIZATION.setNormalMatrix(pivot.normal());
            PIVOT_PART_RENDERING_CUSTOMIZATION.needsMatrixRecalculation = false;
            PoseStack stack = PIVOT_PART_RENDERING_CUSTOMIZATION.copyIntoGlobalPoseStack();
            currentPivotGlowColor = pivot.glowColor();
            try {
                consumer.accept(stack);
            } finally {
                currentPivotGlowColor = 0;
            }
        }

        queue.clear();
        return true;
    }

    // 지금 그리는 피벗의 발광색(ARGB · 0 = 없음) — pivotPartRender 가 콜백을 부르는 동안만 값이 있다(레이어 믹스인이 바깥선 색으로 쓴다)
    public int currentPivotGlowColor = 0;

    /** 바깥선 색 — 피벗 발광이 있으면 그 색, 없으면 원래 값(엔티티 바깥선 색) */
    public int pivotOutlineOr(int fallback) {
        return currentPivotGlowColor != 0 ? currentPivotGlowColor : fallback;
    }

    public void updateMatrices(EntityModel<?> entityModel, PoseStack stack) {
        if (renderer == null || !loaded)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(this);
        FiguraMod.pushProfiler("updateMatrices");

        renderer.pivotCustomizations.values().forEach(Queue::clear);
        renderer.vanillaModelData.update(entityModel);
        renderer.currentFilterScheme = PartFilterScheme.MODEL;
        renderer.setMatrices(stack);
        renderer.updateMatrices();

        FiguraMod.popProfiler(3);
    }


    // -- animations -- // 


    // 안 보이는 아바타의 애니 보간 건너뛰기(하네스 M96 O5 F4) — 프레임 번호는 MinecraftMixin.preTick 이 올린다
    public static long animFrame;
    private long lastDrawnFrame = Long.MIN_VALUE / 2;
    private boolean animDeferred, animApplied;

    public void applyAnimations() {
        animApplied = false;
        animDeferred = false;
        if (!loaded || scriptError)
            return;

        animation.reset(permissions.get(Permissions.ANIMATION_INST));

        // 지난 2 프레임 안 그려졌으면 시간만 흘리고 보간은 그릴 때(markDrawn) 한다
        if (animFrame - lastDrawnFrame > 2) {
            for (Animation animation : animations.values())
                AnimationPlayer.advance(animation);
            animDeferred = true;
            return;
        }
        applyChannels(true);
    }

    /** 렌더러가 이 아바타를 그리기 직전에 부른다 — 미룬 보간을 이 프레임 시간으로 한 번 */
    public void markDrawn() {
        lastDrawnFrame = animFrame;
        if (animDeferred) {
            animDeferred = false;
            applyChannels(false);
        }
    }

    private void applyChannels(boolean advance) {
        int animationsLimit = permissions.get(Permissions.BB_ANIMATIONS);
        int limit = animationsLimit;
        for (Animation animation : animations.values())
            limit = AnimationPlayer.tick(animation, limit, advance);
        animationComplexity = animationsLimit - limit;
        animApplied = true;

        if (limit <= 0) {
            noPermissions.add(Permissions.BB_ANIMATIONS);
        } else {
            noPermissions.remove(Permissions.BB_ANIMATIONS);
        }
    }

    public void clearAnimations() {
        if (!loaded || scriptError || !animApplied)
            return;

        for (Animation animation : animations.values())
            AnimationPlayer.clear(animation);
    }

    // -- functions -- // 

    /**
     * We should call this whenever an avatar is no longer reachable!
     * It free()s all the CachedType used inside the avatar, and also
     * closes the native texture resources.
     * also closes and stops this avatar sounds
     */
    private volatile boolean cleaned = false;

    public void clean() {
        cleaned = true;
        if (renderer != null)
            renderer.invalidate();
        org.figuramc.figura.gui.FiguraPortraitRenderer.release(this);

        // 자기 몸 표시(충돌 상자 · 달리기 먼지)를 바닐라로 — host:setBoundingBoxScale · setSprintParticles
        org.figuramc.figura.utils.HostBody.release(this);
        // 바닐라 조작 화면에 비춘 키를 뗀다(newKeybind 넷째 인자 · 0.1.6.31)
        org.figuramc.figura.lua.api.keybind.VanillaMirrors.detachAll(this);

        clearSounds();
        customSoundData.clear();
        clearParticles();
        closeBuffers();
        closeStreams();

        events.clear();
    }

    public void clearSounds() {
        SoundAPI.getSoundEngine().figura$stopSound(owner, null);
        if (SoundAPI.getSoundEngine().figura$isEngineActive()) {
            for (SoundBuffer value : customSounds.values())
                value.releaseAlBuffer();
        }
    }

    public void closeBuffers() {
        for (FiguraBuffer buffer :
                openBuffers) {
            if (!buffer.isClosed()) {
                try {
                    buffer.baseClose();
                } catch (Exception ignored) {}
            }
        }
        openBuffers.clear();
    }

    public void closeStreams() {
        for (FiguraInputStream stream :
                new ArrayList<>(openInputStreams)) {
            try {
                stream.close();
            } catch (IOException ignored) {
            }
        }
        openInputStreams.clear();

        for (FiguraOutputStream stream :
                new ArrayList<>(openOutputStreams)) {
            try {
                stream.close();
            } catch (IOException ignored) {
            }
        }
        openOutputStreams.clear();
    }

    public void clearParticles() {
        ParticleAPI.getParticleEngine().figura$clearParticles(owner);
    }

    private void computeContentFingerprint() {
        try {
            org.figuramc.figura.utils.AvatarFingerprint fp = org.figuramc.figura.utils.AvatarFingerprint.of(nbt);
            contentHash = fp.hash;
            contentSize = fp.size;
        } catch (Exception e) {
            FiguraMod.LOGGER.warn("Failed to generate content fingerprint for model " + this.name, e);
        }
    }

    private int getFileSize() {
        try {
            // get size
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            NbtIo.writeCompressed(nbt, baos);
            return baos.size();
        } catch (Exception e) {
            FiguraMod.LOGGER.warn("Failed to generate file size for model " + this.name, e);
            return 0;
        }
    }

    private int getVersionStatus() {
        // avatar.json 에 판이 없으면 올린 쪽 포크 판(0.1.6.21 꼴)이 찍힌다 — 넷째 자리를 떼고 견준다(COMPARE_VERSION 과 같은 기준)
        Version v = version == null ? null : FiguraMod.stripForkNumber(version);
        if (v == null)
            return 0;
        return v.compareTo(FiguraMod.COMPARE_VERSION);
    }

    // -- loading -- // 

    private void createLuaRuntime() {
        if (!nbt.contains("scripts"))
            return;

        Map<String, String> scripts = new HashMap<>();
        CompoundTag scriptsNbt = nbt.getCompoundOrEmpty("scripts");
        for (String s : scriptsNbt.keySet())
            scripts.put(PathUtils.computeSafeString(s), new String(scriptsNbt.getByteArray(s).orElse(new byte[0]), StandardCharsets.UTF_8));

        CompoundTag metadata = nbt.getCompoundOrEmpty("metadata");

        ListTag autoScripts;
        if (metadata.contains("autoScripts"))
            autoScripts = metadata.getListOrEmpty("autoScripts");
        else
            autoScripts = null;

        FiguraLuaRuntime runtime = new FiguraLuaRuntime(this, scripts);
        if (renderer != null && renderer.root != null)
            runtime.setGlobal("models", renderer.root);

        init.reset(permissions.get(Permissions.INIT_INST));
        runtime.setInstructionLimit(init.remaining);

        events.offer(() -> {
            if (runtime.init(autoScripts))
                init.use(runtime.getInstructions());
        });
    }

    private void loadAnimations() {
        if (!nbt.contains("animations"))
            return;

        ArrayList<String> autoAnims = new ArrayList<>();
        CompoundTag metadata = nbt.getCompoundOrEmpty("metadata");
        if (metadata.contains("autoAnims")) {
            for (Tag name : metadata.getListOrEmpty("autoAnims"))
                autoAnims.add(name.asString().orElse(""));
        }

        ListTag root = nbt.getListOrEmpty("animations");
        for (int i = 0; i < root.size(); i++) {
            try {
                CompoundTag animNbt = root.getCompoundOrEmpty(i);

                if (!animNbt.contains("mdl") || !animNbt.contains("name"))
                    continue;

                String mdl = animNbt.getStringOr("mdl", "");
                String name = animNbt.getStringOr("name", "");
                Animation.LoopMode loop = Animation.LoopMode.ONCE;
                if (animNbt.contains("loop")) {
                    try {
                        loop = Animation.LoopMode.valueOf(animNbt.getStringOr("loop", "").toUpperCase(Locale.US));
                    } catch (Exception ignored) {}
                }

                Animation animation = new Animation(this,
                        mdl, name, loop,
                        animNbt.contains("ovr") && animNbt.getBooleanOr("ovr", false),
                        animNbt.contains("len") ? animNbt.getFloatOr("len", 0.0f) : 0f,
                        animNbt.contains("off") ? animNbt.getFloatOr("off", 0.0f) : 0f,
                        animNbt.contains("bld") ? animNbt.getFloatOr("bld", 0.0f) : 1f,
                        animNbt.contains("sdel") ? animNbt.getFloatOr("sdel", 0.0f) : 0f,
                        animNbt.contains("ldel") ? animNbt.getFloatOr("ldel", 0.0f) : 0f
                );

                if (animNbt.contains("code")) {
                    for (Tag code : animNbt.getListOrEmpty("code")) {
                        CompoundTag compound = (CompoundTag) code;
                        animation.newCode(compound.getFloatOr("time", 0.0f), compound.getStringOr("src", ""));
                    }
                }

                animations.put(i, animation);

                if (autoAnims.contains(mdl + "." + name))
                    animation.play();
            } catch (Exception ignored) {}
        }
    }

    private void loadCustomSounds() {
        if (!nbt.contains("sounds"))
            return;

        CompoundTag root = nbt.getCompoundOrEmpty("sounds");
        for (String key : root.keySet()) {
            try {
                loadSound(key, root.getByteArray(key).orElse(new byte[0]));
            } catch (Exception e) {
                FiguraMod.LOGGER.warn("Failed to load custom sound \"" + key + "\"", e);
            }
        }
    }

    public void loadSound(String name, byte[] data) throws Exception {
        customSoundData.put(name, data);

        if (SoundAPI.getSoundEngine().figura$isEngineActive()) {
            try (ByteArrayInputStream inputStream = new ByteArrayInputStream(data); JOrbisAudioStream oggAudioStream = new JOrbisAudioStream(inputStream)) {
                SoundBuffer sound = new SoundBuffer(oggAudioStream.readAll(), oggAudioStream.getFormat());
                this.customSounds.put(name, sound);
            }
        } else {
            FiguraMod.LOGGER.error("Sound is not supported or enabled on this system but a custom sound tried to load anyway, scripts may break.");
        }
    }

    public void reloadCustomSounds() {
        customSoundData.forEach((name, data) -> {
            try {
                loadSound(name, data);
            } catch (Exception e) {
                FiguraMod.LOGGER.warn("Failed to reload custom sound \"" + name + "\"", e);
            }
        });
    }

    public FiguraTexture registerTexture(String name, NativeImage image, boolean ignoreSize) {
        int max = permissions.get(Permissions.TEXTURE_SIZE);
        if (!ignoreSize && (image.getWidth() > max || image.getHeight() > max)) {
            noPermissions.add(Permissions.TEXTURE_SIZE);
            throw new LuaError("Texture exceeded max size of " + max + " x " + max + " resolution, got " + image.getWidth() + " x " + image.getHeight());
        }

        FiguraTexture oldText = renderer.customTextures.get(name);
        if (oldText != null)
            oldText.unload();

        if (renderer.customTextures.size() > TextureAPI.TEXTURE_LIMIT)
            throw new LuaError("Maximum amount of textures reached!");

        FiguraTexture texture = new FiguraTexture(this, name, image);
        renderer.customTextures.put(name, texture);
        return texture;
    }

    public static class Instructions {

        public int max, remaining;
        private int currPre, currPost;
        public int pre, post;
        private boolean inverted;

        public Instructions(int remaining) {
            reset(remaining);
        }

        public Instructions post() {
            inverted = true;
            return this;
        }

        public int getTotal() {
            return pre + post;
        }

        public void reset(int remaining) {
            this.max = this.remaining = remaining;
            currPre = currPost = 0;
        }

        public void use(int amount) {
            remaining -= amount;

            if (!inverted) {
                currPre += amount;
                pre = currPre;
            } else {
                currPost += amount;
                post = currPost;
                inverted = false;
            }
        }
    }
}
