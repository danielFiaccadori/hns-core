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

        return def;
    }
}
