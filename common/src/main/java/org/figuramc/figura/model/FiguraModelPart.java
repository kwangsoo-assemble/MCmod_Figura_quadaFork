package org.figuramc.figura.model;

import com.google.common.collect.ImmutableSet;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.docs.LuaFieldDoc;
import org.figuramc.figura.lua.docs.LuaMethodDoc;
import org.figuramc.figura.lua.docs.LuaMethodOverload;
import org.figuramc.figura.lua.docs.LuaTypeDoc;
import org.figuramc.figura.math.matrix.FiguraMat3;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.math.vector.FiguraVec2;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.math.vector.FiguraVec4;
import org.figuramc.figura.model.rendering.FiguraRenderer;
import org.figuramc.figura.model.rendering.ImmediateFiguraRenderer;
import org.figuramc.figura.model.rendering.Vertex;
import org.figuramc.figura.model.rendering.texture.FiguraRenderTypes;
import org.figuramc.figura.model.rendering.texture.FiguraTexture;
import org.figuramc.figura.model.rendering.texture.FiguraTextureSet;
import org.figuramc.figura.model.rendertasks.*;
import org.figuramc.figura.utils.LuaUtils;
import org.figuramc.figura.utils.ui.UIHelper;
import org.jetbrains.annotations.Nullable;
import org.luaj.vm2.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.figuramc.figura.parsers.BlockbenchCommonTypes.FORMATLESS;

@LuaWhitelist
@LuaTypeDoc(
        name = "ModelPart",
        value = "model_part"
)
public class FiguraModelPart implements Comparable<FiguraModelPart> {

    private final Avatar owner;

    public final String name;
    public FiguraModelPart parent;

    public final PartCustomization customization;

    public boolean isOwnedBy(Avatar avatar) {
        return owner == avatar;
    }
    public PartCustomization savedCustomization;
    public ParentType parentType = ParentType.None;
    // HUD 층 — null 이면 부모를 따른다(맨 위까지 없으면 BOTTOM) · HUD 부모 파츠 아래에서만 쓰인다
    public HudLevel hudLevel = null;
    public PartCustomization playerCustomization;
    private PartCustomization playerCustomizationBuffer; // 위 값의 자리 — 패스마다 새로 만들지 않는다

    private final Map<String, FiguraModelPart> childCache = new HashMap<>();
    public final List<FiguraModelPart> children;
    public final byte formatVersion;

    public List<Integer> facesByTexture;

    public Map<String, RenderTask> renderTasks = new ConcurrentHashMap<>();

    public List<FiguraTextureSet> textures;
    public int textureWidth = -1, textureHeight = -1; // If the part has multiple textures, then these are -1.

    public boolean animated = false;
    public int animationOverride = 0;
    public int lastAnimationPriority = Integer.MIN_VALUE;

    public final FiguraMat4 savedPartToWorldMat = FiguraMat4.of().scale(1 / 16d, 1 / 16d, 1 / 16d);
    // ★ FirstPerson 패스(바닐라 손 패스)에서 그려질 때의 피벗 행렬 — 손 카메라 공간(피격 · 걸음 흔들림 · 시선 지연이 든 포즈).
    //   그 패스는 월드 좌표가 아니라 savedPartToWorldMat 을 안 바꾼다 → 따로 둔다. 시각은 Avatar.fpRenderStamp 와 맞대 «이번 패스에서 그려졌나» 를 가린다.
    public final FiguraMat4 savedFirstPersonMat = FiguraMat4.of();
    public long savedFirstPersonStamp;

    public final Map<Integer, List<Vertex>> vertices;

    @LuaWhitelist
    @LuaFieldDoc("model_part.pre_render")
    public LuaFunction preRender; // before calculations
    @LuaWhitelist
    @LuaFieldDoc("model_part.mid_render")
    public LuaFunction midRender; // before pushing
    @LuaWhitelist
    @LuaFieldDoc("model_part.post_render")
    public LuaFunction postRender; // after children

    public FiguraModelPart(
            Avatar owner,
            String name,
            PartCustomization customization,
            Map<Integer, List<Vertex>> vertices,
            List<FiguraModelPart> children
    ) {
        this(owner, name, customization, vertices, children, FORMATLESS);
    }

    public FiguraModelPart(
            Avatar owner,
            String name,
            PartCustomization customization,
            Map<Integer, List<Vertex>> vertices,
            List<FiguraModelPart> children,
            byte formatVersion
    ) {
        this.owner = owner;
        this.name = name;
        this.customization = customization;
        this.vertices = vertices;
        this.children = children;
        this.formatVersion = formatVersion;
    }

    public boolean pushVerticesImmediate(ImmediateFiguraRenderer avatarRenderer, int[] remainingComplexity) {
        for (int i = 0; i < facesByTexture.size(); i++) {
            if (remainingComplexity[0] <= 0)
                return false;
            remainingComplexity[0] -= facesByTexture.get(i);
            avatarRenderer.pushFaces(facesByTexture.get(i) + Math.min(remainingComplexity[0], 0), remainingComplexity, textures.get(i), vertices.get(i));
        }
        return true;
    }

    public boolean calculateComplexity(int[] remainingComplexity) {
        for (int i = 0; i < facesByTexture.size(); i++) {
            if (remainingComplexity[0] <= 0)
                return false;
            remainingComplexity[0] -= facesByTexture.get(i);
        }
        return true;
    }

    private Map<Integer, List<Vertex>> copyVertices() {
        Map<Integer, List<Vertex>> map = new HashMap<>();
        for (Map.Entry<Integer, List<Vertex>> entry : vertices.entrySet()) {
            List<Vertex> list = new ArrayList<>();
            for (Vertex vertex : entry.getValue())
                list.add(vertex.copy());
            map.put(entry.getKey(), list);
        }
        return map;
    }

    public void applyVanillaTransforms(VanillaModelData vanillaModelData) {

        if (vanillaModelData == null)
            return;

        // get part data
        VanillaModelData.PartData partData = vanillaModelData.partMap.get(this.parentType);
        if (partData == null)
            return;
        if (playerCustomizationBuffer == null)
            playerCustomizationBuffer = new PartCustomization();
        playerCustomization = playerCustomizationBuffer;
        customization.copyTo(playerCustomization);

        // apply vanilla transforms
        customization.vanillaVisible = partData.visible;

        FiguraVec3 defaultPivot = parentType.offset.copy();

        defaultPivot.subtract(partData.pos);

        if (!overrideVanillaScale()) {
            FiguraVec3 newScale = partData.scale.copy().multiply(customization.getOffsetScale());
            defaultPivot.multiply(newScale);
            customization.offsetScale(newScale);
        }

        if (!overrideVanillaPos()) {
            customization.addOffsetPivot(defaultPivot);
            customization.addOffsetPos(defaultPivot);
        }

        // customization.offsetPivot(pivot);
        if (!overrideVanillaRot())
            customization.addOffsetRot(partData.rot);
    }

