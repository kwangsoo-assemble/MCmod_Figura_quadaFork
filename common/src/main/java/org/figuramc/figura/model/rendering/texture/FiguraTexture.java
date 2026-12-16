package org.figuramc.figura.model.rendering.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.resources.Identifier;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.ducks.NativeImageExtension;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.docs.LuaMethodDoc;
import org.figuramc.figura.lua.docs.LuaMethodOverload;
import org.figuramc.figura.lua.docs.LuaTypeDoc;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.math.vector.FiguraVec2;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.math.vector.FiguraVec4;
import org.figuramc.figura.utils.ColorUtils;
import org.figuramc.figura.utils.FiguraIdentifier;
import org.figuramc.figura.utils.LuaUtils;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaFunction;
import org.luaj.vm2.LuaValue;
import org.lwjgl.BufferUtils;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Base64;
import java.util.UUID;

@LuaWhitelist
@LuaTypeDoc(
        name = "Texture",
        value = "texture"
)
// 26.4 — 텍스처 관리자는 «공급자 → 핸들(view · sampler)» 를 든다(AbstractTexture 계열이 없어졌다).
// 이 텍스처가 핸들 자체이고, 바닐라 ExternalTextureProvider 로 등록한다(글꼴 · 스킨 · 아틀라스와 같은 길).
// GPU 텍스처 수명은 우리가 쥔다 — ExternalTextureProvider 는 놓을 때 아무것도 닫지 않는다
public class FiguraTexture implements TextureHandle {

    /**
     * The ID of the texture, used to register to Minecraft.
     */
    private final Identifier location;
    private boolean registered = false;
    private boolean dirty = true;
    private boolean modified = false;
    private final String name;
    private final Avatar owner;

    private GpuTexture texture;
    private GpuTextureView textureView;
    private GpuSampler sampler;

    /**
     * Native image holding the texture data for this texture.
     */
    private final NativeImage nativeImageTexture;
    private NativeImage backup;
    private boolean isClosed = false;

    // 텍스처 위치 재사용(하네스 M96 O5 I2) — 렌더 타입 표가 위치마다 한 칸씩 남는다
    private static final java.util.ArrayDeque<Integer> FREE_SLOTS = new java.util.ArrayDeque<>();
    private static int nextSlot = 0;
    private final int slot;
    private boolean slotFreed = false;

    private static synchronized int takeSlot() {
        Integer s = FREE_SLOTS.pollFirst();
        return s != null ? s : nextSlot++;
    }

    /** 텍스처 관리자에서 풀린 뒤에만 돌려준다 — 등록된 채 닫힌 것은 그 위치를 계속 쥔다 */
    private synchronized void freeSlot() {
        if (slotFreed || registered)
            return;
        slotFreed = true;
        synchronized (FiguraTexture.class) {
            FREE_SLOTS.addLast(slot);
        }
    }

    public FiguraTexture(Avatar owner, String name, byte[] data) {
        this.slot = takeSlot();
        this.location = FiguraIdentifier.of("avatar_tex/" + slot);

        // Read image from wrapper
        NativeImage image;
        try {
            ByteBuffer wrapper = BufferUtils.createByteBuffer(data.length);
            wrapper.put(data);
            wrapper.rewind();
            image = NativeImage.read(wrapper);
        } catch (IOException e) {
            FiguraMod.LOGGER.error("", e);
            image = new NativeImage(1, 1, true);
        }

        this.nativeImageTexture = image;
        this.name = name;
        this.owner = owner;
    }

    public FiguraTexture(Avatar owner, String name, int width, int height) {
        this.slot = takeSlot();
        this.location = FiguraIdentifier.of("avatar_tex/" + slot);
        this.nativeImageTexture = new NativeImage(width, height, true);
        this.name = name;
        this.owner = owner;
    }

    public FiguraTexture(Avatar owner, String name, NativeImage image) {
        this.slot = takeSlot();
        this.location = FiguraIdentifier.of("avatar_tex/" + slot);
        this.nativeImageTexture = image;
        this.name = name;
        this.owner = owner;
    }

    @Override
    public GpuTextureView textureView() {
        return textureView;
    }

