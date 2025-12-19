package net.dndats.hackersandslashers.impl.extras.rework.sweeping;

import net.dndats.hackersandslashers.common.setup.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class ShockwaveEntity extends Entity {

    private int maxLife = 5;
    private int life = 0;
    private float currentWidth = 0.5f;
    private float growthRate = 1.2f;

    public ShockwaveEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    public ShockwaveEntity(Level level, double x, double y, double z) {
        this(ModEntities.SHOCKWAVE.get(), level);
        this.setPos(x, y, z);

        this.setYRot(level.random.nextFloat() * 360f);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.life++ >= maxLife) {
            this.discard();
            return;
        }

        this.currentWidth += growthRate;
    }

    public float getScale(float partialTick) {
        return currentWidth + (growthRate * partialTick);
    }

    public float getAlpha(float partialTick) {
        float lifeRatio = ((float)life + partialTick) / (float)maxLife;
        return Math.max(0.0f, 1.0f - lifeRatio);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NotNull Builder builder) {}

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag compound) {}

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag compound) {}

}
