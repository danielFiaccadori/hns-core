package net.dndats.hackersandslashers.client.effects.vfx.model;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum PlayerBoneAnchor {
    ROOT(0.0f, 24.0f, 0.0f, false, model -> null, "root", "bb_main"),
    HEAD(0.0f, 24.0f, 0.0f, true, model -> model.head, "head", "bipedhead"),
    HAT(0.0f, 24.0f, 0.0f, true, model -> model.hat, "hat", "head_layer"),
    BODY(0.0f, 24.0f, 0.0f, true, model -> null, "body"),
    TORSO(0.0f, 24.0f, 0.0f, true, model -> model.body, "torso", "torso_bend", "waist", "bipedbody", "body_layer", "jacket"),
    RIGHT_ARM(-5.0f, 22.0f, 0.0f, true, model -> model.rightArm, "right_arm", "right_arm_bend", "right_item", "rightarm", "bipedrightarm", "right_sleeve"),
    LEFT_ARM(5.0f, 22.0f, 0.0f, true, model -> model.leftArm, "left_arm", "left_arm_bend", "left_item", "leftarm", "bipedleftarm", "left_sleeve"),
    RIGHT_LEG(-1.9f, 12.0f, 0.0f, true, model -> model.rightLeg, "right_leg", "right_leg_bend", "rightleg", "bipedrightleg", "right_pants"),
    LEFT_LEG(1.9f, 12.0f, 0.0f, true, model -> model.leftLeg, "left_leg", "left_leg_bend", "leftleg", "bipedleftleg", "left_pants");

    private static final Map<String, PlayerBoneAnchor> ALIAS_LOOKUP = Arrays.stream(values())
            .flatMap(anchor -> Arrays.stream(anchor.aliases).map(alias -> Map.entry(alias, anchor)))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a));

    private final float refX;
    private final float refY;
    private final float refZ;
    private final boolean inheritsPalBody;
    private final Function<PlayerModel<?>, ModelPart> modelPartExtractor;
    private final String[] aliases;

    PlayerBoneAnchor(
            float refX,
            float refY,
            float refZ,
            boolean inheritsPalBody,
            Function<PlayerModel<?>, ModelPart> modelPartExtractor,
            String... aliases
    ) {
        this.refX = refX;
        this.refY = refY;
        this.refZ = refZ;
        this.inheritsPalBody = inheritsPalBody;
        this.modelPartExtractor = modelPartExtractor;
        this.aliases = aliases;
    }

    public static PlayerBoneAnchor fromBoneName(String boneName) {
        if (boneName == null || boneName.isBlank()) {
            return null;
        }
        return ALIAS_LOOKUP.get(boneName.toLowerCase(Locale.ROOT).trim());
    }

    public static boolean isTemplateRigBone(String boneName) {
        return fromBoneName(boneName) != null;
    }

    public ModelPart resolveModelPart(PlayerModel<?> playerModel) {
        if (playerModel == null) {
            return null;
        }
        return modelPartExtractor.apply(playerModel);
    }

    public float getRefX() {
        return refX;
    }

    public float getRefY() {
        return refY;
    }

    public float getRefZ() {
        return refZ;
    }

    public boolean inheritsPalBody() {
        return inheritsPalBody;
    }
}

