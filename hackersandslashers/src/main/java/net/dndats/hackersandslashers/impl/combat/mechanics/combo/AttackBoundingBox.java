package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Vector3f;

public class AttackBoundingBox {

    private final Vec3 center;
    private final Vector3f halfSize;
    private final Matrix3f rotation;

    public AttackBoundingBox(Vec3 center, float width, float height, float depth, float yRot, float xRot) {
        this.center = center;
        this.halfSize = new Vector3f(width / 2f, height / 2f, depth / 2f);
        this.rotation = new Matrix3f();

        this.rotation.rotateY((float) Math.toRadians(-yRot));
        this.rotation.rotateX((float) Math.toRadians(xRot));
    }

    public AttackBoundingBox(Vec3 center, Vector3f halfSize, Matrix3f rotation) {
        this.center = center;
        this.halfSize = new Vector3f(halfSize);
        this.rotation = new Matrix3f(rotation);
    }

    public AttackBoundingBox(@NotNull AABB box) {
        this.center = box.getCenter();
        this.halfSize = new Vector3f(
                (float) (box.getXsize() / 2.0),
                (float) (box.getYsize() / 2.0),
                (float) (box.getZsize() / 2.0)
        );
        this.rotation = new Matrix3f();
    }

    public boolean intersects(@NotNull AttackBoundingBox other) {
        Vector3f dist = new Vector3f(
                (float)(other.center.x - this.center.x),
                (float)(other.center.y - this.center.y),
                (float)(other.center.z - this.center.z)
        );

        Vector3f[] axesA = new Vector3f[] {
                new Vector3f(), new Vector3f(), new Vector3f()
        };
        this.rotation.getColumn(0, axesA[0]);
        this.rotation.getColumn(1, axesA[1]);
        this.rotation.getColumn(2, axesA[2]);

        Vector3f[] axesB = new Vector3f[] {
                new Vector3f(), new Vector3f(), new Vector3f()
        };
        other.rotation.getColumn(0, axesB[0]);
        other.rotation.getColumn(1, axesB[1]);
        other.rotation.getColumn(2, axesB[2]);

        for (int i = 0; i < 3; i++) {
            if (isSeparated(this, other, axesA[i], dist)) return false;
        }

        for (int i = 0; i < 3; i++) {
            if (isSeparated(this, other, axesB[i], dist)) return false;
        }

        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                Vector3f axis = new Vector3f();
                axesA[i].cross(axesB[j], axis);

                if (axis.lengthSquared() < 0.001f) continue;

                if (isSeparated(this, other, axis, dist)) return false;
            }
        }

        return true;
    }

    private boolean isSeparated(AttackBoundingBox a, AttackBoundingBox b, Vector3f axis, @NotNull Vector3f dist) {
        float projectedDist = Math.abs(dist.dot(axis));

        float radiusA = getProjectedRadius(a, axis);
        float radiusB = getProjectedRadius(b, axis);

        return projectedDist > (radiusA + radiusB);
    }

    private float getProjectedRadius(@NotNull AttackBoundingBox obb, @NotNull Vector3f axis) {
        Vector3f localAxis = new Vector3f();
        axis.mulTranspose(obb.rotation, localAxis);

        return (Math.abs(localAxis.x * obb.halfSize.x) +
                Math.abs(localAxis.y * obb.halfSize.y) +
                Math.abs(localAxis.z * obb.halfSize.z));
    }

    public Vec3 getCenter() { return center; }
    public Vector3f getHalfSize() { return halfSize; }
    public Matrix3f getRotation() { return rotation; }

}
