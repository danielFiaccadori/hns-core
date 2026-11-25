package net.dndats.hackersandslashers.impl.combat.resources.reward;

import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A custom XP orb entity that tracks a specific player and delivers
 * proportional XP from group combat encounters.
 * Visually tinted based on the player's combat role (damage/tank/support).
 */
public class RewardOrbEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_XP_VALUE =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RED =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_GREEN =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BLUE =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SCALE =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.FLOAT);

    private static final double MAGNET_RANGE = 8.0;
    private static final double MAGNET_SPEED = 0.08;
    private static final int MAX_LIFESPAN = 6000; // 5 minutes

    private UUID targetPlayerUUID;
    private int age;

    public RewardOrbEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = false;
    }

    public RewardOrbEntity(Level level, double x, double y, double z,
                           int xpValue, UUID targetPlayerUUID,
                           float red, float green, float blue, float participation) {
        this(ModEntities.REWARD_ORB.get(), level);
        this.setPos(x, y, z);
        this.targetPlayerUUID = targetPlayerUUID;

        this.entityData.set(DATA_XP_VALUE, xpValue);
        this.entityData.set(DATA_RED, red);
        this.entityData.set(DATA_GREEN, green);
        this.entityData.set(DATA_BLUE, blue);
        this.entityData.set(DATA_SCALE, participation);

        // Small random initial velocity for visual spread
        this.setDeltaMovement(
                (this.random.nextDouble() - 0.5) * 0.3,
                this.random.nextDouble() * 0.4 + 0.2,
                (this.random.nextDouble() - 0.5) * 0.3
        );
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        builder.define(DATA_XP_VALUE, 0);
        builder.define(DATA_RED, 1.0f);
        builder.define(DATA_GREEN, 1.0f);
        builder.define(DATA_BLUE, 1.0f);
        builder.define(DATA_SCALE, 1.0f);
    }

    @Override
    public void tick() {
        super.tick();

        // Gravity
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.x * 0.98, (motion.y - 0.04) * 0.98, motion.z * 0.98);
        this.move(MoverType.SELF, this.getDeltaMovement());

        if (this.onGround()) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.7, -0.5, 0.7));
        }

        this.age++;
        if (this.age >= MAX_LIFESPAN) {
            this.discard();
            return;
        }

        if (!this.level().isClientSide && this.targetPlayerUUID != null) {
            LivingEntity target = findTargetEntity();
            if (target != null && target.isAlive()) {
                double distance = this.distanceTo(target);

                if (this.age > 3 && this.getBoundingBox().intersects(target.getBoundingBox())) {
                    collectOrb(target);
                    return;
                }

                if (distance < MAGNET_RANGE) {
                    Vec3 direction = target.position()
                            .add(0, target.getBbHeight() / 2.0, 0)
                            .subtract(this.position())
                            .normalize();

                    double pullStrength = MAGNET_SPEED * (1.0 - (distance / MAGNET_RANGE));
                    this.setDeltaMovement(this.getDeltaMovement().add(direction.scale(pullStrength)));
                }
            }
        }
    }

    /**
     * Finds the target entity by UUID. Supports both real Players and
     * player-like entities (e.g. fake players from testing mods).
     */
    private LivingEntity findTargetEntity() {
        if (this.level() instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(this.targetPlayerUUID);
            if (entity instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    private void collectOrb(LivingEntity entity) {
        if (this.level().isClientSide) return;

        int xp = this.getXpValue();
        if (xp > 0 && entity instanceof Player player) {
            player.giveExperiencePoints(xp);
        }

        entity.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.1f,
                (this.random.nextFloat() - this.random.nextFloat()) * 0.35f + 0.9f);

        this.discard();
    }


    // --- Getters for renderer ---

    public float getOrbScale() {
        return this.entityData.get(DATA_SCALE);
    }

    public int getXpValue() {
        return this.entityData.get(DATA_XP_VALUE);
    }

    public float getOrbRed() {
        return this.entityData.get(DATA_RED);
    }

    public float getOrbGreen() {
        return this.entityData.get(DATA_GREEN);
    }

    public float getOrbBlue() {
        return this.entityData.get(DATA_BLUE);
    }

    public int getAge() {
        return this.age;
    }

    // --- Persistence ---

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        this.age = tag.getInt("Age");
        this.entityData.set(DATA_XP_VALUE, tag.getInt("XpValue"));
        this.entityData.set(DATA_RED, tag.getFloat("ColorR"));
        this.entityData.set(DATA_GREEN, tag.getFloat("ColorG"));
        this.entityData.set(DATA_BLUE, tag.getFloat("ColorB"));

        if (tag.hasUUID("TargetPlayer")) {
            this.targetPlayerUUID = tag.getUUID("TargetPlayer");
        }
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        tag.putInt("Age", this.age);
        tag.putInt("XpValue", this.getXpValue());
        tag.putFloat("ColorR", this.getOrbRed());
        tag.putFloat("ColorG", this.getOrbGreen());
        tag.putFloat("ColorB", this.getOrbBlue());

        if (this.targetPlayerUUID != null) {
            tag.putUUID("TargetPlayer", this.targetPlayerUUID);
        }
    }

    @Override
    public boolean isAttackable() {
        return false;
    }
}
