package org.figuramc.figura.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.ducks.GameRendererAccessor;
import org.figuramc.figura.ducks.GuiRenderStateExtension;
import org.figuramc.figura.lua.api.RendererAPI;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.math.vector.FiguraVec2;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.math.vector.FiguraVec4;
import org.figuramc.figura.mixin.render.PostChainAccessor;
import org.figuramc.figura.mixin.render.PostPassAccessor;
import org.figuramc.figura.utils.RenderUtils;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector3i;
import org.joml.Vector4f;
import org.luaj.vm2.LuaError;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * HUD 후처리 층 `renderer:setHudPostEffect` · `setHudPostUniform` — 하네스 `projects/mc_repositories/design/아바타_26.4/plan.md` §2-2 (M90 S6)
 *
 * ★ 자리는 한 곳 — 바닐라 메뉴 흐림 자리를 같이 쓴다:
 *   `Gui.extractRenderState` 가 HUD 를 다 모은 직후 새 층을 열고 그 앞을 흐림 자리로 정한다(GuiHudPostMixin · GuiRenderStateMixin)
 *   → `GuiRenderer.draw` 가 흐림 앞 칸(월드 · HUD)을 main 에 그린 뒤 `processBlurEffect` 를 부르는 그 자리에서 우리 체인 → 바닐라 흐림(요청됐으면) 차례(GuiRendererMixin)
 *   흐림 자리 뒤에 그릴 칸이 없으면 바닐라가 그 자리를 건너뛴다 — 그때는 draw 끝에서 돌린다(뒤에 그린 것이 없으니 같은 자리)
 *   OneConfig(VanillaHUD)는 같은 자리에서 HUD 요소를 다시 그린다 — 그 끝(`submitHud` RETURN)에서 자리를 한 층 뒤로 옮긴다(afterOneConfigHud)
 *   = HUD(파츠 층 `PLAYER_LIST` 까지) 위 · 화면(인벤토리 판 · 열린 채팅 · ESC 흐림) · 토스트 · F3 · 자막 · 파츠 층 `SCREEN_BACKGROUND` ~ `TOP` 밑
 * ★ 카메라 주인 아바타 것만 돈다(`setPostEffect` 와 같은 주인 규칙)
 *
 * ★ uniform — 1안 변형: PostPass 의 블록 버퍼는 `USAGE_UNIFORM` 뿐이라 다시 쓸 수 없다(writeToBuffer 는 COPY_DST · map 은 MAP_WRITE 가 있어야 한다)
 *   → 값을 바꾼 블록만 우리 링 버퍼(`MappableRingBuffer` · 바닐라 SamplerInfo 와 같은 꼴 — 프레임마다 쓰고 돌린다)에 써서
 *     `process` 동안만 그 패스의 `customUniforms` 에 바꿔 끼우고 끝나면 원래 버퍼로 되돌린다(바닐라 버퍼 · 다른 체인은 안 건드린다)
 *   이름은 JSON `uniforms.<블록>[].name` 에서 읽는다(바닐라 코덱은 이름을 버린다) — 여러 패스에 같은 이름이 있으면 모두 바꾼다
 */
public final class FiguraHudPostEffect {

    private static GuiRenderState markedState;
    private static RendererAPI renderer;
    private static boolean vanillaBlur, done, ownStratum;

    private static PostChain ringChain;
    private static final Map<String, MappableRingBuffer> RINGS = new HashMap<>();

    private FiguraHudPostEffect() {}

    // -- 자리 -- //

    /** Gui.extractRenderState — HUD 를 다 모은 직후 */
    public static void markAfterHud(GuiRenderState state) {
        clear();
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (AvatarManager.panic || camera == null)
            return;
        Avatar avatar = AvatarManager.getAvatar(camera);
        if (!RenderUtils.vanillaModelAndScript(avatar) || avatar.luaRuntime.renderer.hudPostEffect == null)
            return;
        renderer = avatar.luaRuntime.renderer;
        markedState = state;
        // 누가 이미 더 앞에 흐림 자리를 정했다 — 그 자리에서 우리 체인 → 그 흐림
        ownStratum = ((GuiRenderStateExtension) state).figura$blurAtNewStratum();
        if (!ownStratum)
            vanillaBlur = true;
    }

    /** OneConfig.submitHud RETURN — VanillaHUD 가 가로챈 HUD 요소 · 미룬 파츠 층이 방금 흐림 자리 뒤에 들어갔다 → 자리를 그 뒤로 옮긴다
     *  우리가 연 자리일 때만(누가 더 앞에 정한 자리는 그대로) · OneConfig 가 우리보다 먼저 불렸으면 markedState 가 없어 아무것도 안 한다 */
    public static void afterOneConfigHud(GuiRenderState state) {
        if (state == markedState && ownStratum)
            ((GuiRenderStateExtension) state).figura$moveBlurToNewStratum();
    }