    @Override
    public GpuSampler sampler() {
        return sampler;
    }

    /** 닫혔나 — GPU 읽기 펜스가 끝났을 때 닫힌 이미지에 쓰지 않으려고 */
    public boolean isClosed() {
        return isClosed;
    }

    public void closeFromRenderThread() {
        Minecraft.getInstance().execute(this::unload);
    }

    public void close() {
        if (isClosed) return;

        isClosed = true;

        // Close native images
        if (nativeImageTexture != null)
            nativeImageTexture.close();
        if (backup != null)
            backup.close();

        if (textureView != null)
            textureView.close();
        if (texture != null)
            texture.close();
        textureView = null;
        texture = null;
        freeSlot();
    }

    public void unload() {
        if (registered) {
            registered = false;
            Minecraft.getInstance().getTextureManager().release(location);
        }
        this.close();
    }

    public void uploadIfDirty(boolean clamp, boolean blur) {
        if (isClosed)
            return;

        if (!registered) {
            Minecraft.getInstance().getTextureManager().registerProvider(location, new ExternalTextureProvider(this, (id, dir) -> {}));
            registered = true;
        }

        if (dirty && nativeImageTexture != null) {
            dirty = false;

            AddressMode addressMode = clamp ? AddressMode.CLAMP_TO_EDGE : AddressMode.REPEAT;
            FilterMode filterMode = blur ? FilterMode.LINEAR : FilterMode.NEAREST;
            this.sampler = RenderSystem.getSamplerCache().getSampler(addressMode, addressMode, filterMode, filterMode, false);

            // 이미지 크기는 바뀌지 않는다 → GPU 텍스처는 처음 한 번만 만들고 그 뒤로는 덮어 쓴다
            GpuDevice gpuDevice = RenderSystem.getDevice();
            if (texture == null) {
                texture = gpuDevice.createTexture(location::toString, 5, GpuFormat.RGBA8_UNORM, nativeImageTexture.getWidth(), nativeImageTexture.getHeight(), 1, 1);
                textureView = gpuDevice.createTextureView(texture);
            }
            nativeImageTexture.writeToGpuTexture(gpuDevice.createCommandEncoder(), texture);
        }
    }

    public void writeTexture(Path dest) throws IOException {
        nativeImageTexture.writeToFile(dest);
    }

    private void backupImage() {
        this.modified = true;
        if (this.backup == null)
            backup = copy();
    }

    public NativeImage copy() {
        if (nativeImageTexture == null) return null;
        NativeImage image = new NativeImage(nativeImageTexture.format(), nativeImageTexture.getWidth(), nativeImageTexture.getHeight(), true);
        image.copyFrom(nativeImageTexture);
        return image;
    }

    public int getWidth() {
        return nativeImageTexture.getWidth();
    }

    public int getHeight() {
        return nativeImageTexture.getHeight();
    }

    public Identifier getLocation() {
        return location;
    }


    // -- lua stuff -- // 


    private FiguraVec4 parseColor(String method, Object r, Double g, Double b, Double a) {
        return LuaUtils.parseVec4(method, r, g, b, a, 0, 0, 0, 1);
    }

    @LuaWhitelist
    @LuaMethodDoc("texture.get_name")
    public String getName() {
        return name;
    }

    @LuaWhitelist
    @LuaMethodDoc("texture.get_path")
    public String getPath() {
        return getLocation().toString();
    }

