package net.dndats.hackersandslashers.client.effects.afterimage;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Immutable snapshot of a player's spatial state, model bone poses,
 * equipment, and Player Animation Library (PAL) transforms used to render
 * afterimages and high-speed flurry ghosts.
 */
public class AfterimageSnapshot {

    private final Vec3 position;
    private final float yRot;
    private final float xRot;
    private final float yHeadRot;
    private final ResourceLocation skinTexture;
    private final boolean isSlim;
    private final long spawnTime;
    private final long lifetimeMs;
    private final int color;
    private final AfterimageType type;
    private final float baseAlpha;

    private final PartPose headPose;
    private final PartPose hatPose;
    private final PartPose bodyPose;
    private final PartPose rightArmPose;
    private final PartPose leftArmPose;
    private final PartPose rightLegPose;
    private final PartPose leftLegPose;
    private final PartPose jacketPose;
    private final PartPose rightPantsPose;
    private final PartPose leftPantsPose;
    private final PartPose rightSleevePose;
    private final PartPose leftSleevePose;

    private final Vector3f bodyAnimPos;
    private final Vector3f bodyAnimRot;
    private final Vector3f bodyAnimScale;

    private final Vector3f rightItemPos;
    private final Vector3f rightItemRot;
    private final Vector3f rightItemScale;

    private final Vector3f leftItemPos;
    private final Vector3f leftItemRot;
    private final Vector3f leftItemScale;

    private final ItemStack headItem;
    private final ItemStack chestItem;
    private final ItemStack legsItem;
    private final ItemStack feetItem;
    private final ItemStack mainHandItem;
    private final ItemStack offHandItem;
    private final boolean isWearingElytra;
    private final boolean hasCape;
    private final ResourceLocation capeTexture;
    private final ResourceLocation elytraTexture;

    /**
     * Constructs a legacy dodge afterimage snapshot.
     */
    public AfterimageSnapshot(
            Vec3 position,
            float yRot,
            float xRot,
            float yHeadRot,
            ResourceLocation skinTexture,
            boolean isSlim,
            long spawnTime,
            long lifetimeMs,
            PlayerModel<AbstractClientPlayer> model
    ) {
        this(position, yRot, xRot, yHeadRot, skinTexture, isSlim, spawnTime, lifetimeMs, model, 0xFFFFFF,
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, false, false, null, null);
    }

    /**
     * Constructs a dodge afterimage snapshot with custom tint color.
     */
    public AfterimageSnapshot(
            Vec3 position,
            float yRot,
            float xRot,
            float yHeadRot,
            ResourceLocation skinTexture,
            boolean isSlim,
            long spawnTime,
            long lifetimeMs,
            PlayerModel<AbstractClientPlayer> model,
            int color
    ) {
        this(position, yRot, xRot, yHeadRot, skinTexture, isSlim, spawnTime, lifetimeMs, model, color,
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                ItemStack.EMPTY, ItemStack.EMPTY, false, false, null, null);
    }

    /**
     * Constructs an afterimage snapshot with full armor and equipment tracking.
     */
    public AfterimageSnapshot(
            Vec3 position,
            float yRot,
            float xRot,
            float yHeadRot,
            ResourceLocation skinTexture,
            boolean isSlim,
            long spawnTime,
            long lifetimeMs,
            PlayerModel<AbstractClientPlayer> model,
            int color,
            ItemStack headItem,
            ItemStack chestItem,
            ItemStack legsItem,
            ItemStack feetItem,
            ItemStack mainHandItem,
            ItemStack offHandItem,
            boolean isWearingElytra,
            boolean hasCape,
            ResourceLocation capeTexture,
            ResourceLocation elytraTexture
    ) {
        this(position, yRot, xRot, yHeadRot, skinTexture, isSlim, spawnTime, lifetimeMs, model, color,
                headItem, chestItem, legsItem, feetItem, mainHandItem, offHandItem,
                isWearingElytra, hasCape, capeTexture, elytraTexture, AfterimageType.DODGE, 1.0f);
    }

    /**
     * Constructs an afterimage snapshot with type and alpha support.
     */
    public AfterimageSnapshot(
            Vec3 position,
            float yRot,
            float xRot,
            float yHeadRot,
            ResourceLocation skinTexture,
            boolean isSlim,
            long spawnTime,
            long lifetimeMs,
            PlayerModel<AbstractClientPlayer> model,
            int color,
            ItemStack headItem,
            ItemStack chestItem,
            ItemStack legsItem,
            ItemStack feetItem,
            ItemStack mainHandItem,
            ItemStack offHandItem,
            boolean isWearingElytra,
            boolean hasCape,
            ResourceLocation capeTexture,
            ResourceLocation elytraTexture,
            AfterimageType type,
            float baseAlpha
    ) {
        this(position, yRot, xRot, yHeadRot, skinTexture, isSlim, spawnTime, lifetimeMs, model, color,
                headItem, chestItem, legsItem, feetItem, mainHandItem, offHandItem,
                isWearingElytra, hasCape, capeTexture, elytraTexture, type, baseAlpha,
                null, null, null,
                null, null, null,
                null, null, null);
    }