    public void resetVanillaTransforms() {
        if (parentType.provider != null) {
            if (!overrideVanillaPos()) {
                if (playerCustomization != null) {
                    customization.offsetPivot(playerCustomization.getOffsetPivot());
                    customization.offsetPos(playerCustomization.getOffsetPos());
                } else {
                    customization.offsetPivot(0, 0, 0);
                    customization.offsetPos(0, 0, 0);
                }
            }
            if (!overrideVanillaRot()) {
                if (playerCustomization != null) {
                    customization.offsetRot(playerCustomization.getOffsetRot());
                } else {
                    customization.offsetRot(0, 0, 0);
                }
            }
            if (!overrideVanillaScale()) {
                if (playerCustomization != null) {
                    customization.offsetScale(playerCustomization.getOffsetScale());
                } else {
                    customization.offsetScale(1, 1, 1);
                }
            }
            playerCustomization = null;
            customization.vanillaVisible = null;
        }
    }

    public void applyExtraTransforms(PartCustomization currentTransforms) {
        if (parentType != ParentType.Camera)
            return;

        // Because view/rot isn't implicitly in the matrix anymore we have to multiply by it
        // multiplied by the inverse of the position matrix as we don't want to move parts twice
        FiguraMat4 prevPartToView = currentTransforms.positionMatrix.inverted();

        double s = 1 / 16d;
        if (UIHelper.paperdoll) {
            s *= -UIHelper.dollScale * 4;
        } else {
            prevPartToView.rightMultiply(FiguraRenderer.worldToViewMatrix());
        }
        FiguraVec3 scale = currentTransforms.stackScale.scaled(s);
        FiguraVec3 piv = customization.getPivot();
        FiguraVec3 piv2 = customization.getOffsetPivot().add(piv);
        prevPartToView.scale(scale);
        prevPartToView.v14 = prevPartToView.v24 = prevPartToView.v34 = 0;
        prevPartToView.translateFirst(-piv2.x, -piv2.y, -piv2.z);
        prevPartToView.translate(piv2.x, piv2.y, piv2.z);
        customization.setMatrix(prevPartToView);
    }

    // -- animations -- //

    public void animPosition(FiguraVec3 vec, boolean merge) {
        if (merge) {
            FiguraVec3 pos = customization.getAnimPos();
            pos.add(-vec.x, vec.y, vec.z);
            customization.setAnimPos(pos.x, pos.y, pos.z);
        } else {
            customization.setAnimPos(-vec.x, vec.y, vec.z);
        }
    }
    public void animRotation(FiguraVec3 vec, boolean merge) {
        if (merge) {
            FiguraVec3 rot = customization.getAnimRot();
            rot.add(-vec.x, -vec.y, vec.z);
            customization.setAnimRot(rot.x, rot.y, rot.z);
        } else {
            customization.setAnimRot(-vec.x, -vec.y, vec.z);
        }
    }
    public void globalAnimRot(FiguraVec3 vec, boolean merge) {
        /*FiguraModelPart part = parent;
        while (part != null) {
            FiguraVec3 rot = part.getAnimRot();
            vec.subtract(rot);
            part = part.parent;
        }*/
        animRotation(vec, merge);
    }
    public void animScale(FiguraVec3 vec, boolean merge) {
        if (merge) {
            FiguraVec3 scale = customization.getAnimScale();
            scale.multiply(vec);
            customization.setAnimScale(scale.x, scale.y, scale.z);
        } else {
            customization.setAnimScale(vec.x, vec.y, vec.z);
        }
    }

