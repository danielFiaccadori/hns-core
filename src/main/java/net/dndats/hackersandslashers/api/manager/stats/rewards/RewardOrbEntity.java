package net.dndats.hackersandslashers.api.manager.stats.rewards;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.api.combat.mechanics.targeting.CombatStats;
import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class RewardOrbEntity extends Entity {

    private Player owner;
    private UUID ownerId;
    private CombatStats stats;
    private int experienceAmount;
    private Vec3 rgbColor = new Vec3(96, 255, 38);
    private Player followingPlayer;
    private int age;

    private static final EntityDataAccessor<Float> DATA_R =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_G =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_B =
            SynchedEntityData.defineId(RewardOrbEntity.class, EntityDataSerializers.FLOAT);


    public RewardOrbEntity(Level level, double x, double y, double z, CombatStats stats, Player owner, int experienceAmount) {
        super(ModEntities.REWARD_ORB.get(), level);
        this.setPos(x, y, z);
        this.stats = stats;
        this.owner = owner;
        this.experienceAmount = experienceAmount;
        this.ownerId = owner.getUUID();
        this.rgbColor = stats.getRGBColorWeighted();
        entityData.set(DATA_R, (float) rgbColor.x);
        entityData.set(DATA_G, (float) rgbColor.y);
        entityData.set(DATA_B, (float) rgbColor.z);
    }

    public RewardOrbEntity(EntityType<? extends RewardOrbEntity> type, Level level) {
        super(type, level);
    }

    public Vec3 getRgbColor() {
        if (level().isClientSide) {
            return new Vec3(
                    entityData.get(DATA_R),
                    entityData.get(DATA_G),
                    entityData.get(DATA_B)
            );
        }
        return rgbColor;
    }


    public CombatStats getStats() {
        return stats;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {
        builder.define(DATA_R, 1.0f);
        builder.define(DATA_G, 1.0f);
        builder.define(DATA_B, 1.0f);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.03;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @SuppressWarnings("deprecation")
    @Override
    public void tick() {
        super.tick();

        xo = getX();
        yo = getY();
        zo = getZ();

        if (owner == null && !level().isClientSide && ownerId != null) {
            owner = level().getPlayerByUUID(ownerId);
        }

        if (followingPlayer == null && owner != null && owner.isAlive()) {
            followingPlayer = owner;
        }

        if (this.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) {
            setDeltaMovement(getDeltaMovement().multiply(0.99, 0.95, 0.99));
        } else {
            applyGravity();
        }

        if (this.level().getFluidState(this.blockPosition()).is(net.minecraft.tags.FluidTags.LAVA)) {
            this.setDeltaMovement(
                    (random.nextFloat() - random.nextFloat()) * 0.2,
                    0.2,
                    (random.nextFloat() - random.nextFloat()) * 0.2
            );
        }

        if (!this.level().noCollision(getBoundingBox())) {
            moveTowardsClosestSpace(getX(), (getBoundingBox().minY + getBoundingBox().maxY) / 2.0, getZ());
        }

        if (tickCount % 20 == 1 && followingPlayer == null && owner != null && owner.isAlive()) {
            followingPlayer = owner;
        }

        if (followingPlayer != null && (followingPlayer.isSpectator() || followingPlayer.isDeadOrDying())) {
            followingPlayer = null;
        }

        if (followingPlayer != null) {
            Vec3 toPlayer = new Vec3(
                    followingPlayer.getX() - getX(),
                    followingPlayer.getY() + followingPlayer.getEyeHeight() * 0.5 - getY(),
                    followingPlayer.getZ() - getZ()
            );

            double distanceSq = toPlayer.lengthSqr();

            if (distanceSq < 64.0) {
                double attractionStrength = (1.0 - Math.sqrt(distanceSq) / 8.0);
                Vec3 motion = toPlayer.normalize().scale(attractionStrength * attractionStrength * 0.1);
                setDeltaMovement(getDeltaMovement().add(motion));
            }
        }

        move(MoverType.SELF, getDeltaMovement());

        float friction = 0.98f;
        if (onGround()) {
            BlockPos below = getBlockPosBelowThatAffectsMyMovement();
            friction = level().getBlockState(below).getFriction(level(), below, this) * 0.98f;
        }

        setDeltaMovement(getDeltaMovement().multiply(friction, 0.98, friction));

        if (onGround()) {
            setDeltaMovement(getDeltaMovement().multiply(1.0, -0.9, 1.0));
        }

        age++;
        if (age >= 6000) {
            discard();
        }
    }

    @Override
    public void playerTouch(@NotNull Player player) {
        if (level().isClientSide || player != owner) return;

        double distanceSq = this.distanceToSqr(player);
        if (distanceSq > 1.5 * 1.5) return;

        this.experienceAmount *= (int) stats.getScore();

        player.giveExperiencePoints(experienceAmount);
        level().playSound(null, getX(), getY(), getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS,
                0.1F, 0.8F + random.nextFloat() * 0.4F);
        level().playSound(null, getX(), getY(), getZ(),
                SoundEvents.AMETHYST_BLOCK_STEP,
                SoundSource.PLAYERS,
                0.1F, 0.8F + random.nextFloat() * 0.4F);
        discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        int score = tag.getInt("Score");
        this.stats = new CombatStats();
        this.stats.recordDamage(score);

        if (tag.hasUUID("Owner")) {
            ownerId = tag.getUUID("Owner");
        }

        double r = tag.getDouble("R");
        double g = tag.getDouble("G");
        double b = tag.getDouble("B");
        rgbColor = new Vec3(r, g, b);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Score", stats.getScore());

        if (ownerId != null) {
            tag.putUUID("Owner", ownerId);
        }

        tag.putDouble("R", rgbColor.x);
        tag.putDouble("G", rgbColor.y);
        tag.putDouble("B", rgbColor.z);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isInvisibleTo(@NotNull Player player) {
        return ownerId != null && !player.getUUID().equals(ownerId);
    }

    public static void dropCombatReward(Level level, Vec3 position, Player player, CombatStats stats, int originalExpAmount) {
        if (player == null || stats == null || stats.getScore() <= 0) return;

        RewardOrbEntity orb = new RewardOrbEntity(
                level,
                position.x + (level.random.nextDouble() - 0.5),
                position.y + 0.5,
                position.z + (level.random.nextDouble() - 0.5),
                stats,
                player,
                originalExpAmount
        );

        player.sendSystemMessage(Component.literal("Dropped " + orb.experienceAmount + " Exp"));

        level.addFreshEntity(orb);
        HackersAndSlashers.LOGGER.info("Dropped a reward orb for {}: {} exp", player.getName().getString(), stats.getScore());
    }

    @Override
    public @NotNull SoundSource getSoundSource() {
        return SoundSource.AMBIENT;
    }

}
