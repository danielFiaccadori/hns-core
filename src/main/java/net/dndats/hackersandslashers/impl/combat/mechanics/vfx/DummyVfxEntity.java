package net.dndats.hackersandslashers.impl.combat.mechanics.vfx;

import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/**
 * Ephemeral visual effects entity spawned by HnScript or combat abilities.
 * Renders custom Blockbench models/animations or billboard visual effects at world coordinates,
 * strictly handling visual rendering, spatial orientation, and lifetime decay.
 */
public class DummyVfxEntity extends Entity {

    private static final EntityDataAccessor<String> MODEL_ID =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TEXTURE_ID =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> ANIMATION_ID =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> ANIMATION_NAME =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> ANIM_SPEED =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> ROOT_BONE =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> SCALE =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MAX_LIFE =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> ORIENTATION =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> PITCH =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ROLL =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> RENDER_PARAMS =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);

    private String cachedRenderParamsJson = null;
    private VfxRenderParameters cachedRenderParams = null;

    /**
     * Marks a VFX instance spawned purely client-side (e.g. {@code for self}) so it self-discards on expiration.
     */
    private boolean clientLocal = false;

    public DummyVfxEntity(EntityType<? extends DummyVfxEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public DummyVfxEntity(Level level, double x, double y, double z, float yaw,
                          String modelId, String animationId, int maxLife, float scale) {
        this(ModEntities.DUMMY_VFX.get(), level);
        this.setPos(x, y, z);
        this.setYRot(yaw);
        this.entityData.set(MODEL_ID, modelId != null ? modelId : "");
        this.entityData.set(ANIMATION_ID, animationId != null ? animationId : "");
        this.entityData.set(SCALE, scale);
        this.entityData.set(MAX_LIFE, Math.max(1, maxLife));
        this.entityData.set(AGE, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        builder.define(MODEL_ID, "");
        builder.define(TEXTURE_ID, "");
        builder.define(ANIMATION_ID, "");
        builder.define(ANIMATION_NAME, "");
        builder.define(ANIM_SPEED, 1.0f);
        builder.define(ROOT_BONE, "");
        builder.define(SCALE, 1.0f);
        builder.define(MAX_LIFE, 40);
        builder.define(AGE, 0);
        builder.define(ORIENTATION, "ground");
        builder.define(PITCH, 0.0f);
        builder.define(ROLL, 0.0f);
        builder.define(RENDER_PARAMS, "{}");
    }

    public String getModelId() {
        return this.entityData.get(MODEL_ID);
    }

    public String getTextureId() {
        return this.entityData.get(TEXTURE_ID);
    }

    public void setTextureId(String textureId) {
        this.entityData.set(TEXTURE_ID, textureId != null ? textureId : "");
    }

    public String getAnimationId() {
        return this.entityData.get(ANIMATION_ID);
    }

    public String getAnimationName() {
        return this.entityData.get(ANIMATION_NAME);
    }

    public void setAnimationName(String animationName) {
        this.entityData.set(ANIMATION_NAME, animationName != null ? animationName : "");
    }

    public float getAnimSpeed() {
        return this.entityData.get(ANIM_SPEED);
    }

    public void setAnimSpeed(float animSpeed) {
        this.entityData.set(ANIM_SPEED, animSpeed);
    }

    public String getRootBone() {
        return this.entityData.get(ROOT_BONE);
    }

    public void setRootBone(String rootBone) {
        this.entityData.set(ROOT_BONE, rootBone != null ? rootBone : "");
    }

    public float getVfxScale() {
        return this.entityData.get(SCALE);
    }

    public int getMaxLife() {
        return this.entityData.get(MAX_LIFE);
    }

    public int getAge() {
        return this.entityData.get(AGE);
    }

    public String getOrientation() {
        return this.entityData.get(ORIENTATION);
    }

    public void setOrientation(String orientation) {
        this.entityData.set(ORIENTATION, orientation != null ? orientation : "ground");
    }

    public float getVfxPitch() {
        return this.entityData.get(PITCH);
    }

    public void setVfxPitch(float pitch) {
        this.entityData.set(PITCH, pitch);
    }

    public float getVfxRoll() {
        return this.entityData.get(ROLL);
    }

    public void setVfxRoll(float roll) {
        this.entityData.set(ROLL, roll);
    }

    /**
     * @return Serialized JSON string of the synchronized {@link VfxRenderParameters}.
     */
    public String getRenderParametersJson() {
        return this.entityData.get(RENDER_PARAMS);
    }

    /**
     * Sets and synchronizes the shared {@link VfxRenderParameters} for this VFX entity.
     */
    public void setRenderParameters(VfxRenderParameters params) {
        VfxRenderParameters safe = params != null ? params : VfxRenderParameters.defaults(AnimatableChannelLoader.DEFAULT_LINEAR_FADE_OUT_ID);
        String json = safe.toJson().toString();
        this.entityData.set(RENDER_PARAMS, json);
        this.cachedRenderParamsJson = json;
        this.cachedRenderParams = safe;
    }

    /**
     * Resolves and caches the shared {@link VfxRenderParameters} for rendering.
     */
    public VfxRenderParameters getRenderParameters() {
        String raw = getRenderParametersJson();
        if (this.cachedRenderParams != null && raw.equals(this.cachedRenderParamsJson)) {
            return this.cachedRenderParams;
        }
        try {
            if (raw != null && !raw.isBlank()) {
                var parsed = JsonParser.parseString(raw);
                if (parsed.isJsonObject()) {
                    this.cachedRenderParams = VfxRenderParameters.fromBlockJson(parsed.getAsJsonObject(), AnimatableChannelLoader.DEFAULT_LINEAR_FADE_OUT_ID);
                    this.cachedRenderParamsJson = raw;
                    return this.cachedRenderParams;
                }
            }
        } catch (Exception ignored) {}
        this.cachedRenderParams = VfxRenderParameters.defaults(AnimatableChannelLoader.DEFAULT_LINEAR_FADE_OUT_ID);
        this.cachedRenderParamsJson = raw;
        return this.cachedRenderParams;
    }

    public float getLifeRatio(float partialTick) {
        int max = getMaxLife();
        if (max <= 0) return 1.0f;
        return Math.min(1.0f, ((float) getAge() + partialTick) / (float) max);
    }

    public void setClientLocal(boolean clientLocal) {
        this.clientLocal = clientLocal;
    }

    public boolean isClientLocal() {
        return this.clientLocal;
    }

    @Override
    public void tick() {
        super.tick();

        int age = getAge() + 1;
        this.entityData.set(AGE, age);

        if (!level().isClientSide() || this.clientLocal) {
            if (age >= getMaxLife()) {
                this.discard();
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        if (tag.contains("ModelId")) this.entityData.set(MODEL_ID, tag.getString("ModelId"));
        if (tag.contains("TextureId")) this.entityData.set(TEXTURE_ID, tag.getString("TextureId"));
        if (tag.contains("AnimationId")) this.entityData.set(ANIMATION_ID, tag.getString("AnimationId"));
        if (tag.contains("AnimationName")) this.entityData.set(ANIMATION_NAME, tag.getString("AnimationName"));
        if (tag.contains("AnimSpeed")) this.entityData.set(ANIM_SPEED, tag.getFloat("AnimSpeed"));
        if (tag.contains("RootBone")) this.entityData.set(ROOT_BONE, tag.getString("RootBone"));
        if (tag.contains("Scale")) this.entityData.set(SCALE, tag.getFloat("Scale"));
        if (tag.contains("MaxLife")) this.entityData.set(MAX_LIFE, tag.getInt("MaxLife"));
        if (tag.contains("Age")) this.entityData.set(AGE, tag.getInt("Age"));
        if (tag.contains("Orientation")) this.entityData.set(ORIENTATION, tag.getString("Orientation"));
        if (tag.contains("Pitch")) this.entityData.set(PITCH, tag.getFloat("Pitch"));
        if (tag.contains("Roll")) this.entityData.set(ROLL, tag.getFloat("Roll"));
        if (tag.contains("RenderParams")) {
            this.entityData.set(RENDER_PARAMS, tag.getString("RenderParams"));
            this.cachedRenderParams = null;
        }
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        tag.putString("ModelId", getModelId());
        tag.putString("TextureId", getTextureId());
        tag.putString("AnimationId", getAnimationId());
        tag.putString("AnimationName", getAnimationName());
        tag.putFloat("AnimSpeed", getAnimSpeed());
        tag.putString("RootBone", getRootBone());
        tag.putFloat("Scale", getVfxScale());
        tag.putInt("MaxLife", getMaxLife());
        tag.putInt("Age", getAge());
        tag.putString("Orientation", getOrientation());
        tag.putFloat("Pitch", getVfxPitch());
        tag.putFloat("Roll", getVfxRoll());
        tag.putString("RenderParams", getRenderParametersJson());
    }
}