    // -- LUA BUSINESS --//


    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = LuaFunction.class,
                    argumentNames = "function"
            ),
            value = "model_part.set_pre_render"
    )
    public FiguraModelPart setPreRender(LuaFunction function) {
        this.preRender = function;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = LuaFunction.class,
                    argumentNames = "function"
            ),
            value = "model_part.set_mid_render"
    )
    public FiguraModelPart setMidRender(LuaFunction function) {
        this.midRender = function;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = LuaFunction.class,
                    argumentNames = "function"
            ),
            value = "model_part.set_post_render"
    )
    public FiguraModelPart setPostRender(LuaFunction function) {
        this.postRender = function;
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_name")
    public String getName() {
        return this.name;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_parent")
    public FiguraModelPart getParent() {
        return this.parent;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_children")
    public Map<Integer, FiguraModelPart> getChildren() {
        Map<Integer, FiguraModelPart> map = new HashMap<>();
        for (int i = 0; i < this.children.size(); i++)
            map.put(i + 1, this.children.get(i));
        return map;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = FiguraModelPart.class,
                    argumentNames = "part"
            ),
            value = "model_part.is_child_of"
    )
    public boolean isChildOf(@LuaNotNil FiguraModelPart part) {
        FiguraModelPart p = parent;
        while (p != null) {
            if (p == part)
                return true;
            p = p.parent;
        }

        return false;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_pos")
    public FiguraVec3 getPos() {
        return this.customization.getPos();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "pos"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "z"}
                    )
            },
            aliases = "pos",
            value = "model_part.set_pos"
    )
    public FiguraModelPart setPos(Object x, Double y, Double z) {
        FiguraVec3 vec = LuaUtils.parseVec3("setPos", x, y, z);
        this.customization.setPos(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart pos(Object x, Double y, Double z) {
        return setPos(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_anim_pos")
    public FiguraVec3 getAnimPos() {
        return this.customization.getAnimPos();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_true_pos")
    public FiguraVec3 getTruePos() {
        return this.getPos().add(this.getAnimPos());
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_rot")
    public FiguraVec3 getRot() {
        return this.customization.getRot();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "rot"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "z"}
                    )
            },
            aliases = "rot",
            value = "model_part.set_rot"
    )
    public FiguraModelPart setRot(Object x, Double y, Double z) {
        FiguraVec3 vec = LuaUtils.parseVec3("setRot", x, y, z);
        this.customization.setRot(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart rot(Object x, Double y, Double z) {
        return setRot(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_offset_rot")
    public FiguraVec3 getOffsetRot() {
        return this.customization.getOffsetRot();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "offsetRot"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "z"}
                    )
            },
            aliases = "offsetRot",
            value = "model_part.set_offset_rot"
    )
    public FiguraModelPart setOffsetRot(Object x, Double y, Double z) {
        FiguraVec3 vec = LuaUtils.parseVec3("setOffsetRot", x, y, z);
        this.customization.offsetRot(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart offsetRot(Object x, Double y, Double z) {
        return setOffsetRot(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_anim_rot")
    public FiguraVec3 getAnimRot() {
        return this.customization.getAnimRot();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_true_rot")
    public FiguraVec3 getTrueRot() {
        return this.getRot().add(this.getOffsetRot()).add(this.getAnimRot());
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_scale")
    public FiguraVec3 getScale() {
        return this.customization.getScale();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "scale"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "z"}
                    )
            },
            aliases = "scale",
            value = "model_part.set_scale"
    )
    public FiguraModelPart setScale(Object x, Double y, Double z) {
        FiguraVec3 vec = LuaUtils.parseOneArgVec("setScale", x, y, z, 1d);
        this.customization.setScale(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart scale(Object x, Double y, Double z) {
        return setScale(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_offset_scale")
    public FiguraVec3 getOffsetScale() {
        return this.customization.getOffsetScale();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "offsetScale"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "z"}
                    )
            },
            aliases = "offsetScale",
            value = "model_part.set_offset_scale"
    )
    public FiguraModelPart setOffsetScale(Object x, Double y, Double z) {
        FiguraVec3 vec = LuaUtils.parseOneArgVec("setOffsetScale", x, y, z, 1d);
        this.customization.offsetScale(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart offsetScale(Object x, Double y, Double z) {
        return setOffsetScale(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_anim_scale")
    public FiguraVec3 getAnimScale() {
        return this.customization.getAnimScale();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_true_scale")
    public FiguraVec3 getTrueScale() {
        return this.getScale().multiply(this.getOffsetScale()).multiply(this.getAnimScale());
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_pivot")
    public FiguraVec3 getPivot() {
        return this.customization.getPivot();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "pivot"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "z"}
                    )
            },
            aliases = "pivot",
            value = "model_part.set_pivot"
    )
    public FiguraModelPart setPivot(Object x, Double y, Double z) {
        FiguraVec3 vec = LuaUtils.parseVec3("setPivot", x, y, z);
        this.customization.setPivot(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart pivot(Object x, Double y, Double z) {
        return setPivot(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_offset_pivot")
    public FiguraVec3 getOffsetPivot() {
        return this.customization.getOffsetPivot();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec3.class,
                            argumentNames = "offsetPivot"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class, Double.class},
                            argumentNames = {"x", "y", "z"}
                    )
            },
            aliases = "offsetPivot",
            value = "model_part.set_offset_pivot"
    )
    public FiguraModelPart setOffsetPivot(Object x, Double y, Double z) {
        FiguraVec3 vec = LuaUtils.parseVec3("setOffsetPivot", x, y, z);
        this.customization.offsetPivot(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart offsetPivot(Object x, Double y, Double z) {
        return setOffsetPivot(x, y, z);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_true_pivot")
    public FiguraVec3 getTruePivot() {
        return this.getPivot().add(this.getOffsetPivot());
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_position_matrix")
    public FiguraMat4 getPositionMatrix() {
        this.customization.recalculate();
        return this.customization.getPositionMatrix();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_position_matrix_raw")
    public FiguraMat4 getPositionMatrixRaw() {
        return this.customization.getPositionMatrix();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_normal_matrix")
    public FiguraMat3 getNormalMatrix() {
        this.customization.recalculate();
        return this.customization.getNormalMatrix();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_normal_matrix_raw")
    public FiguraMat3 getNormalMatrixRaw() {
        return this.customization.getNormalMatrix();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = FiguraMat4.class,
                    argumentNames = "matrix"
            ),
            aliases = "matrix",
            value = "model_part.set_matrix"
    )
    public FiguraModelPart setMatrix(@LuaNotNil FiguraMat4 matrix) {
        this.customization.setMatrix(matrix);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart matrix(@LuaNotNil FiguraMat4 matrix) {
        return setMatrix(matrix);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_visible")
    public boolean getVisible() {
        FiguraModelPart part = this;
        while (part != null && part.customization.visible == true)
            part = part.parent;
        return part == null || part.customization.visible;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = Boolean.class,
                    argumentNames = "visible"
            ),
            aliases = "visible",
            value = "model_part.set_visible"
    )
    public FiguraModelPart setVisible(boolean bool) {
        this.customization.visible = bool;
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart visible(boolean bool) {
        return setVisible(bool);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_primary_render_type")
    public String getPrimaryRenderType() {
        FiguraRenderTypes renderType = this.customization.getPrimaryRenderType();
        return renderType == null ? null : renderType.name();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_secondary_render_type")
    public String getSecondaryRenderType() {
        FiguraRenderTypes renderType = this.customization.getSecondaryRenderType();
        return renderType == null ? null : renderType.name();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "renderType"
            ),
            aliases = "primaryRenderType",
            value = "model_part.set_primary_render_type"
    )
    public FiguraModelPart setPrimaryRenderType(String type) {
        try {
            this.customization.setPrimaryRenderType(type == null ? null : FiguraRenderTypes.valueOf(type.toUpperCase(Locale.US)));
            return this;
        } catch (Exception ignored) {
            throw new LuaError("Illegal RenderType: \"" + type + "\".");
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "renderType"
            ),
            aliases = "secondaryRenderType",
            value = "model_part.set_secondary_render_type"
    )
    public FiguraModelPart setSecondaryRenderType(String type) {
        try {
            this.customization.setSecondaryRenderType(type == null ? null : FiguraRenderTypes.valueOf(type.toUpperCase(Locale.US)));
            return this;
        } catch (Exception ignored) {
            throw new LuaError("Illegal RenderType: \"" + type + "\".");
        }
    }

    @LuaWhitelist
    public FiguraModelPart primaryRenderType(String type) {
        return setPrimaryRenderType(type);
    }

    @LuaWhitelist
    public FiguraModelPart secondaryRenderType(String type) {
        return setSecondaryRenderType(type);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_primary_texture")
    public Varargs getPrimaryTexture() {
        return LuaValue.varargsOf(getTextureType(customization.primaryTexture), getTextureValue(customization.primaryTexture));
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_secondary_texture")
    public Object getSecondaryTexture() {
        return LuaValue.varargsOf(getTextureType(customization.secondaryTexture), getTextureValue(customization.secondaryTexture));
    }

    private LuaValue getTextureType(TextureCustomization tex) {
        if (tex == null) return LuaValue.valueOf(FiguraTextureSet.OverrideType.PRIMARY.name());
        return LuaValue.valueOf(tex.getOverrideType().name());
    }

    private LuaValue getTextureValue(TextureCustomization tex) {
        if (tex == null) return LuaValue.NIL;
        Object val = tex.getValue();
        if (val == null) return LuaValue.NIL;
        if (val instanceof String str) return LuaValue.valueOf(str);
        return LuaValue.userdataOf(val);
    }



    @LuaWhitelist
    @LuaMethodDoc("model_part.get_primary_defined_textures")
    public Object getPrimaryDefinedTextures(Integer value) {
        if (value == null)  {
            throw new LuaError("Illegal argument nil to getPrimaryDefinedTextures, requires an int");
        }
        if (customization.primaryTexture == null) {
            LuaTable tbl = new LuaTable();
            FiguraTexture[] arr = this.textures.get(value).textures;
            tbl.set("main", arr[0] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[0]));
            tbl.set("emissive", arr[1] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[1]));
            tbl.set("specular", arr[2] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[2]));
            tbl.set("normal", arr[3] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[3]));
            return tbl;
        }
        return new LuaTable() {{
            set("main", LuaValue.userdataOf(customization.primaryTexture.getTexture(owner, textures.get(value == null ? 0 : value))));
        }};
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_secondary_defined_textures")
    public Object getSecondaryDefinedTextures(Integer value) {
        if (customization.secondaryTexture == null) {
            LuaTable tbl = new LuaTable();
            FiguraTexture[] arr = this.textures.get(value).textures;
            tbl.set("main", arr[0] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[0]));
            tbl.set("emissive", arr[1] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[1]));
            tbl.set("specular", arr[2] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[2]));
            tbl.set("normal", arr[3] == null ? LuaValue.NIL : LuaValue.userdataOf(arr[3]));
            return tbl;
        }
        return new LuaTable() {{
            set("main", LuaValue.userdataOf(customization.secondaryTexture.getTexture(owner, textures.get(value == null ? 0 : value))));
        }};
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = String.class,
                            argumentNames = "textureType"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {String.class, String.class},
                            argumentNames = {"resource", "path"}
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {String.class, FiguraTexture.class},
                            argumentNames = {"custom", "texture"}
                    )
            },
            aliases = "primaryTexture",
            value = "model_part.set_primary_texture"
    )
    public FiguraModelPart setPrimaryTexture(String type, Object x) {
        try {
            FiguraTextureSet.OverrideType overrideType;
            if (type == null) {
                overrideType = FiguraTextureSet.OverrideType.PRIMARY;
            } else {
                 overrideType = FiguraTextureSet.OverrideType.valueOf(type.toUpperCase(Locale.US));
            }
            checkTexture(overrideType, x);
            this.customization.primaryTexture = type == null ? null : new TextureCustomization(overrideType, x);
            return this;
        } catch (IllegalArgumentException ignored) {
            throw new LuaError("Invalid texture override type: " + type);
        }
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = String.class,
                            argumentNames = "textureType"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {String.class, String.class},
                            argumentNames = {"resource", "path"}
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {String.class, FiguraTexture.class},
                            argumentNames = {"custom", "texture"}
                    )
            },
            aliases = "secondaryTexture",
            value = "model_part.set_secondary_texture"
    )
    public FiguraModelPart setSecondaryTexture(String type, Object x) {
        try {
            FiguraTextureSet.OverrideType overrideType;
            if (type == null) {
                overrideType = FiguraTextureSet.OverrideType.SECONDARY;
            } else {
                overrideType = FiguraTextureSet.OverrideType.valueOf(type.toUpperCase(Locale.US));
            }
            checkTexture(overrideType, x);
            this.customization.secondaryTexture = type == null ? null : new TextureCustomization(overrideType, x);
            return this;
        } catch (IllegalArgumentException ignored) {
            throw new LuaError("Invalid texture override type: " + type);
        }
    }

    private void checkTexture(FiguraTextureSet.OverrideType type, Object value) {
        if (type.argumentType == null && value == null) return;

        if (type.argumentType == null) {
            throw new LuaError("\""+type.name()+"\n texture type requires no arguments!");
        }

        if (value == null || type.argumentType != value.getClass()) {
            throw new LuaError("\""+type.name()+"\" texture type requires argument type: " + type.typeName);
        }
    }

    @LuaWhitelist
    public FiguraModelPart primaryTexture(String type, Object x) {
        return setPrimaryTexture(type, x);
    }

    @LuaWhitelist
    public FiguraModelPart secondaryTexture(String type, Object x) {
        return setSecondaryTexture(type, x);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_textures")
    public List<FiguraTexture> getTextures() {
        List<FiguraTexture> list = new ArrayList<>();

        for (FiguraTextureSet set : textures) {
            for (FiguraTexture texture : set.textures) {
                if (texture != null)
                    list.add(texture);
            }
        }

        return list;
    }

    // -- 파츠 상자 · 시야 판정 · 자동 컬링 (하네스 M79 구조개편 T4) -- //
    // 상자는 «쉬는 자세» — 자기 정점 + 자식 상자(자식의 피벗 · 회전만 적용)의 합 · 파츠 좌표(px) · 처음 물을 때 한 번
    // 판정은 그 상자를 BOUNDS_SCALE 로 키워 savedPartToWorldMat 으로 옮긴 축 정렬 상자로 한다(애니 · 스크립트 움직임 여유)
    // ⚠ 숨긴 파츠는 행렬이 멈춘다 — 판정은 안 숨기는 부모 묶음에 부른다(setAutoCull 은 그 규칙을 안 외워도 되게)
    public static final double BOUNDS_SCALE = 1.5;
    public static final double VIEW_MARGIN = 0.5;      // 블록 — 바닐라 엔티티 컬링의 inflate(0.5) 와 같다
    public static final double AUTO_CULL_MARGIN = 0.5;
    public static final double OCCLUDE_MAX_DIST = 64;  // 블록 — 그보다 먼 상자는 레이를 쏘지 않는다
    private double[] restBounds;   // minX minY minZ maxX maxY maxZ · null = 다시 구한다
    private double[] customBounds; // part:setBounds
    public boolean autoCull, culled;
    public boolean autoCullSet; // Lua 가 setAutoCull · autoCull 을 불렀나 — 디스플레이 CEM 기본값(켬)보다 이긴다
    private long occludedFrame = -1;
    private boolean occludedCache;

    /** 이 파츠와 위 파츠들의 상자를 버린다 — 정점 · 자식이 바뀔 수 있을 때 */
    public void invalidateBounds() {
        for (FiguraModelPart p = this; p != null; p = p.parent)
            p.restBounds = null;
    }

    /** 파츠 좌표(px) 상자 · 정점이 하나도 없으면 null */
    public double[] localBounds() {
        if (customBounds != null)
            return customBounds;
        if (restBounds == null)
            restBounds = computeRestBounds();
        return restBounds[0] > restBounds[3] ? null : restBounds;
    }

    private double[] computeRestBounds() {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        if (vertices != null)
            for (List<Vertex> list : vertices.values())
                for (Vertex v : list)
                    grow(b, v.x, v.y, v.z);
        for (FiguraModelPart child : children) {
            double[] cb = child.localBounds();
            if (cb == null)
                continue;
            // 자식 좌표 → 이 파츠 좌표: 피벗 둘레 회전(블록벤치 쉬는 회전 · setRot) · 위치 · 크기 · 애니는 BOUNDS_SCALE 여유가 맡는다
            FiguraVec3 piv = child.customization.getPivot();
            FiguraVec3 rot = child.customization.getRot();
            FiguraMat4 m = FiguraMat4.of();
            m.translate(-piv.x, -piv.y, -piv.z);
            m.rotateZYX(rot.x, rot.y, rot.z);
            m.translate(piv.x, piv.y, piv.z);
            for (int i = 0; i < 8; i++) {
                FiguraVec3 p = m.apply(FiguraVec4.of(cb[(i & 1) == 0 ? 0 : 3], cb[(i & 2) == 0 ? 1 : 4], cb[(i & 4) == 0 ? 2 : 5], 1));
                grow(b, p.x, p.y, p.z);
            }
        }
        return b;
    }

    private static void grow(double[] b, double x, double y, double z) {
        if (x < b[0]) b[0] = x;
        if (y < b[1]) b[1] = y;
        if (z < b[2]) b[2] = z;
        if (x > b[3]) b[3] = x;
        if (y > b[4]) b[4] = y;
        if (z > b[5]) b[5] = z;
    }

    /** 월드 좌표 상자(블록) — localBounds 를 BOUNDS_SCALE 로 키워 마지막 월드 행렬로 옮긴 것 · 상자가 없으면 null */
    public double[] worldBounds() {
        double[] b = localBounds();
        if (b == null)
            return null;
        double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
        double hx = (b[3] - b[0]) / 2 * BOUNDS_SCALE, hy = (b[4] - b[1]) / 2 * BOUNDS_SCALE, hz = (b[5] - b[2]) / 2 * BOUNDS_SCALE;
        // savedPartToWorldMat 은 «피벗 기준» 좌표를 받는다(ImmediateFiguraRenderer.partToWorldMatrices)
        FiguraVec3 piv = customization.getPivot();
        double[] w = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i < 8; i++) {
            FiguraVec3 p = savedPartToWorldMat.apply(FiguraVec4.of(
                    cx + ((i & 1) == 0 ? -hx : hx) - piv.x,
                    cy + ((i & 2) == 0 ? -hy : hy) - piv.y,
                    cz + ((i & 4) == 0 ? -hz : hz) - piv.z, 1));
            grow(w, p.x, p.y, p.z);
        }
        return w;
    }

    /** 월드 상자가 이 시야에 걸치나(여유 블록) · 상자가 없으면 true(모르면 그린다) */
    public boolean boxInView(net.minecraft.client.renderer.culling.Frustum frustum, double margin) {
        double[] w = worldBounds();
        return w == null || frustum.isVisible(new net.minecraft.world.phys.AABB(
                w[0] - margin, w[1] - margin, w[2] - margin, w[3] + margin, w[4] + margin, w[5] + margin));
    }

    private Varargs boundsToLua(double[] b) {
        if (b == null || owner == null || owner.luaRuntime == null)
            return LuaValue.NIL;
        return LuaValue.varargsOf(
                owner.luaRuntime.typeManager.javaToLua(FiguraVec3.of(b[0], b[1], b[2])).arg1(),
                owner.luaRuntime.typeManager.javaToLua(FiguraVec3.of(b[3], b[4], b[5])).arg1());
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_bounds")
    public Varargs getBounds() {
        return boundsToLua(localBounds());
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload,
                    @LuaMethodOverload(
                            argumentTypes = {FiguraVec3.class, FiguraVec3.class},
                            argumentNames = {"min", "max"}
                    )
            },
            value = "model_part.set_bounds"
    )
    public FiguraModelPart setBounds(FiguraVec3 min, FiguraVec3 max) {
        if (min == null || max == null) {
            customBounds = null;
        } else {
            customBounds = new double[]{Math.min(min.x, max.x), Math.min(min.y, max.y), Math.min(min.z, max.z),
                    Math.max(min.x, max.x), Math.max(min.y, max.y), Math.max(min.z, max.z)};
        }
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart bounds(FiguraVec3 min, FiguraVec3 max) {
        return setBounds(min, max);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_world_bounds")
    public Varargs getWorldBounds() {
        return boundsToLua(worldBounds());
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload,
                    @LuaMethodOverload(
                            argumentTypes = Double.class,
                            argumentNames = "margin"
                    )
            },
            value = "model_part.is_in_view"
    )
    public boolean isInView(Double margin) {
        return boxInView(net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().getCullFrustum(),
                margin == null ? VIEW_MARGIN : margin);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.is_occluded")
    public boolean isOccluded() {
        long frame = org.figuramc.figura.utils.RenderUtils.frameNo;
        if (occludedFrame != frame) {
            occludedFrame = frame;
            occludedCache = computeOccluded();
        }
        return occludedCache;
    }

    // 확실할 때만 true — ① Sodium 이 그 구역을 안 보이는 것으로 안다 ② 카메라에서 상자 중심 + 모서리 8점으로 쏜 레이 9개가
    // 전부 «불투명 꽉 찬 블록» 에 막힌다(유리 · 반블록 · 잎은 막힘이 아니다) · 그 밖은 false(의심스러우면 그린다)
    private boolean computeOccluded() {
        double[] w = worldBounds();
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (w == null || mc.level == null)
            return false;
        if (org.figuramc.figura.compat.SodiumCompat.boxHidden(w[0], w[1], w[2], w[3], w[4], w[5]))
            return true;
        net.minecraft.world.phys.Vec3 cam = mc.gameRenderer.mainCamera().position();
        double cx = (w[0] + w[3]) / 2, cy = (w[1] + w[4]) / 2, cz = (w[2] + w[5]) / 2;
        if (cam.distanceToSqr(cx, cy, cz) > OCCLUDE_MAX_DIST * OCCLUDE_MAX_DIST)
            return false;
        if (w[0] <= cam.x && cam.x <= w[3] && w[1] <= cam.y && cam.y <= w[4] && w[2] <= cam.z && cam.z <= w[5])
            return false; // 카메라가 상자 안
        if (!rayBlocked(mc.level, cam, new net.minecraft.world.phys.Vec3(cx, cy, cz)))
            return false;
        for (int i = 0; i < 8; i++) {
            net.minecraft.world.phys.Vec3 p = new net.minecraft.world.phys.Vec3(w[(i & 1) == 0 ? 0 : 3], w[(i & 2) == 0 ? 1 : 4], w[(i & 4) == 0 ? 2 : 5]);
            if (!rayBlocked(mc.level, cam, p))
                return false;
        }
        return true;
    }

    private static boolean rayBlocked(net.minecraft.world.level.Level level, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) {
        Boolean hit = net.minecraft.world.level.BlockGetter.traverseBlocks(from, to, level,
                (lv, pos) -> lv.getBlockState(pos).isSolidRender() ? Boolean.TRUE : null,
                lv -> Boolean.FALSE);
        return hit != null && hit;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = Boolean.class,
                    argumentNames = "enabled"
            ),
            value = "model_part.set_auto_cull"
    )
    public FiguraModelPart setAutoCull(Boolean enabled) {
        this.autoCullSet = true;
        this.autoCull = enabled != null && enabled;
        if (!this.autoCull)
            this.culled = false;
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart autoCull(Boolean enabled) {
        return setAutoCull(enabled);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_auto_cull")
    public boolean getAutoCull() {
        return autoCull;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.is_culled")
    public boolean isCulled() {
        return culled;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.part_to_world_matrix")
    public FiguraMat4 partToWorldMatrix() {
        return this.savedPartToWorldMat.copy();
    }

    // ★ FirstPerson 파츠 피벗의 화면 위치 — 화면 가운데 기준 GUI 픽셀(+x 오른쪽 · +y 아래 · renderer:setCrosshairOffset 와 같은 단위)
    //   마지막 FirstPerson 패스에서 이 파츠가 안 그려졌거나(3인칭 · 숨김 · 다른 부모) 그 패스가 0.1초 넘게 멈췄거나 카메라 뒤면 nil
    @LuaWhitelist
    @LuaMethodDoc("model_part.get_first_person_screen_pos")
    public FiguraVec2 getFirstPersonScreenPos() {
        if (owner == null || owner.fpRenderStamp == 0 || savedFirstPersonStamp != owner.fpRenderStamp)
            return null;
        if (System.nanoTime() - owner.fpRenderStamp > 100_000_000L)
            return null;
        FiguraVec3 view = savedFirstPersonMat.apply(0d, 0d, 0d);
        // ⚠ 저장 행렬은 카메라 공간과 Y축 180° 어긋난다(x · z 반대 — 실측: 앞 왼쪽 큐브가 뒤 오른쪽으로 나왔다) → 투영 전에 되돌린다
        org.joml.Vector4f clip = new org.joml.Vector4f((float) -view.x, (float) view.y, (float) -view.z, 1f);
        owner.fpProjection.transform(clip);
        if (clip.w() <= 1e-6f)
            return null;
        com.mojang.blaze3d.platform.Window window = net.minecraft.client.Minecraft.getInstance().getWindow();
        return FiguraVec2.of(clip.x() / clip.w() * window.getGuiScaledWidth() / 2d, -clip.y() / clip.w() * window.getGuiScaledHeight() / 2d);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_texture_size")
    public FiguraVec2 getTextureSize() {
        if (this.textureWidth == -1 || this.textureHeight == -1) {
            if (this.customization.partType == PartCustomization.PartType.GROUP)
                throw new LuaError("Cannot get the texture size of groups!");
            else
                throw new LuaError("Cannot get texture size of part, it has multiple different-sized textures!");
        }

        return FiguraVec2.of(this.textureWidth, this.textureHeight);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec2.class,
                            argumentNames = "uv"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class},
                            argumentNames = {"u", "v"}
                    )
            },
            aliases = "uv",
            value = "model_part.set_uv")
    public FiguraModelPart setUV(Object x, Double y) {
        this.customization.uvMatrix.reset();
        FiguraVec2 uv = LuaUtils.parseVec2("setUV", x, y);
        this.customization.uvMatrix.translate(uv.x % 1, uv.y % 1);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart uv(Object x, Double y) {
        return setUV(x, y);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_uv")
    public FiguraVec2 getUV() {
        return this.customization.uvMatrix.apply(0d, 0d);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec2.class,
                            argumentNames = "uv"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Double.class, Double.class},
                            argumentNames = {"u", "v"}
                    )
            },
            aliases = "uvPixels",
            value = "model_part.set_uv_pixels")
    public FiguraModelPart setUVPixels(Object x, Double y) {
        if (this.textureWidth == -1 || this.textureHeight == -1) {
            if (this.customization.partType == PartCustomization.PartType.GROUP) {
                for (FiguraModelPart child : children)
                    child.setUVPixels(x, y);
                return this;
            } else
                throw new LuaError("Cannot call setUVPixels on parts with multiple texture sizes!");
        }

        this.customization.uvMatrix.reset();
        FiguraVec2 uv = LuaUtils.parseVec2("setUVPixels", x, y);
        uv.divide(this.textureWidth, this.textureHeight);
        this.customization.uvMatrix.translate(uv.x, uv.y);

        return this;
    }

    @LuaWhitelist
    public FiguraModelPart uvPixels(Object x, Double y) {
        return setUVPixels(x, y);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_uv_pixels")
    public FiguraVec2 getUVPixels() {
        if (this.textureWidth == -1 || this.textureHeight == -1) {
            if (this.customization.partType == PartCustomization.PartType.GROUP)
                throw new LuaError("Cannot call getUVPixels on groups!");
            else
                throw new LuaError("Cannot call getUVPixels on parts with multiple texture sizes!");
        }

        return getUV().multiply(this.textureWidth, this.textureHeight);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = FiguraMat3.class,
                    argumentNames = "matrix"
            ),
            aliases = "uvMatrix",
            value = "model_part.set_uv_matrix")
    public FiguraModelPart setUVMatrix(@LuaNotNil FiguraMat3 matrix) {
        this.customization.uvMatrix.set(matrix);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart uvMatrix(@LuaNotNil FiguraMat3 matrix) {
        return setUVMatrix(matrix);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_uv_matrix")
    public FiguraMat3 getUVMatrix() {
        return this.customization.uvMatrix;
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
            aliases = "color",
            value = "model_part.set_color")
    public FiguraModelPart setColor(Object r, Double g, Double b) {
        FiguraVec3 vec = LuaUtils.parseOneArgVec("setColor", r, g, b, 1d);
        this.customization.color.set(vec);
        this.customization.color2.set(vec);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart color(Object r, Double g, Double b) {
        return setColor(r, g, b);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_color")
    public FiguraVec3 getColor() {
        return getPrimaryColor().add(getSecondaryColor()).scale(0.5);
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
            aliases = "primaryColor",
            value = "model_part.set_primary_color")
    public FiguraModelPart setPrimaryColor(Object r, Double g, Double b) {
        this.customization.color.set(LuaUtils.parseOneArgVec("setPrimaryColor", r, g, b, 1d));
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart primaryColor(Object r, Double g, Double b) {
        return setPrimaryColor(r, g, b);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_primary_color")
    public FiguraVec3 getPrimaryColor() {
        return this.customization.color.copy();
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
            aliases = "secondaryColor",
            value = "model_part.set_secondary_color")
    public FiguraModelPart setSecondaryColor(Object r, Double g, Double b) {
        this.customization.color2.set(LuaUtils.parseOneArgVec("setSecondaryColor", r, g, b, 1d));
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart secondaryColor(Object r, Double g, Double b) {
        return setSecondaryColor(r, g, b);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_secondary_color")
    public FiguraVec3 getSecondaryColor() {
        return this.customization.color2.copy();
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = Float.class,
                    argumentNames = "opacity"
            ),
            aliases = "opacity",
            value = "model_part.set_opacity")
    public FiguraModelPart setOpacity(Float opacity) {
        this.customization.alpha = opacity;
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart opacity(Float opacity) {
        return setOpacity(opacity);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_opacity")
    public Float getOpacity() {
        return this.customization.alpha;
    }

    // ── 파츠별 바닐라 발광 ────────────────────────────────────────────────
    // ⚠ 파라미터는 반드시 박싱 Boolean 이어야 한다. 원시 boolean 으로 두면 LuaTypeManager 가
    //   nil 을 false 로 떨궈 "nil = 상속" 이 죽는다.
    // ★ false(물려받은 값 포함)는 엔티티 발광(발광 포션 · 팀 발광) 바깥선에서도 뺀다(26.4 — ImmediateFiguraRenderer.glowColorOf).
    // 26.3 가지 첫 판은 값만 저장한다 — 발광 패스는 아직 옮기지 않았다(M43)

    @LuaWhitelist
    public FiguraModelPart setGlow(Boolean glow) {
        this.customization.glow = glow;
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart glow(Boolean glow) {
        return setGlow(glow);
    }

    @LuaWhitelist
    public Boolean getGlow() {
        return this.customization.glow;
    }

    @LuaWhitelist
    public FiguraModelPart setGlowColor(Object r, Double g, Double b) {
        this.customization.glowColor = LuaUtils.nullableVec3("setGlowColor", r, g, b);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart glowColor(Object r, Double g, Double b) {
        return setGlowColor(r, g, b);
    }

    @LuaWhitelist
    public FiguraVec3 getGlowColor() {
        return this.customization.glowColor;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec2.class,
                            argumentNames = "light"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class},
                            argumentNames = {"blockLight", "skyLight"}
                    )
            },
            aliases = "light",
            value = "model_part.set_light")
    public FiguraModelPart setLight(Object light, Double skyLight) {
        if (light == null) {
            this.customization.light = null;
            return this;
        }

        FiguraVec2 lightVec = LuaUtils.parseVec2("setLight", light, skyLight);
        this.customization.light = LightCoordsUtil.pack((int) lightVec.x, (int) lightVec.y);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart light(Object light, Double skyLight) {
        return setLight(light, skyLight);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_light")
    public FiguraVec2 getLight() {
        Integer light = this.customization.light;
        return light == null ? null : FiguraVec2.of(LightCoordsUtil.block(light), LightCoordsUtil.sky(light));
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = FiguraVec2.class,
                            argumentNames = "overlay"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {Integer.class, Integer.class},
                            argumentNames = {"whiteOverlay", "hurtOverlay"}
                    )
            },
            aliases = "overlay",
            value = "model_part.set_overlay")
    public FiguraModelPart setOverlay(Object whiteOverlay, Double hurtOverlay) {
        if (whiteOverlay == null) {
            this.customization.overlay = null;
            return this;
        }

        FiguraVec2 overlayVec = LuaUtils.parseVec2("setOverlay", whiteOverlay, hurtOverlay);
        this.customization.overlay = OverlayTexture.pack((int) overlayVec.x, (int) overlayVec.y);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart overlay(Object whiteOverlay, Double hurtOverlay) {
        return setOverlay(whiteOverlay, hurtOverlay);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_overlay")
    public FiguraVec2 getOverlay() {
        Integer overlay = this.customization.overlay;
        return overlay == null ? null : FiguraVec2.of(overlay & 0xFFFF, overlay >> 16);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "parentType"
            ),
            aliases = "parentType",
            value = "model_part.set_parent_type")
    public FiguraModelPart setParentType(String parent) {
        ParentType oldParent = this.parentType;
        this.parentType = ParentType.get(parent);

        if ((oldParent.isSeparate || this.parentType.isSeparate) && oldParent != this.parentType)
            owner.renderer.sortParts();

        this.customization.vanillaVisible = null;
        this.customization.needsMatrixRecalculation = true;
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart parentType(String parent) {
        return setParentType(parent);
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "hudLevel"
            ),
            aliases = "hudLevel",
            value = "model_part.set_hud_level")
    public FiguraModelPart setHudLevel(String level) {
        this.hudLevel = HudLevel.get(level);
        return this;
    }

    @LuaWhitelist
    public FiguraModelPart hudLevel(String level) {
        return setHudLevel(level);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_hud_level")
    public String getHudLevel() {
        return this.hudLevel == null ? null : this.hudLevel.name();
    }

    /** 실제 층 — 자기 값 · 없으면 가장 가까운 조상 값 · 끝까지 없으면 BOTTOM */
    public HudLevel getEffectiveHudLevel() {
        for (FiguraModelPart p = this; p != null; p = p.parent)
            if (p.hudLevel != null)
                return p.hudLevel;
        return HudLevel.BOTTOM;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_parent_type")
    public String getParentType() {
        return this.parentType == null ? null : this.parentType.name();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_type")
    public String getType() {
        return this.customization.partType.name();
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.override_vanilla_rot")
    public boolean overrideVanillaRot() {
        return (animationOverride & 1) == 1;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.override_vanilla_pos")
    public boolean overrideVanillaPos() {
        return (animationOverride & 2) == 2;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.override_vanilla_scale")
    public boolean overrideVanillaScale() {
        return (animationOverride & 4) == 4;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "taskName"
            ),
            value = "model_part.new_text")
    public TextTask newText(@LuaNotNil String name) {
        TextTask task = new TextTask(name, owner, this);
        this.renderTasks.put(name, task);
        return task;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "taskName"
            ),
            value = "model_part.new_item")
    public ItemTask newItem(@LuaNotNil String name) {
        ItemTask task = new ItemTask(name, owner, this);
        this.renderTasks.put(name, task);
        return task;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "taskName"
            ),
            value = "model_part.new_block")
    public BlockTask newBlock(@LuaNotNil String name) {
        BlockTask task = new BlockTask(name, owner, this);
        this.renderTasks.put(name, task);
        return task;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "taskName"
            ),
            value = "model_part.new_sprite")
    public SpriteTask newSprite(@LuaNotNil String name) {
        SpriteTask task = new SpriteTask(name, owner, this);
        this.renderTasks.put(name, task);
        return task;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "taskName"
            ),
            value = "model_part.new_entity")
    public EntityTask newEntity(@LuaNotNil String name) {
        EntityTask task = new EntityTask(name, owner, this);
        this.renderTasks.put(name, task);
        return task;
    }

    @LuaWhitelist
    @LuaMethodDoc(overloads = @LuaMethodOverload(argumentTypes = RenderTask.class, argumentNames = "renderTask"), value = "model_part.add_task")
    public RenderTask addTask(@LuaNotNil RenderTask renderTask) {
        this.renderTasks.put(renderTask.getName(), renderTask);
        return renderTask;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(returnType = Map.class),
                    @LuaMethodOverload(
                            argumentTypes = String.class,
                            argumentNames = "taskName",
                            returnType = RenderTask.class
                    )
            },
            value = "model_part.get_task")
    public Object getTask(String name) {
        if (name != null)
            return this.renderTasks.get(name);
        else
            return this.renderTasks;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload,
                    @LuaMethodOverload(argumentTypes = String.class, argumentNames = "taskName"),
                    @LuaMethodOverload(argumentTypes = RenderTask.class, argumentNames = "renderTask")
            },
            value = "model_part.remove_task")
    public FiguraModelPart removeTask(Object x) {
        if (x instanceof String s)
            this.renderTasks.remove(s);
        else if (x instanceof RenderTask t)
            this.renderTasks.remove(t.getName());
        else if (x == null)
            this.renderTasks.clear();
        else
            throw new LuaError("Illegal argument to removeTask(): " + x.getClass().getSimpleName());
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.remove")
    public FiguraModelPart remove() {
        if (parent != null)
            this.parent.removeChild(this);

        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "textureID"
            ),
            value = "model_part.get_vertices"
    )
    public List<Vertex> getVertices(@LuaNotNil String textureID) {
        invalidateBounds();
        int index = -1;
        for (int i = 0; i < textures.size(); i++) {
            if (textureID.equals(textures.get(i).name)) {
                index = i;
                break;
            }
        }
        return vertices.get(index);
    }

    @LuaWhitelist
    @LuaMethodDoc("model_part.get_all_vertices")
    public Map<String, List<Vertex>> getAllVertices() {
        invalidateBounds();
        Map<String, List<Vertex>> map = new HashMap<>();
        for (int i = 0; i < textures.size(); i++) {
            List<Vertex> list = vertices.get(i);
            if (list != null) map.put(textures.get(i).name, list);
        }
        return map;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = FiguraModelPart.class,
                    argumentNames = "part"
            ),
            value = "model_part.move_to"
    )
    public FiguraModelPart moveTo(@LuaNotNil FiguraModelPart part) {
        if (part == this)
            throw new LuaError("Fractal, cannot parent part to itself");

        if (parent != null) {
            parent.invalidateBounds();
            parent.children.remove(this);
            parent.childCache.remove(this.name);
        }
        part.invalidateBounds();
        part.children.add(this);
        if(part.childCache.get(this.name) == null)
            part.childCache.put(this.name, this);
        this.parent = part;

        if (this.parentType.isSeparate)
            owner.renderer.sortParts();
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = FiguraModelPart.class,
                    argumentNames = "part"
            ),
            value = "model_part.add_child"
    )
    public FiguraModelPart addChild(@LuaNotNil FiguraModelPart part) {
        if (part == this)
            throw new LuaError("Fractal, cannot parent part to itself");

        FiguraModelPart parent = this.parent;
        while (parent != null) {
            if (part == parent)
                throw new LuaError("Cannot add child that's already parent of this part");
            parent = parent.parent;
        }

        invalidateBounds();
        this.children.add(part);
        if(this.childCache.get(part.name) == null)
            this.childCache.put(part.name, part);
        part.parent = this;

        if (part.parentType.isSeparate)
            owner.renderer.sortParts();

        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = FiguraModelPart.class,
                    argumentNames = "part"
            ),
            value = "model_part.remove_child"
    )
    public FiguraModelPart removeChild(@LuaNotNil FiguraModelPart part) {
        if (this.children.contains(part)) {
            invalidateBounds();
            this.children.remove(part);
            this.childCache.remove(part.name);
            part.parent = null;

            // Since any part arbitrarily down the tree could have a parent
            // type marked as separate, this is pretty much required.
            owner.renderer.sortParts();
        }
        return this;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = @LuaMethodOverload(
                    argumentTypes = String.class,
                    argumentNames = "name"
            ),
            value = "model_part.copy"
    )
    public FiguraModelPart copy(String name) {
		if (name == null) name = this.name;
        PartCustomization customization = new PartCustomization();
        this.customization.copyTo(customization);
        FiguraModelPart result = new FiguraModelPart(owner, name, customization, copyVertices(), new ArrayList<>(children), formatVersion);
        result.facesByTexture = new ArrayList<>(facesByTexture);
        result.textures = new ArrayList<>(textures);
        result.parentType = parentType;
        result.hudLevel = hudLevel;
        result.textureHeight = textureHeight;
        result.textureWidth = textureWidth;

        if (parentType.isSeparate)
            owner.renderer.sortParts();

        return result;
    }

    @LuaWhitelist
    @LuaMethodDoc(
            overloads = {
                    @LuaMethodOverload(
                            argumentTypes = String.class,
                            argumentNames = "name"
                    ),
                    @LuaMethodOverload(
                            argumentTypes = {String.class, String.class},
                            argumentNames = {"name", "parentType"}
                    )
            },
            value = "model_part.new_part"
    )
    public FiguraModelPart newPart(@LuaNotNil String name, String parentType) {
        FiguraModelPart newer = new FiguraModelPart(owner, name,
                new PartCustomization(),
                new HashMap<>(),
                new ArrayList<>()
        );
        newer.facesByTexture = new ArrayList<>();
        newer.textures = new ArrayList<>();

        addChild(newer);

        newer.setPivot(this.getPivot(), null, null);
        if (parentType != null)
            newer.setParentType(parentType);

        return newer;
    }

    // -- METAMETHODS --// 
    @LuaWhitelist
    public Object __index(String key) {
        if (key == null) return null;

        if (this.childCache.containsKey(key))
            return this.childCache.get(key);

        for (FiguraModelPart child : this.children)
            if (child.name.equals(key)) {
                this.childCache.put(key, child);
                return child;
            }

        this.childCache.put(key, null);

        return switch (key) {
            case "preRender" -> preRender;
            case "midRender" -> midRender;
            case "postRender" -> postRender;
            default -> null;
        };
    }

    @LuaWhitelist
    public void __newindex(@LuaNotNil String key, LuaFunction value) {
        switch (key) {
            case "preRender" -> preRender = value;
            case "midRender" -> midRender = value;
            case "postRender" -> postRender = value;
            default -> throw new LuaError("Cannot assign value on key \"" + key + "\"");
        }
    }

    @Override
    public int compareTo(FiguraModelPart o) {
        if (this.isChildOf(o))
            return 1;
        else if (o.isChildOf(this))
            return -1;
        else
            return 0;
    }

    @Override
    public String toString() {
        return name + " (ModelPart)";
    }
}
