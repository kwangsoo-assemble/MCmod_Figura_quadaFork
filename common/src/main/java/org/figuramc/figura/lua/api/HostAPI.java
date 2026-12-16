package org.figuramc.figura.lua.api;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.config.Configs;
import org.figuramc.figura.ducks.GuiMessageAccessor;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.api.entity.EntityAPI;
import org.figuramc.figura.lua.api.world.ItemStackAPI;
import org.figuramc.figura.lua.docs.LuaFieldDoc;
import org.figuramc.figura.lua.docs.LuaMethodDoc;
import org.figuramc.figura.lua.docs.LuaMethodOverload;
import org.figuramc.figura.lua.docs.LuaTypeDoc;
import org.figuramc.figura.math.vector.FiguraVec2;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.mixin.LivingEntityAccessor;
import org.figuramc.figura.mixin.input.KeyMappingAccessor;
import org.figuramc.figura.mixin.gui.ChatComponentAccessor;
import org.figuramc.figura.mixin.gui.ChatScreenAccessor;
import org.figuramc.figura.model.rendering.texture.FiguraTexture;
import org.figuramc.figura.utils.ColorUtils;
import org.figuramc.figura.utils.EntityUtils;
import org.figuramc.figura.utils.HostBody;
import org.figuramc.figura.utils.LuaUtils;
import org.figuramc.figura.utils.TextUtils;
import org.luaj.vm2.LuaError;

import java.util.*;

@LuaWhitelist
@LuaTypeDoc(
        name = "HostAPI",
        value = "host"
)
public class HostAPI {

    private final Avatar owner;
    private final boolean isHost;
    private final Minecraft minecraft;

    @LuaWhitelist
    @LuaFieldDoc("host.unlock_cursor")
    public boolean unlockCursor = false;
    public Integer chatColor;

