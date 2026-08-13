package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.resources.ResourceLocation;

/**
 * Represents a set of poses for a weapon or stance.
 * These are defined in data/hackersandslashers/poses/
 */
public class PoseDefinition {

    public String idlePose;
    public String walkingPose;
    public String sprintingPose;
    public String sneakingPose;

    // Custom movement/mechanic animations
    public String rollAnimation;
    public String dashAnimation;
    public String kickOffAnimation;
    public String airDashAnimation;
    public String airRollAnimation;
    public String vaultAnimation;
    public String bashAnimation;

    public String getIdlePose() {
        return idlePose;
    }

    public String getWalkingPose() {
        return walkingPose != null && !walkingPose.isEmpty() ? walkingPose : "idle";
    }

    public String getSprintingPose() {
        return sprintingPose != null && !sprintingPose.isEmpty() ? sprintingPose : getWalkingPose();
    }

    public String getSneakingPose() {
        return sneakingPose != null && !sneakingPose.isEmpty() ? sneakingPose : getIdlePose();
    }

    public static PoseDefinition fromJson(JsonObject json) {
        PoseDefinition def = new PoseDefinition();

        if (json.has("idle_pose")) {
            def.idlePose = json.get("idle_pose").getAsString();
        }

        if (json.has("walking_pose")) {
            def.walkingPose = json.get("walking_pose").getAsString();
        }

        if (json.has("sprinting_pose")) {
            def.sprintingPose = json.get("sprinting_pose").getAsString();
        }

        if (json.has("sneaking_pose")) {
            def.sneakingPose = json.get("sneaking_pose").getAsString();
        }

        if (json.has("rollAnimation")) {
            def.rollAnimation = json.get("rollAnimation").getAsString();
        }
        if (json.has("dashAnimation")) {
            def.dashAnimation = json.get("dashAnimation").getAsString();
        }
        if (json.has("kickOffAnimation")) {
            def.kickOffAnimation = json.get("kickOffAnimation").getAsString();
        }
        if (json.has("airDashAnimation")) {
            def.airDashAnimation = json.get("airDashAnimation").getAsString();
        }
        if (json.has("airRollAnimation")) {
            def.airRollAnimation = json.get("airRollAnimation").getAsString();
        }
        if (json.has("vaultAnimation")) {
            def.vaultAnimation = json.get("vaultAnimation").getAsString();
        }
        if (json.has("bashAnimation")) {
            def.bashAnimation = json.get("bashAnimation").getAsString();
        }

        return def;
    }
}