    /** GuiRenderState.blurBeforeThisStratum HEAD — true 면 바닐라 호출을 막는다(자리는 이미 우리 것 · 흐림은 그 뒤에 돈다) */
    public static boolean takeVanillaBlur(GuiRenderState state) {
        if (state != markedState)
            return false;
        vanillaBlur = true;
        return true;
    }

    /** GuiRenderState.reset TAIL — 프레임 표시를 지운다 */
    public static void onReset(GuiRenderState state) {
        if (state == markedState)
            clear();
    }

    /** GuiRenderer.draw 의 processBlurEffect 자리 — true 면 바닐라 흐림을 부른다 */
    public static boolean beforeBlur() {
        if (markedState == null)
            return true;
        run();
        return vanillaBlur;
    }

    /** GuiRenderer.draw 끝 */
    public static void afterDraw() {
        if (markedState != null && !done)
            run();
        if (markedState == null && ringChain != null)
            closeRings();
    }

    private static void clear() {
        markedState = null;
        renderer = null;
        vanillaBlur = false;
        done = false;
        ownStratum = false;
    }

    // -- 돌리기 -- //

    private static void run() {
        done = true;
        RendererAPI api = renderer;
        Identifier id = api.hudPostEffect;
        if (id == null)
            return;
        Minecraft mc = Minecraft.getInstance();
        PostChain chain = mc.getShaderManager().getPostChain(id, LevelTargetBundle.MAIN_TARGETS);
        if (chain == null)
            return;
        if (chain != ringChain) {
            closeRings();
            ringChain = chain;
        }

        List<Map<String, GpuBuffer>> swappedMaps = new ArrayList<>();
        List<String> swappedBlocks = new ArrayList<>();
        List<GpuBuffer> originals = new ArrayList<>();
        List<MappableRingBuffer> usedRings = new ArrayList<>();
        try {
            Layout layout = api.hudPostLayout;
            List<PostPass> passes = ((PostChainAccessor) chain).figura$getPasses();
            if (layout != null && !api.hudPostUniforms.isEmpty() && layout.passes.size() == passes.size()) {
                // (패스 · 블록) 마다 JSON 값 사본에 바꾼 값을 얹는다
                Map<String, List<UniformValue>> blocks = new LinkedHashMap<>();
                Map<String, Layout.Slot> keys = new HashMap<>();
                for (Map.Entry<Layout.Slot, UniformValue> e : api.hudPostUniforms.entrySet()) {
                    Layout.Slot s = e.getKey();
                    String key = s.pass() + "/" + s.block();
                    blocks.computeIfAbsent(key, k -> new ArrayList<>(layout.passes.get(s.pass()).get(s.block()))).set(s.index(), e.getValue());
                    keys.putIfAbsent(key, s);
                }
                for (Map.Entry<String, List<UniformValue>> e : blocks.entrySet()) {
                    Layout.Slot s = keys.get(e.getKey());
                    Map<String, GpuBuffer> uniforms = ((PostPassAccessor) passes.get(s.pass())).figura$getCustomUniforms();
                    GpuBuffer original = uniforms.get(s.block());
                    if (original == null)
                        continue;
                    MappableRingBuffer ring = ring(e.getKey(), e.getValue());
                    GpuBuffer buffer = ring.currentBuffer();
                    try (GpuBufferSlice.MappedView view = buffer.map(false, true)) {
                        Std140Builder builder = Std140Builder.intoBuffer(view.data());
                        for (UniformValue v : e.getValue())
                            v.writeTo(builder);
                    }
                    uniforms.put(s.block(), buffer);
                    swappedMaps.add(uniforms);
                    swappedBlocks.add(s.block());
                    originals.add(original);
                    usedRings.add(ring);
                }
            }
            chain.process(mc.gameRenderer.mainRenderTarget(), ((GameRendererAccessor) mc.gameRenderer).figura$getResourcePool());
        } catch (RuntimeException e) {
            // 렌더 중 오류로 게임을 멈추지 않는다 — 효과를 끄고 한 번 알린다
            FiguraMod.LOGGER.error("HUD post effect {} failed, turning it off", id, e);
            api.hudPostEffect = null;
            api.hudPostLayout = null;
            api.hudPostUniforms.clear();
        } finally {
            for (int i = 0; i < swappedMaps.size(); i++)
                swappedMaps.get(i).put(swappedBlocks.get(i), originals.get(i));
            for (MappableRingBuffer ring : usedRings)
                ring.rotate();
        }
    }

