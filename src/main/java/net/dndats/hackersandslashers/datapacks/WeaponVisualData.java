package net.dndats.hackersandslashers.datapacks;

import org.joml.Vector3f;

import java.util.List;

public class WeaponVisualData {

    public List<Float> trailStart;
    public List<Float> trailEnd;

    public Vector3f getTrailStart() {
        return listToVector(trailStart, new Vector3f(0, 0, 0));
    }

    public Vector3f getTrailEnd() {
        return listToVector(trailEnd, new Vector3f(0, 1.0f, 0));
    }

    private Vector3f listToVector(List<Float> list, Vector3f defaultValue) {
        if (list == null || list.size() < 3) {
            return defaultValue;
        }
        return new Vector3f(list.get(0), list.get(1), list.get(2));
    }
}