    public HostAPI(Avatar owner) {
        this.owner = owner;
        this.minecraft = Minecraft.getInstance();
        this.isHost = owner.isHost;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.is_host")
    public boolean isHost() {
        return isHost;
    }

    @LuaWhitelist
    @LuaMethodDoc(value = "host.is_cursor_unlocked")
    public boolean isCursorUnlocked() {
        return unlockCursor;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = Boolean.class,
                    argumentNames = "boolean"
            ),
            value = "host.set_unlock_cursor")
    public HostAPI setUnlockCursor(boolean bool) {
        unlockCursor = bool;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "timesData"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class, Integer.class},
                            argumentNames = {"fadeInTime", "stayTime", "fadeOutTime"}
                    )
            },
            aliases = "titleTimes",
            value = "host.set_title_times"
    )
    public HostAPI setTitleTimes(Object x, Double y, Double z) {
        if (!isHost()) return this;
        FiguraVec3 times = LuaUtils.parseVec3("setTitleTimes", x, y, z);
        this.minecraft.gui.hud.setTimes((int) times.x, (int) times.y, (int) times.z);
        return this;
    }

    @LuaWhitelist
    public HostAPI titleTimes(Object x, Double y, Double z) {
        return setTitleTimes(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("host.clear_title")
    public HostAPI clearTitle() {
        if (isHost())
            this.minecraft.gui.hud.clearTitles();
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "text"
            ),
            aliases = "title",
            value = "host.set_title"
    )
    public HostAPI setTitle(@LuaNotNil String text) {
        if (isHost())
            this.minecraft.gui.hud.setTitle(TextUtils.tryParseJson(text));
        return this;
    }

    @LuaWhitelist
    public HostAPI title(@LuaNotNil String text) {
        return setTitle(text);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "text"
            ),
            aliases = "subtitle",
            value = "host.set_subtitle"
    )
    public HostAPI setSubtitle(@LuaNotNil String text) {
        if (isHost())
            this.minecraft.gui.hud.setSubtitle(TextUtils.tryParseJson(text));
        return this;
    }

    @LuaWhitelist
    public HostAPI subtitle(@LuaNotNil String text) {
        return setSubtitle(text);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = String.class,
                            argumentNames = "text"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {String.class, boolean.class},
                            argumentNames = {"text", "animated"}
                    )
            },
            aliases = "actionbar",
            value = "host.set_actionbar"
    )
    public HostAPI setActionbar(@LuaNotNil String text, boolean animated) {
        if (isHost())
            this.minecraft.gui.hud.setOverlayMessage(TextUtils.tryParseJson(text), animated);
        return this;
    }

    @LuaWhitelist
    public HostAPI actionbar(@LuaNotNil String text, boolean animated) {
        return setActionbar(text, animated);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "message"
            ),
            value = "host.send_chat_message"
    )
    public HostAPI sendChatMessage(@LuaNotNil String message) {
        if (!isHost() || !Configs.CHAT_MESSAGES.value) return this;
        ClientPacketListener connection = this.minecraft.getConnection();
        if (connection != null) connection.sendChat(message);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "command"
            ),
            value = "host.send_chat_command"
    )
    public HostAPI sendChatCommand(@LuaNotNil String command) {
        if (!isHost() || !Configs.CHAT_MESSAGES.value) return this;
        ClientPacketListener connection = this.minecraft.getConnection();
        if (connection != null) connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "message"
            ),
            value = "host.append_chat_history"
    )
    public HostAPI appendChatHistory(@LuaNotNil String message) {
        if (isHost())
            this.minecraft.gui.hud.getChat().addRecentChat(message);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = Integer.class,
                    argumentNames = "index"
            ),
            value = "host.get_chat_message"
    )
    public Map<String, Object> getChatMessage(int index) {
        if (!isHost())
            return null;

        index--;
        List<GuiMessage> messages = ((ChatComponentAccessor) this.minecraft.gui.hud.getChat()).getAllMessages();
        if (index < 0 || index >= messages.size())
            return null;

        GuiMessage message = messages.get(index);
        Map<String, Object> map = new HashMap<>();

        map.put("addedTime", message.addedTime());
        TextUtils.allowScriptEvents = true;
        map.put("message", message.content().getString());
        map.put("json", message.content());
        TextUtils.allowScriptEvents = false;
        map.put("backgroundColor", ((GuiMessageAccessor) (Object) message).figura$getColor());

        return map;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = Integer.class,
                            argumentNames = "index"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, String.class},
                            argumentNames = {"index", "newMessage"}
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, String.class, FiguraVec3.class},
                            argumentNames = {"index", "newMessage", "backgroundColor"}
                    )
            },
            value = "host.set_chat_message")
    public HostAPI setChatMessage(int index, String newMessage, FiguraVec3 backgroundColor) {
        if (!isHost()) return this;

        index--;
        List<GuiMessage> messages = ((ChatComponentAccessor) this.minecraft.gui.hud.getChat()).getAllMessages();
        if (index < 0 || index >= messages.size())
            return this;

        if (newMessage == null)
            messages.remove(index);
        else {
            GuiMessage old = messages.get(index);
            GuiMessage neww = new GuiMessage(this.minecraft.gui.hud.getGuiTicks(), TextUtils.tryParseJson(newMessage), null, old.source(), GuiMessageTag.chatModified(old.content().getString()));
            messages.set(index, neww);
            ((GuiMessageAccessor) (Object) neww).figura$setColor(backgroundColor != null ? ColorUtils.rgbToInt(backgroundColor) : ((GuiMessageAccessor) (Object) old).figura$getColor());
        }

        this.minecraft.gui.hud.getChat().rescaleChat();
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload,
                    @LuaMethodOverload(
                            argumentTypes = Boolean.class,
                            argumentNames = "offhand"
                    )
            },
            value = "host.swing_arm"
    )
    public HostAPI swingArm(boolean offhand) {
        if (isHost() && this.minecraft.player != null)
            this.minecraft.player.swing(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = String.class,
                            argumentNames = "slot"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = Integer.class,
                            argumentNames = "slot"
                    )
            },
            value = "host.get_slot"
    )
    public ItemStackAPI getSlot(@LuaNotNil Object slot) {
        if (!isHost()) return null;
        Entity e = this.owner.luaRuntime.getUser();
        if (e == null || !e.isAlive())
            return ItemStackAPI.verify(ItemStack.EMPTY);
        SlotAccess slotAccess = e.getSlot(LuaUtils.parseSlot(slot, null));
        return ItemStackAPI.verify(slotAccess.get());
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "slot"),
                    @LuaMethodOverload(argumentTypes = Integer.class, argumentNames = "slot"),
                    @LuaMethodOverload(argumentTypes = {String.class, String.class}, argumentNames = {"slot", "item"}),
                    @LuaMethodOverload(argumentTypes = {Integer.class, ItemStackAPI.class}, argumentNames = {"slot", "item"})
            },
            value = "host.set_slot"
    )
    public HostAPI setSlot(@LuaNotNil Object slot, Object item) {
        if (!isHost() || (slot == null && item == null) || this.minecraft.gameMode == null || this.minecraft.player == null || !this.minecraft.gameMode.getPlayerMode().isCreative())
            return this;

        Inventory inventory = this.minecraft.player.getInventory();

        int index = LuaUtils.parseSlot(slot, inventory);
        ItemStack stack = LuaUtils.parseItemStack("setSlot", item);

        inventory.setItem(index, stack);
        this.minecraft.gameMode.handleCreativeModeItemAdd(stack, index + 36);

        return this;
    }

    @LuaWhitelist
    public HostAPI setBadge(int index, boolean value, boolean pride) {
        if (!isHost()) return this;
        if (!FiguraMod.debugModeEnabled())
            throw new LuaError("Congrats, you found this debug easter egg!");

        Pair<BitSet, BitSet> badges = AvatarManager.getBadges(owner.owner);
        if (badges == null)
            return this;

        BitSet set = pride ? badges.getFirst() : badges.getSecond();
        set.set(index, value);
        return this;
    }

    @LuaWhitelist
    public HostAPI badge(int index, boolean value, boolean pride) {
        return setBadge(index, value, pride);
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_chat_color")
    public Integer getChatColor() {
        return isHost() ? this.chatColor : null;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "color"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"r", "g", "b"}
                    )
            },
            aliases = "chatColor",
            value = "host.set_chat_color"
    )
    public HostAPI setChatColor(Object x, Double y, Double z) {
        if (isHost()) this.chatColor = x == null ? null : ColorUtils.rgbToInt(LuaUtils.parseVec3("setChatColor", x, y, z));
        return this;
    }

    @LuaWhitelist
    public HostAPI chatColor(Object x, Double y, Double z) {
        return setChatColor(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_chat_text")
    public String getChatText() {
        if (isHost() && this.minecraft.gui.screen() instanceof ChatScreen chat)
            return ((ChatScreenAccessor) chat).getInput().getValue();

        return null;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "text"
            ),
            aliases = "chatText",
            value = "host.set_chat_text"
    )
    public HostAPI setChatText(@LuaNotNil String text) {
        if (isHost() && Configs.CHAT_MESSAGES.value && this.minecraft.gui.screen() instanceof ChatScreen chat)
            ((ChatScreenAccessor) chat).getInput().setValue(text);
        return this;
    }

    @LuaWhitelist
    public HostAPI chatText(@LuaNotNil String text) {
        return setChatText(text);
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_screen")
    public String getScreen() {
        if (!isHost() || this.minecraft.gui.screen() == null)
            return null;
        return this.minecraft.gui.screen().getClass().getName();
    }

    // 열린 화면 제목 — 상자 · 덫상자의 이름(CustomName)은 클라 블록 엔티티 NBT 로 안 오고 «화면 열기» 제목으로만 온다
    @LuaWhitelist
    @LuaMethodDoc("host.get_screen_title")
    public String getScreenTitle() {
        if (!isHost() || this.minecraft.gui.screen() == null)
            return null;
        return this.minecraft.gui.screen().getTitle().getString();  // 26.4 — 열린 화면은 Gui 가 든다
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_screen_slot_count")
    public Integer getScreenSlotCount() {
        if (isHost() && this.minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen)
            return screen.getMenu().slots.size();
        return null;
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = {
            @LuaMethodOverload(argumentTypes = String.class, argumentNames = "slot"),
            @LuaMethodOverload(argumentTypes = Integer.class, argumentNames = "slot")
    }, value = "host.get_screen_slot")
    public ItemStackAPI getScreenSlot(@LuaNotNil Object slot) {
        if (!isHost() || !(this.minecraft.gui.screen() instanceof AbstractContainerScreen<?> screen))
            return null;

        NonNullList<Slot> slots = screen.getMenu().slots;
        int index = LuaUtils.parseSlot(slot, null);
        if (index < 0 || index >= slots.size())
            return null;
        return ItemStackAPI.verify(slots.get(index).getItem());
    }

    @LuaWhitelist
    @LuaMethodDoc("host.is_chat_open")
    public boolean isChatOpen() {
        return isHost() && this.minecraft.gui.screen() instanceof ChatScreen;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.is_container_open")
    public boolean isContainerOpen() {
        return isHost() && this.minecraft.gui.screen() instanceof AbstractContainerScreen;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "name"
            ),
            value = "host.screenshot")
    public FiguraTexture screenshot(@LuaNotNil String name) {
        if (!isHost())
            return null;

        // manually recreate screenshot logic to get around the main thread screenshot saving
        RenderTarget renderTarget = this.minecraft.gameRenderer.mainRenderTarget();
        GpuTexture gpuTexture = renderTarget.getColorTexture();
        int width = renderTarget.width;
        int height = renderTarget.height;
        NativeImage nativeImage = new NativeImage(width, height, false);
        // 먼저 등록 — 펜스가 끝나기 전에 첫 그리기가 올려도 끝나면 update() 로 다시 올린다
        FiguraTexture registered = owner.luaRuntime.texture.register(name, nativeImage, true);
        GpuBuffer gpuBuffer = RenderSystem.getDevice()
                .createBuffer(() -> "Figura Screenshot buffer", 9, (long) width * height * gpuTexture.getFormat().blockSize());
        RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(gpuTexture, gpuBuffer, 0L, 0);
        RenderSystem.queueFencedTask(() -> {
            try (GpuBufferSlice.MappedView readView = gpuBuffer.map(true, false)) {
                if (registered == null || !registered.isClosed()) {
                    for (int k = 0; k < height; k++) {
                        for (int l = 0; l < width; l++) {
                            int m = readView.data().getInt((l + k * width) * gpuTexture.getFormat().blockSize());
                            nativeImage.setPixelABGR(l, height - k - 1, m | 0xFF000000);
                        }
                    }
                    if (registered != null)
                        registered.update();
                }
            }
            gpuBuffer.close();
        });
        return registered;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.is_avatar_uploaded")
    public boolean isAvatarUploaded() {
        return isHost() && AvatarManager.localUploaded;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_status_effects")
    public List<Map<String, Object>> getStatusEffects() {
        List<Map<String, Object>> list = new ArrayList<>();

        LocalPlayer player = this.minecraft.player;
        if (!isHost() || player == null)
            return list;

        for (MobEffectInstance effect : player.getActiveEffects()) {
            Map<String, Object> map = new HashMap<>();
            map.put("name", effect.getEffect().getRegisteredName());
            map.put("amplifier", effect.getAmplifier());
            map.put("duration", effect.getDuration());
            map.put("visible", effect.isVisible());

            list.add(map);
        }

        return list;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_clipboard")
    public String getClipboard() {
        return isHost() ? this.minecraft.keyboardHandler.getClipboard() : null;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "text"
            ),
            aliases = "clipboard",
            value = "host.set_clipboard")
    public HostAPI setClipboard(@LuaNotNil String text) {
        if (isHost()) this.minecraft.keyboardHandler.setClipboard(text);
        return this;
    }

    @LuaWhitelist
    public HostAPI clipboard(@LuaNotNil String text) {
        return setClipboard(text);
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_attack_charge")
    public float getAttackCharge() {
        LocalPlayer player = this.minecraft.player;
        if (isHost() && player != null)
            return player.getAttackStrengthScale(0f);
        return 0f;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.is_jumping")
    public boolean isJumping() {
        LocalPlayer player = this.minecraft.player;
        if (isHost() && player != null)
            return ((LivingEntityAccessor) player).figura$isJumping();
        return false;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.is_flying")
    public boolean isFlying() {
        LocalPlayer player = this.minecraft.player;
        if (isHost() && player != null)
            return player.getAbilities().flying;
        return false;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_reach_distance")
    public double getReachDistance() {
        return this.minecraft.gameMode == null ? 0 : this.minecraft.player.blockInteractionRange();
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_air")
    public int getAir() {
        LocalPlayer player = this.minecraft.player;
        if (isHost() && player != null)
            return player.getAirSupply();
        return 0;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_pick_block")
    public Object[] getPickBlock() {
        return isHost() ? LuaUtils.parseBlockHitResult(minecraft.hitResult) : null;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_pick_entity")
    public EntityAPI<?> getPickEntity() {
        return isHost() && minecraft.crosshairPickEntity != null ? EntityAPI.wrap(minecraft.crosshairPickEntity) : null;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.is_chat_verified")
    public boolean isChatVerified() {
        if (!isHost()) return false;
        ClientPacketListener connection = this.minecraft.getConnection();
        PlayerInfo playerInfo = connection != null ? connection.getPlayerInfo(owner.owner) : null;
        return playerInfo != null && playerInfo.hasVerifiableChat();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "string"),
            },
            value = "host.write_to_log"
    )
    public void writeToLog(@LuaNotNil String string) {
        if (!isHost()) return;
        FiguraMod.LOGGER.info("[FIGURA/LUA] -- " + string);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "string"),
            },
            value = "host.warn_to_log"
    )
    public void warnToLog(@LuaNotNil String string) {
        if (!isHost()) return;
        FiguraMod.LOGGER.warn("[FIGURA/LUA] -- " + string);
    }

    // ════ 몸 조종 · 몸 상태 (0.1.6.27 · 하네스 M90 S2 — SillyPlugin 쓰임 기능을 코어로 · 이름은 SillyPlugin 그대로) ════
    // 치트 게이트(설정 CHEATS · MOTD 옵트아웃)는 없다(🙋 결정). 호스트 아님은 막는다 — 남의 아바타가 내 몸을 움직이면 안 된다(아무 일도 안 한다).
    // 몸 상태 값은 여기 두고 믹스인(mixin/host/)이 HostBody.host() 로 «살아 있는 호스트 아바타» 의 것만 읽는다 —
    //   아바타가 내려가거나 오류 · 패닉이면 저절로 바닐라다. 엔티티 값을 직접 바꾸지 않아 되돌릴 일이 없다.
    // 예외: 충돌 상자 · 달리기 먼지 · 몸 회전 · 속도 읽기는 «자기가 입힌 몸» 표시라 보는 모든 클라에서 돈다(SillyPlugin 그대로).

    /** 중력 덮개 — null = 바닐라 · false = 중력 없음 */
    public Boolean gravity;
    /** 마찰 덮개 — null = 바닐라 · false = 마찰 버림(LivingEntity.shouldDiscardFriction) */
    public Boolean friction;
    /** 블록 미끄럼 값 덮개(Block.getFriction · 바닐라 기본 0.6 · 얼음 0.98) — null = 바닐라 */
    public Float frictionValue;
    /** 날기 허용 덮개 — null = 바닐라(능력치) */
    public Boolean mayFly;
    public boolean noclip = false;
    public boolean entityCollisions = true;
    public boolean swimAllowed = true;
    // 입력 막기 · 강제(0.1.6.30 · M91 S1) — 믹스인은 HostBody.controlHost() 로 읽는다(관전 보호 포함)
    public boolean movementAllowed = true;
    public boolean sprintAllowed = true;
    public boolean sneakAllowed = true;
    public boolean jumpAllowed = true;
    public boolean glideAllowed = true;
    public boolean forcedSneak = false;
    /** 엎드리기 강제(0.1.6.34 · M91 S5) — 땅 = 기어가기 자세 · 물 = 수영 */
    public boolean forcedProne = false;
    public boolean hotbarAllowed = true;
    public boolean offhandSwapAllowed = true;
    /** 시점 강제 — null = 바닐라(F5 로 바꿀 수 있다) */
    public net.minecraft.client.CameraType forcedCamera;
    public final HostBody.Channel handBob = new HostBody.Channel();
    public final HostBody.Channel handSway = new HostBody.Channel();
    // 카메라 걸음 흔들림 · 피격 기울기 · 시야각 효과 배율(0.1.6.32 · M91 S3)
    public final HostBody.Channel cameraBob = new HostBody.Channel();
    public final HostBody.Channel hurtShake = new HostBody.Channel();
    public final HostBody.Channel fovEffect = new HostBody.Channel();
    /** 내 클라에서 내 몸에만 거는 속성 덮개(0.1.6.33 · M91 S4) — 서버 값은 그대로 · 예측 · 연출용 */
    public final java.util.Map<net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>, Double> attributeOverrides = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean isVectorOkay(FiguraVec3 vec) {
        return vec.notNaN() && Double.isFinite(vec.x) && Double.isFinite(vec.y) && Double.isFinite(vec.z);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = FiguraVec3.class, argumentNames = "velocity"),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class, Double.class}, argumentNames = {"x", "y", "z"})
            },
            value = "host.set_velocity"
    )
    public HostAPI setVelocity(Object x, Double y, Double z) {
        LocalPlayer player = this.minecraft.player;
        if (!isHost() || player == null) return this;
        Vec3 cur = player.getDeltaMovement();
        FiguraVec3 vel = LuaUtils.parseVec3("setVelocity", x, y, z, cur.x, cur.y, cur.z);
        if (isVectorOkay(vel))
            player.setDeltaMovement(vel.asVec3());
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_delta_movement")
    public FiguraVec3 getDeltaMovement() {
        // 자기 몸의 지금 속도 — 남의 아바타에서는 그 사람 엔티티(내 화면의 값 · 대개 0 근처)
        Entity entity = isHost() ? this.minecraft.player : EntityUtils.getEntityByUUID(owner.owner);
        return entity == null ? FiguraVec3.of() : FiguraVec3.fromVec3(entity.getDeltaMovement());
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = FiguraVec3.class, argumentNames = "pos"),
                    @LuaMethodOverload(argumentTypes = {FiguraVec3.class, Boolean.class}, argumentNames = {"pos", "sendPacket"}),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class, Double.class}, argumentNames = {"x", "y", "z"}),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class, Double.class, Boolean.class}, argumentNames = {"x", "y", "z", "sendPacket"})
            },
            value = "host.set_pos"
    )
    public HostAPI setPos(@LuaNotNil Object x, Object y, Double z, Boolean w) {
        LocalPlayer player = this.minecraft.player;
        if (!isHost() || player == null) return this;
        Vec3 cur = player.position();
        FiguraVec3 pos;
        boolean sendPacket;
        if (x instanceof FiguraVec3 vec) {
            pos = vec.copy();
            sendPacket = Boolean.TRUE.equals(y);
        } else {
            pos = LuaUtils.parseVec3("setPos", x, y instanceof Number n ? n : null, z, cur.x, cur.y, cur.z);
            sendPacket = Boolean.TRUE.equals(w);
        }
        if (!isVectorOkay(pos)) return this;
        if (sendPacket) {
            // 위치 패킷만 보낸다(내 화면의 몸은 서버 답을 기다린다) — ⚠ 서버 이동 검사에 걸리면 되돌려진다
            ClientPacketListener connection = this.minecraft.getConnection();
            if (connection != null)
                connection.send(new ServerboundMovePlayerPacket.Pos(pos.x, pos.y, pos.z, player.onGround(), player.horizontalCollision));
        } else {
            player.setPos(pos.x, pos.y, pos.z);
        }
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = FiguraVec2.class, argumentNames = "rot"),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"x", "y"})
            },
            value = "host.set_rot"
    )
    public HostAPI setRot(@LuaNotNil Object x, Double y) {
        LocalPlayer player = this.minecraft.player;
        if (!isHost() || player == null) return this;
        FiguraVec2 rot = LuaUtils.parseVec2("setRot", x, y, player.getXRot(), player.getYRot());
        if (!Double.isNaN(rot.x) && !Double.isNaN(rot.y) && Double.isFinite(rot.x) && Double.isFinite(rot.y)) {
            player.setXRot((float) rot.x);
            player.setYRot((float) rot.y);
        }
        return this;
    }

    /** 내가 조종하는 탈것(맨 아래 탈것 · 이 클라가 움직임을 정함) · 아니면 null */
    private Entity controlledVehicle() {
        LocalPlayer player = this.minecraft.player;
        if (!isHost() || player == null)
            return null;
        Entity root = player.getRootVehicle();
        return root == player || !root.isLocalInstanceAuthoritative() ? null : root;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = FiguraVec3.class, argumentNames = "velocity"),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class, Double.class}, argumentNames = {"x", "y", "z"})
            },
            value = "host.set_vehicle_velocity"
    )
    public boolean setVehicleVelocity(Object x, Double y, Double z) {
        // 0.1.6.35 · M91 S6 — 배 · 말은 자기 tick 이 속도를 다시 셈한다 → 매 틱 부른다
        Entity vehicle = controlledVehicle();
        if (vehicle == null) return false;
        Vec3 cur = vehicle.getDeltaMovement();
        FiguraVec3 vel = LuaUtils.parseVec3("setVehicleVelocity", x, y, z, cur.x, cur.y, cur.z);
        if (!isVectorOkay(vel)) return false;
        vehicle.setDeltaMovement(vel.asVec3());
        return true;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = FiguraVec3.class, argumentNames = "pos"),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class, Double.class}, argumentNames = {"x", "y", "z"})
            },
            value = "host.set_vehicle_pos"
    )
    public boolean setVehiclePos(@LuaNotNil Object x, Double y, Double z) {
        // ⚠ 한 틱에 10칸 넘게 옮기면 서버가 되돌린다(탈것 이동 패킷 검사) — 코어는 자르지 않는다
        Entity vehicle = controlledVehicle();
        if (vehicle == null) return false;
        Vec3 cur = vehicle.position();
        FiguraVec3 pos = LuaUtils.parseVec3("setVehiclePos", x, y, z, cur.x, cur.y, cur.z);
        if (!isVectorOkay(pos)) return false;
        vehicle.setPos(pos.x, pos.y, pos.z);
        return true;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = FiguraVec2.class, argumentNames = "rot"),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"x", "y"})
            },
            value = "host.set_vehicle_rot"
    )
    public boolean setVehicleRot(@LuaNotNil Object x, Double y) {
        // x = 위아래 · y = 좌우(setRot 과 같은 꼴) · 말처럼 탄 사람 시선을 따르는 탈것은 다음 틱에 덮인다
        Entity vehicle = controlledVehicle();
        if (vehicle == null) return false;
        FiguraVec2 rot = LuaUtils.parseVec2("setVehicleRot", x, y, vehicle.getXRot(), vehicle.getYRot());
        if (Double.isNaN(rot.x) || Double.isNaN(rot.y) || !Double.isFinite(rot.x) || !Double.isFinite(rot.y)) return false;
        vehicle.setXRot((float) rot.x);
        vehicle.setYRot((float) rot.y);
        return true;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(argumentTypes = Float.class, argumentNames = "rot"),
            value = "host.set_body_rot"
    )
    public HostAPI setBodyRot(@LuaNotNil Float rot) {
        // 자기 몸의 몸통 회전 — 보는 모든 클라에서(SillyPlugin 그대로 · 다음 틱에 바닐라가 다시 돌린다)
        Entity entity = isHost() ? this.minecraft.player : EntityUtils.getEntityByUUID(owner.owner);
        if (entity instanceof Player player && Float.isFinite(rot))
            player.setYBodyRot(rot);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "gravity"),
                    @LuaMethodOverload
            },
            value = "host.set_gravity"
    )
    public HostAPI setGravity(Boolean gravity) {
        if (isHost()) this.gravity = gravity;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "friction"),
                    @LuaMethodOverload(argumentTypes = Float.class, argumentNames = "friction"),
                    @LuaMethodOverload
            },
            value = "host.set_friction"
    )
    public HostAPI setFriction(Object friction) {
        if (!isHost()) return this;
        if (friction == null) {
            this.friction = null;
            this.frictionValue = null;
        } else if (friction instanceof Boolean b) {
            this.friction = b;
        } else if (friction instanceof Number n) {
            float f = n.floatValue();
            if (!Float.isFinite(f)) throw new LuaError("setFriction: value must be finite");
            this.frictionValue = f;
        } else {
            throw new LuaError("Illegal argument to setFriction(): " + friction.getClass().getSimpleName());
        }
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "mayFly"),
                    @LuaMethodOverload(argumentTypes = {Boolean.class, Boolean.class}, argumentNames = {"mayFly", "isFlying"}),
                    @LuaMethodOverload
            },
            value = "host.set_fly"
    )
    public HostAPI setFly(Boolean mayFly, Boolean isFlying) {
        LocalPlayer player = this.minecraft.player;
        if (!isHost()) return this;
        this.mayFly = mayFly;
        if (isFlying != null && player != null)
            player.getAbilities().flying = isFlying;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "canFly"),
                    @LuaMethodOverload(argumentTypes = {Boolean.class, Boolean.class}, argumentNames = {"canFly", "isFlying"}),
                    @LuaMethodOverload
            },
            value = "host.set_can_fly"
    )
    public HostAPI setCanFly(Boolean canFly, Boolean isFlying) {
        return setFly(canFly, isFlying);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "noclip"),
                    @LuaMethodOverload
            },
            value = "host.set_noclip"
    )
    public HostAPI setNoclip(Boolean noclip) {
        if (isHost()) this.noclip = noclip != null && noclip;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "collisions"),
                    @LuaMethodOverload
            },
            value = "host.set_entity_collisions"
    )
    public HostAPI setEntityCollisions(Boolean collisions) {
        if (isHost()) this.entityCollisions = collisions == null || collisions;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(argumentTypes = {String.class, Boolean.class}, argumentNames = {"id", "pressed"}),
            value = "host.set_bind_pressed"
    )
    public HostAPI setBindPressed(@LuaNotNil String id, Boolean pressed) {
        if (!isHost()) return this;
        KeyMapping key = KeyMappingAccessor.getAll().get(id);
        if (key == null)
            throw new LuaError("Failed to find key: \"" + id + "\"");
        key.setDown(pressed != null && pressed);
        // 누름 한 번으로도 세게 — consumeClick 을 보는 키(점프 말고 인벤토리 · 드롭 …)도 한 번 먹는다(SillyPlugin 그대로)
        KeyMappingAccessor acc = (KeyMappingAccessor) key;
        acc.figura$setClickCount(acc.figura$getClickCount() + 1);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Double.class, argumentNames = "scale"),
                    @LuaMethodOverload(argumentTypes = FiguraVec2.class, argumentNames = "scale"),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"width", "height"}),
                    @LuaMethodOverload
            },
            value = "host.set_bounding_box_scale"
    )
    public HostAPI setBoundingBoxScale(Object x, Double y) {
        // 자기 몸 표시 — 보는 모든 클라에서(SillyPlugin 그대로) · 몹(CEM) 아바타는 user:setBoundingBoxScale
        HostBody.setBoxScale(owner.owner, EntityAPI.parseBoxScale(x, y));
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Float.class, argumentNames = "scale"),
                    @LuaMethodOverload(argumentTypes = {Float.class, Integer.class}, argumentNames = {"scale", "ticks"}),
                    @LuaMethodOverload
            },
            value = "host.set_hand_bob_scale"
    )
    public HostAPI setHandBobScale(Float scale, Integer ticks) {
        if (isHost()) handBob.set(scale == null ? 1f : scale, ticks == null ? 0 : ticks);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Float.class, argumentNames = "scale"),
                    @LuaMethodOverload(argumentTypes = {Float.class, Integer.class}, argumentNames = {"scale", "ticks"}),
                    @LuaMethodOverload
            },
            value = "host.set_hand_sway_scale"
    )
    public HostAPI setHandSwayScale(Float scale, Integer ticks) {
        if (isHost()) handSway.set(scale == null ? 1f : scale, ticks == null ? 0 : ticks);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_hand_bob_scale")
    public float getHandBobScale() {
        return handBob.get();
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_hand_sway_scale")
    public float getHandSwayScale() {
        return handSway.get();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Float.class, argumentNames = "scale"),
                    @LuaMethodOverload(argumentTypes = {Float.class, Integer.class}, argumentNames = {"scale", "ticks"}),
                    @LuaMethodOverload
            },
            value = "host.set_camera_bob_scale"
    )
    public HostAPI setCameraBobScale(Float scale, Integer ticks) {
        if (isHost()) cameraBob.set(scale == null ? 1f : scale, ticks == null ? 0 : ticks);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_camera_bob_scale")
    public float getCameraBobScale() {
        return cameraBob.get();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Float.class, argumentNames = "scale"),
                    @LuaMethodOverload(argumentTypes = {Float.class, Integer.class}, argumentNames = {"scale", "ticks"}),
                    @LuaMethodOverload
            },
            value = "host.set_hurt_shake_scale"
    )
    public HostAPI setHurtShakeScale(Float scale, Integer ticks) {
        if (isHost()) hurtShake.set(scale == null ? 1f : scale, ticks == null ? 0 : ticks);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_hurt_shake_scale")
    public float getHurtShakeScale() {
        return hurtShake.get();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Float.class, argumentNames = "scale"),
                    @LuaMethodOverload(argumentTypes = {Float.class, Integer.class}, argumentNames = {"scale", "ticks"}),
                    @LuaMethodOverload
            },
            value = "host.set_fov_effect_scale"
    )
    public HostAPI setFovEffectScale(Float scale, Integer ticks) {
        if (isHost()) fovEffect.set(scale == null ? 1f : scale, ticks == null ? 0 : ticks);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_fov_effect_scale")
    public float getFovEffectScale() {
        return fovEffect.get();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "enabled"),
                    @LuaMethodOverload
            },
            value = "host.set_water_effects"
    )
    public HostAPI setWaterEffects(Boolean enabled) {
        // 자기 몸 표시 — 보는 모든 클라에서 · nil = 켬(0.1.6.32 · M91 S3)
        if (enabled == null || enabled) HostBody.NO_WATER_EFFECTS.remove(owner.owner);
        else HostBody.NO_WATER_EFFECTS.add(owner.owner);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "enabled"),
                    @LuaMethodOverload
            },
            value = "host.set_step_sounds"
    )
    public HostAPI setStepSounds(Boolean enabled) {
        // 자기 몸 표시 — 보는 모든 클라에서 · nil = 켬(0.1.6.32 · M91 S3)
        if (enabled == null || enabled) HostBody.NO_STEP_SOUNDS.remove(owner.owner);
        else HostBody.NO_STEP_SOUNDS.add(owner.owner);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "attribute"),
                    @LuaMethodOverload(argumentTypes = {String.class, Double.class}, argumentNames = {"attribute", "value"})
            },
            value = "host.set_attribute_override"
    )
    public HostAPI setAttributeOverride(@LuaNotNil String id, Double value) {
        // 호스트만 · 내 클라의 내 몸 · LivingEntity.getAttributeValue 에 얹는다(0.1.6.33 · M91 S4)
        net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute = HostBody.attribute(id);
        if (attribute == null)
            throw new LuaError("Unknown attribute: " + id);
        if (!isHost()) return this;
        if (value == null) attributeOverrides.remove(attribute);
        else attributeOverrides.put(attribute, attribute.value().sanitizeValue(value));
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(argumentTypes = String.class, argumentNames = "attribute"),
            value = "host.get_attribute_override"
    )
    public Double getAttributeOverride(@LuaNotNil String id) {
        net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute = HostBody.attribute(id);
        if (attribute == null)
            throw new LuaError("Unknown attribute: " + id);
        return attributeOverrides.get(attribute);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload,
                    @LuaMethodOverload(argumentTypes = Double.class, argumentNames = "distance"),
                    @LuaMethodOverload(argumentTypes = {Double.class, Double.class}, argumentNames = {"distance", "belowNameDistance"})
            },
            value = "host.set_name_tag_distance"
    )
    public HostAPI setNameTagDistance(Double distance, Double below) {
        // 자기 몸 표시 — 보는 모든 클라에서 · nil 칸은 바닐라 속성 값 · 0 이면 안 보인다(0.1.6.33 · M91 S4)
        if (distance == null && below == null) {
            HostBody.NAME_TAG_DISTANCE.remove(owner.owner);
        } else {
            HostBody.NAME_TAG_DISTANCE.put(owner.owner, new double[]{
                    distance == null ? Double.NaN : Math.max(0, distance),
                    below == null ? Double.NaN : Math.max(0, below)});
        }
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "enabled"),
                    @LuaMethodOverload
            },
            value = "host.set_sprint_particles"
    )
    public HostAPI setSprintParticles(Boolean enabled) {
        // 자기 몸 표시 — 보는 모든 클라에서(SillyPlugin 그대로 · 남 화면에서 꺼져야 쓸모가 있다) · nil = 켬
        if (enabled == null || enabled) HostBody.NO_SPRINT_PARTICLES.remove(owner.owner);
        else HostBody.NO_SPRINT_PARTICLES.add(owner.owner);
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_swim_allowed"
    )
    public HostAPI setSwimAllowed(Boolean allowed) {
        if (isHost()) this.swimAllowed = allowed == null || allowed;
        return this;
    }

    // ════ 입력 막기 · 강제 · 시점 (0.1.6.30 · 하네스 M91 S1) ════
    // 키를 막지 않고 «이번 틱 입력» 을 덮는다(HostBodyLocalPlayerMixin) — 서버로 가는 입력도 같이 바뀐다.
    // 관전 모드 · 다른 엔티티 관전 카메라에서는 걸지 않는다(HostBody.controlHost). nil = 바닐라.

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_movement_allowed"
    )
    public HostAPI setMovementAllowed(Boolean allowed) {
        if (isHost()) this.movementAllowed = allowed == null ? true : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_sprint_allowed"
    )
    public HostAPI setSprintAllowed(Boolean allowed) {
        if (isHost()) this.sprintAllowed = allowed == null ? true : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_sneak_allowed"
    )
    public HostAPI setSneakAllowed(Boolean allowed) {
        if (isHost()) this.sneakAllowed = allowed == null ? true : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_jump_allowed"
    )
    public HostAPI setJumpAllowed(Boolean allowed) {
        if (isHost()) this.jumpAllowed = allowed == null ? true : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_glide_allowed"
    )
    public HostAPI setGlideAllowed(Boolean allowed) {
        if (isHost()) this.glideAllowed = allowed == null ? true : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_hotbar_allowed"
    )
    public HostAPI setHotbarAllowed(Boolean allowed) {
        if (isHost()) this.hotbarAllowed = allowed == null ? true : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "allowed"),
                    @LuaMethodOverload
            },
            value = "host.set_offhand_swap_allowed"
    )
    public HostAPI setOffhandSwapAllowed(Boolean allowed) {
        if (isHost()) this.offhandSwapAllowed = allowed == null ? true : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "forced"),
                    @LuaMethodOverload
            },
            value = "host.set_forced_sneak"
    )
    public HostAPI setForcedSneak(Boolean allowed) {
        if (isHost()) this.forcedSneak = allowed == null ? false : allowed;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "forced"),
                    @LuaMethodOverload
            },
            value = "host.set_forced_prone"
    )
    public HostAPI setForcedProne(Boolean forced) {
        // 호스트만 · 남 화면 자세는 서버가 정한다(CH _pose_force 의 set_entity_pose) — 둘을 같이 쓴다(0.1.6.34 · M91 S5)
        if (isHost()) this.forcedProne = forced != null && forced;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = Boolean.class, argumentNames = "pushable"),
                    @LuaMethodOverload
            },
            value = "host.set_pushable"
    )
    public HostAPI setPushable(Boolean pushable) {
        // 자기 몸 표시 — 보는 모든 클라에서 · nil = 바닐라(0.1.6.34 · M91 S5)
        if (pushable == null || pushable) HostBody.NO_PUSH.remove(owner.owner);
        else HostBody.NO_PUSH.add(owner.owner);
        return this;
    }

    private static net.minecraft.client.CameraType parseCameraType(String type, String fn) {
        try {
            return net.minecraft.client.CameraType.valueOf(type.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new LuaError(fn + ": unknown camera type \"" + type + "\" (FIRST_PERSON, THIRD_PERSON_BACK, THIRD_PERSON_FRONT)");
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "type"),
                    @LuaMethodOverload
            },
            value = "host.set_forced_camera_type"
    )
    public HostAPI setForcedCameraType(String type) {
        if (isHost()) this.forcedCamera = type == null ? null : parseCameraType(type, "setForcedCameraType");
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(argumentTypes = String.class, argumentNames = "type"),
            value = "host.set_camera_type"
    )
    public HostAPI setCameraType(@LuaNotNil String type) {
        // 한 번만 바꾼다(잠금 없음) — 강제 중이면 강제가 이긴다(다음 틱에 되돌린다)
        if (isHost()) HostBody.setCamera(Minecraft.getInstance(), parseCameraType(type, "setCameraType"));
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("host.get_camera_type")
    public String getCameraType() {
        return Minecraft.getInstance().options.getCameraType().name();
    }

    public Object __index(String arg) {
        if ("unlockCursor".equals(arg))
            return unlockCursor;
        return null;
    }

    @LuaWhitelist
    public void __newindex(@LuaNotNil String key, Object value) {
        if ("unlockCursor".equals(key))
            unlockCursor = (Boolean) value;
        else throw new LuaError("Cannot assign value on key \"" + key + "\"");
    }

    @Override
    public String toString() {
        return "HostAPI";
    }
}
