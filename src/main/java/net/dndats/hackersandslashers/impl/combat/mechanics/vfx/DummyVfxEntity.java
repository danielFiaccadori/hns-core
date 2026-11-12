package net.dndats.hackersandslashers.impl.combat.mechanics.vfx;

import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Ephemeral visual effects entity spawned by HnScript or combat abilities.
 * Renders custom Blockbench models/animations or billboard visual effects at world coordinates,
 * supporting lifetime management, area damage, and enemy pulling/knockback.
 */
public class DummyVfxEntity extends Entity {

    private static final EntityDataAccessor<String> MODEL_ID =
            SynchedEntityData.defineId(DummyVfxEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> ANIMATION_ID =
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

    private @Nullable UUID ownerUuid = null;
    private float damage = 0.0f;
    private float damageRadius = 2.0f;
    private double knockbackStrength = 0.0;
    private boolean pullToCenter = false;
    private boolean hasDealtDamage = false;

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
        builder.define(ANIMATION_ID, "");
        builder.define(SCALE, 1.0f);
        builder.define(MAX_LIFE, 40);
        builder.define(AGE, 0);
        builder.define(ORIENTATION, "ground");
        builder.define(PITCH, 0.0f);
        builder.define(ROLL, 0.0f);
    }

    public String getModelId() {
        return this.entityData.get(MODEL_ID);
    }

    public String getAnimationId() {
        return this.entityData.get(ANIMATION_ID);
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

    public float getLifeRatio(float partialTick) {
        int max = getMaxLife();
        if (max <= 0) return 1.0f;
        return Math.min(1.0f, ((float) getAge() + partialTick) / (float) max);
    }

    public void setCombatEffects(UUID owner, float damage, float radius, double knockback, boolean pull) {
        this.ownerUuid = owner;
        this.damage = damage;
        this.damageRadius = radius;
        this.knockbackStrength = knockback;
        this.pullToCenter = pull;
    }

    @Override
    public void tick() {
        super.tick();

        int age = getAge() + 1;
        this.entityData.set(AGE, age);

        if (!level().isClientSide()) {
            if (this.damage > 0 && !this.hasDealtDamage) {
                applyCombatImpact();
                this.hasDealtDamage = true;
            }

            if (age >= getMaxLife()) {
                this.discard();
            }
        }
    }

    private void applyCombatImpact() {
        AABB area = getBoundingBox().inflate(this.damageRadius);
        Player ownerPlayer = this.ownerUuid != null ? level().getPlayerByUUID(this.ownerUuid) : null;

        List<LivingEntity> targets = level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e != ownerPlayer && e.isAlive() && !e.isSpectator());

        Vec3 center = position();

        for (LivingEntity target : targets) {
            if (ownerPlayer != null && target.isAlliedTo(ownerPlayer)) {
                continue;
            }

            if (this.damage > 0) {
                if (ownerPlayer != null) {
                    target.hurt(damageSources().playerAttack(ownerPlayer), this.damage);
                } else {
                    target.hurt(damageSources().magic(), this.damage);
                }
            }

            if (this.pullToCenter) {
                Vec3 toCenter = center.subtract(target.position());
                Vec3 pullMotion = toCenter.normalize().scale(Math.min(1.2, toCenter.length() * 0.4));
                target.setDeltaMovement(pullMotion.x, 0.35, pullMotion.z);
                target.hasImpulse = true;
                target.hurtMarked = true;
            } else if (this.knockbackStrength > 0) {
                Vec3 fromCenter = target.position().subtract(center);
                Vec3 kbMotion = fromCenter.normalize().scale(this.knockbackStrength);
                target.setDeltaMovement(kbMotion.x, 0.3, kbMotion.z);
                target.hasImpulse = true;
                target.hurtMarked = true;
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        if (tag.contains("ModelId")) this.entityData.set(MODEL_ID, tag.getString("ModelId"));
        if (tag.contains("AnimationId")) this.entityData.set(ANIMATION_ID, tag.getString("AnimationId"));
        if (tag.contains("Scale")) this.entityData.set(SCALE, tag.getFloat("Scale"));
        if (tag.contains("MaxLife")) this.entityData.set(MAX_LIFE, tag.getInt("MaxLife"));
        if (tag.contains("Age")) this.entityData.set(AGE, tag.getInt("Age"));
        if (tag.contains("Orientation")) this.entityData.set(ORIENTATION, tag.getString("Orientation"));
        if (tag.contains("Pitch")) this.entityData.set(PITCH, tag.getFloat("Pitch"));
        if (tag.contains("Roll")) this.entityData.set(ROLL, tag.getFloat("Roll"));
        if (tag.contains("Damage")) this.damage = tag.getFloat("Damage");
        if (tag.contains("DamageRadius")) this.damageRadius = tag.getFloat("DamageRadius");
        if (tag.contains("Knockback")) this.knockbackStrength = tag.getDouble("Knockback");
        if (tag.contains("PullToCenter")) this.pullToCenter = tag.getBoolean("PullToCenter");
        if (tag.contains("HasDealtDamage")) this.hasDealtDamage = tag.getBoolean("HasDealtDamage");
        if (tag.hasUUID("Owner")) this.ownerUuid = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        tag.putString("ModelId", getModelId());
        tag.putString("AnimationId", getAnimationId());
        tag.putFloat("Scale", getVfxScale());
        tag.putInt("MaxLife", getMaxLife());
        tag.putInt("Age", getAge());
        tag.putString("Orientation", getOrientation());
        tag.putFloat("Pitch", getVfxPitch());
        tag.putFloat("Roll", getVfxRoll());
        tag.putFloat("Damage", this.damage);
        tag.putFloat("DamageRadius", this.damageRadius);
        tag.putDouble("Knockback", this.knockbackStrength);
        tag.putBoolean("PullToCenter", this.pullToCenter);
        tag.putBoolean("HasDealtDamage", this.hasDealtDamage);
        if (this.ownerUuid != null) {
            tag.putUUID("Owner", this.ownerUuid);
        }
    }
}