    @LuaWhitelist
    @LuaMethodDoc("texture.get_dimensions")
    public FiguraVec2 getDimensions() {
        return FiguraVec2.of(getWidth(), getHeight());
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = {Integer.class, Integer.class},
                    argumentNames = {"x", "y"}
            ),
            value = "texture.get_pixel")
    public FiguraVec4 getPixel(int x, int y) {
        try {
            return ColorUtils.abgrToRGBA(((NativeImageExtension)(Object) nativeImageTexture).figura$getPixelABGR(x, y));
        } catch (Exception e) {
            throw new LuaError(e.getMessage());
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class, FiguraVec3.class},
                            argumentNames = {"x", "y", "rgb"}
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class, FiguraVec4.class},
                            argumentNames = {"x", "y", "rgba"}
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class, Double.class, Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "r", "g", "b", "a"}
                    )
            },
            aliases = "pixel",
            value = "texture.set_pixel")
    public FiguraTexture setPixel(int x, int y, Object r, Double g, Double b, Double a) {
        try {
            backupImage();
            ((NativeImageExtension)(Object) nativeImageTexture).figura$setPixelABGR(x, y, ColorUtils.rgbaToIntABGR(parseColor("setPixel", r, g, b, a)));
            return this;
        } catch (Exception e) {
            throw new LuaError(e.getMessage());
        }
    }

    @LuaWhitelist
    public FiguraTexture pixel(int x, int y, Object r, Double g, Double b, Double a) {
        return setPixel(x, y, r, g, b, a);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class, Integer.class, Integer.class, FiguraVec3.class},
                            argumentNames = {"x", "y", "width", "height", "rgb"}
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class, Integer.class, Integer.class, FiguraVec4.class},
                            argumentNames = {"x", "y", "width", "height", "rgba"}
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class, Integer.class, Integer.class, Double.class, Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "width", "height", "r", "g", "b", "a"}
                    )
            },
            value = "texture.fill")
    public FiguraTexture fill(int x, int y, int width, int height, Object r, Double g, Double b, Double a) {
        try {
            backupImage();
            nativeImageTexture.fillRect(x, y, width, height, ColorUtils.rgbaToIntABGR(parseColor("fill", r, g, b, a)));
            return this;
        } catch (Exception e) {
            throw new LuaError(e.getMessage());
        }
    }

    @LuaWhitelist
    @LuaMethodDoc("texture.update")
    public FiguraTexture update() {
        this.dirty = true;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("texture.restore")
    public FiguraTexture restore() {
        if (modified) {
            this.nativeImageTexture.copyFrom(backup);
            this.modified = false;
        }
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("texture.save")
    public String save() {
        try {
            return Base64.getEncoder().encodeToString(((NativeImageExtension)(Object) nativeImageTexture).figura$asByteArray());
        } catch (Exception e) {
            throw new LuaError(e.getMessage());
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = {Integer.class, Integer.class, Integer.class, Integer.class, LuaFunction.class},
                    argumentNames = {"x", "y", "width", "height", "func"}
            ),
            value = "texture.apply_func"
    )
    public FiguraTexture applyFunc(int x, int y, int width, int height, @LuaNotNil LuaFunction function) {
        for (int i = y; i < y + height; i++) {
            for (int j = x; j < x + width; j++) {
                FiguraVec4 color = getPixel(j, i);
                LuaValue result = function.call(owner.luaRuntime.typeManager.javaToLua(color).arg1(), LuaValue.valueOf(j), LuaValue.valueOf(i));
                if (!result.isnil() && result.isuserdata(FiguraVec4.class))
                    setPixel(j, i, result.checkuserdata(FiguraVec4.class), null, null, null);
            }
        }
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = {Integer.class, Integer.class, Integer.class, Integer.class, FiguraMat4.class, Boolean.class},
                    argumentNames = {"x", "y", "width", "height", "matrix", "clip"}
            ),
            value = "texture.apply_matrix"
    )
    public FiguraTexture applyMatrix(int x, int y, int width, int height, @LuaNotNil FiguraMat4 matrix, boolean clip) {
        for (int i = y; i < y + height; i++) {
            for (int j = x; j < x + width; j++) {
                FiguraVec4 color = getPixel(j, i);
                color.transform(matrix);

                if (clip) {
                    color.x = Math.clamp(color.x, 0, 1);
                    color.y = Math.clamp(color.y, 0, 1);
                    color.z = Math.clamp(color.z, 0, 1);
                    color.w = Math.clamp(color.w, 0, 1);
                }

                setPixel(j, i, color, null, null, null);
            }
        }
        return this;
    }

    @LuaWhitelist
    public Object __index(String arg) {
        return "name".equals(arg) ? name : null;
    }

    @Override
    public String toString() {
        return name + " (" + getWidth() + "x" + getHeight() + ") (Texture)";
    }
}