    private static MappableRingBuffer ring(String key, List<UniformValue> values) {
        Std140SizeCalculator calc = new Std140SizeCalculator();
        for (UniformValue v : values)
            v.addSize(calc);
        int size = Math.max(16, (calc.get() + 15) & ~15);
        MappableRingBuffer ring = RINGS.get(key);
        if (ring != null && ring.size() < size) {
            ring.close();
            ring = null;
        }
        if (ring == null) {
            ring = new MappableRingBuffer(() -> "Figura HUD post uniform " + key, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, size);
            RINGS.put(key, ring);
        }
        return ring;
    }

    private static void closeRings() {
        for (MappableRingBuffer ring : RINGS.values())
            ring.close();
        RINGS.clear();
        ringChain = null;
    }

    // -- uniform 이름 · 값 -- //

    /** Lua 값 → 그 자리 형의 uniform 값 */
    public static UniformValue toUniform(Layout.Slot slot, String name, Object value) {
        UniformValue result = switch (slot.type()) {
            case FLOAT -> value instanceof Number n ? new UniformValue.FloatUniform(n.floatValue()) : null;
            case INT -> value instanceof Number n ? new UniformValue.IntUniform(n.intValue()) : null;
            case VEC2 -> value instanceof FiguraVec2 v ? new UniformValue.Vec2Uniform(new Vector2f((float) v.x, (float) v.y)) : null;
            case VEC3 -> value instanceof FiguraVec3 v ? new UniformValue.Vec3Uniform(new Vector3f((float) v.x, (float) v.y, (float) v.z)) : null;
            case IVEC3 -> value instanceof FiguraVec3 v ? new UniformValue.IVec3Uniform(new Vector3i((int) Math.floor(v.x), (int) Math.floor(v.y), (int) Math.floor(v.z))) : null;
            case VEC4 -> value instanceof FiguraVec4 v ? new UniformValue.Vec4Uniform(new Vector4f((float) v.x, (float) v.y, (float) v.z, (float) v.w)) : null;
            case MATRIX4X4 -> value instanceof FiguraMat4 m ? new UniformValue.Matrix4x4Uniform(m.toMatrix4f()) : null;
        };
        if (result == null)
            throw new LuaError("HUD post uniform \"%s\" is %s, got %s".formatted(name, slot.type().getSerializedName(), value.getClass().getSimpleName()));
        return result;
    }

    /** post_effect JSON 의 패스별 uniform 블록 · 이름 — 바닐라가 읽는 것과 같은 파일 · 같은 코덱 */
    public static final class Layout {

        public record Slot(int pass, String block, int index, UniformValue.Type type) {}

        final List<Map<String, List<UniformValue>>> passes = new ArrayList<>();
        private final Map<String, List<Slot>> byName = new LinkedHashMap<>();

        public List<Slot> slots(String name) {
            return byName.get(name);
        }

        public String names() {
            return byName.isEmpty() ? "none" : String.join(", ", byName.keySet());
        }

        public static Layout load(Identifier id) {
            Identifier file = id.withPath("post_effect/" + id.getPath() + ".json");
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file);
            if (resource.isEmpty())
                throw new LuaError("The post shader %s does not exist or could not be found".formatted(id.toString()));
            Layout layout = new Layout();
            try (Reader reader = resource.get().openAsReader()) {
                JsonArray passes = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("passes");
                for (int p = 0; p < passes.size(); p++) {
                    JsonObject pass = passes.get(p).getAsJsonObject();
                    Map<String, List<UniformValue>> blocks = new LinkedHashMap<>();
                    if (pass.has("uniforms")) {
                        for (Map.Entry<String, JsonElement> block : pass.getAsJsonObject("uniforms").entrySet()) {
                            JsonArray entries = block.getValue().getAsJsonArray();
                            List<UniformValue> values = new ArrayList<>();
                            for (int i = 0; i < entries.size(); i++) {
                                JsonElement entry = entries.get(i);
                                UniformValue value = UniformValue.CODEC.parse(JsonOps.INSTANCE, entry).getOrThrow(LuaError::new);
                                values.add(value);
                                if (entry.isJsonObject() && entry.getAsJsonObject().has("name")) {
                                    String name = entry.getAsJsonObject().get("name").getAsString();
                                    layout.byName.computeIfAbsent(name, k -> new ArrayList<>()).add(new Slot(p, block.getKey(), i, value.type()));
                                }
                            }
                            blocks.put(block.getKey(), values);
                        }
                    }
                    layout.passes.add(blocks);
                }
            } catch (LuaError e) {
                throw e;
            } catch (Exception e) {
                throw new LuaError("Could not read post shader %s: %s".formatted(id.toString(), e.getMessage()));
            }
            return layout;
        }
    }
}