    /**
     * Full constructor capturing model poses, equipment, and Player Animation Library (PAL) transforms.
     */
    public AfterimageSnapshot(
            Vec3 position,
            float yRot,
            float xRot,
            float yHeadRot,
            ResourceLocation skinTexture,
            boolean isSlim,
            long spawnTime,
            long lifetimeMs,
            PlayerModel<AbstractClientPlayer> model,
            int color,
            ItemStack headItem,
            ItemStack chestItem,
            ItemStack legsItem,
            ItemStack feetItem,
            ItemStack mainHandItem,
            ItemStack offHandItem,
            boolean isWearingElytra,
            boolean hasCape,
            ResourceLocation capeTexture,
            ResourceLocation elytraTexture,
            AfterimageType type,
            float baseAlpha,
            Vector3f bodyAnimPos,
            Vector3f bodyAnimRot,
            Vector3f bodyAnimScale,
            Vector3f rightItemPos,
            Vector3f rightItemRot,
            Vector3f rightItemScale,
            Vector3f leftItemPos,
            Vector3f leftItemRot,
            Vector3f leftItemScale
    ) {
        this.position = position;
        this.yRot = yRot;
        this.xRot = xRot;
        this.yHeadRot = yHeadRot;
        this.skinTexture = skinTexture;
        this.isSlim = isSlim;
        this.spawnTime = spawnTime;
        this.lifetimeMs = lifetimeMs;
        this.color = color;
        this.type = type != null ? type : AfterimageType.DODGE;
        this.baseAlpha = baseAlpha;

        this.headItem = headItem != null ? headItem : ItemStack.EMPTY;
        this.chestItem = chestItem != null ? chestItem : ItemStack.EMPTY;
        this.legsItem = legsItem != null ? legsItem : ItemStack.EMPTY;
        this.feetItem = feetItem != null ? feetItem : ItemStack.EMPTY;
        this.mainHandItem = mainHandItem != null ? mainHandItem : ItemStack.EMPTY;
        this.offHandItem = offHandItem != null ? offHandItem : ItemStack.EMPTY;
        this.isWearingElytra = isWearingElytra;
        this.hasCape = hasCape;
        this.capeTexture = capeTexture;
        this.elytraTexture = elytraTexture;

        this.headPose = model.head.storePose();
        this.hatPose = model.hat.storePose();
        this.bodyPose = model.body.storePose();
        this.rightArmPose = model.rightArm.storePose();
        this.leftArmPose = model.leftArm.storePose();
        this.rightLegPose = model.rightLeg.storePose();
        this.leftLegPose = model.leftLeg.storePose();
        this.jacketPose = model.jacket.storePose();
        this.rightPantsPose = model.rightPants.storePose();
        this.leftPantsPose = model.leftPants.storePose();
        this.rightSleevePose = model.rightSleeve.storePose();
        this.leftSleevePose = model.leftSleeve.storePose();

        this.bodyAnimPos = bodyAnimPos;
        this.bodyAnimRot = bodyAnimRot;
        this.bodyAnimScale = bodyAnimScale;

        this.rightItemPos = rightItemPos;
        this.rightItemRot = rightItemRot;
        this.rightItemScale = rightItemScale;

        this.leftItemPos = leftItemPos;
        this.leftItemRot = leftItemRot;
        this.leftItemScale = leftItemScale;
    }

    public Vec3 getPosition() {
        return position;
    }

    public float getYRot() {
        return yRot;
    }

    public float getXRot() {
        return xRot;
    }

    public float getYHeadRot() {
        return yHeadRot;
    }

    public ResourceLocation getSkinTexture() {
        return skinTexture;
    }

    public boolean isSlim() {
        return isSlim;
    }

    public long getSpawnTime() {
        return spawnTime;
    }

    public long getLifetimeMs() {
        return lifetimeMs;
    }

    public PartPose getHeadPose() {
        return headPose;
    }

    public PartPose getHatPose() {
        return hatPose;
    }

    public PartPose getBodyPose() {
        return bodyPose;
    }

    public PartPose getRightArmPose() {
        return rightArmPose;
    }

    public PartPose getLeftArmPose() {
        return leftArmPose;
    }

    public PartPose getRightLegPose() {
        return rightLegPose;
    }

    public PartPose getLeftLegPose() {
        return leftLegPose;
    }

    public PartPose getJacketPose() {
        return jacketPose;
    }

    public PartPose getRightPantsPose() {
        return rightPantsPose;
    }

    public PartPose getLeftPantsPose() {
        return leftPantsPose;
    }

    public PartPose getRightSleevePose() {
        return rightSleevePose;
    }

    public PartPose getLeftSleevePose() {
        return leftSleevePose;
    }

    public int getColor() {
        return color;
    }

    public ItemStack getHeadItem() {
        return headItem;
    }

    public ItemStack getChestItem() {
        return chestItem;
    }

    public ItemStack getLegsItem() {
        return legsItem;
    }

    public ItemStack getFeetItem() {
        return feetItem;
    }

    public ItemStack getMainHandItem() {
        return mainHandItem;
    }

    public ItemStack getOffHandItem() {
        return offHandItem;
    }

    public boolean isWearingElytra() {
        return isWearingElytra;
    }

    public boolean hasCape() {
        return hasCape;
    }

    public ResourceLocation getCapeTexture() {
        return capeTexture;
    }

    public ResourceLocation getElytraTexture() {
        return elytraTexture;
    }

    public AfterimageType getType() {
        return type;
    }

    public float getBaseAlpha() {
        return baseAlpha;
    }

    public Vector3f getBodyAnimPos() {
        return bodyAnimPos;
    }

    public Vector3f getBodyAnimRot() {
        return bodyAnimRot;
    }

    public Vector3f getBodyAnimScale() {
        return bodyAnimScale;
    }

    public Vector3f getRightItemPos() {
        return rightItemPos;
    }

    public Vector3f getRightItemRot() {
        return rightItemRot;
    }

    public Vector3f getRightItemScale() {
        return rightItemScale;
    }

    public Vector3f getLeftItemPos() {
        return leftItemPos;
    }

    public Vector3f getLeftItemRot() {
        return leftItemRot;
    }

    public Vector3f getLeftItemScale() {
        return leftItemScale;
    }
}
