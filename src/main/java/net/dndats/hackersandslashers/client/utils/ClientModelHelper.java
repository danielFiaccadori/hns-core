package net.dndats.hackersandslashers.client.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class ClientModelHelper {

    private static final Map<Class<?>, List<Field>> MODEL_PART_FIELDS = new ConcurrentHashMap<>();
    private static java.lang.reflect.Method SETUP_ROTATIONS_METHOD;

    static {
        try {
            for (java.lang.reflect.Method m : net.minecraft.client.renderer.entity.LivingEntityRenderer.class.getDeclaredMethods()) {
                if (m.getParameterCount() == 5 && m.getParameterTypes()[1] == com.mojang.blaze3d.vertex.PoseStack.class) {
                    m.setAccessible(true);
                    SETUP_ROTATIONS_METHOD = m;
                    break;
                }
            }
        } catch (Exception e) {}
    }

    public static class SurfaceResult {
        public final Vec3 point;
        public final Vec3 normal;
        public final String attachedPath;

        public SurfaceResult(Vec3 point, Vec3 normal, String attachedPath) {
            this.point = point;
            this.normal = normal;
            this.attachedPath = attachedPath;
        }
    }

    public static SurfaceResult getSurfaceResult(LivingEntity target, Vec3 grappleLocalOffset, ModelGeometry geometry) {
        EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(target);
        
        double localY = grappleLocalOffset.y;
        Vec3 origin = new Vec3(0, localY, 0);
        
        Vec3 dir = new Vec3(grappleLocalOffset.x, 0, grappleLocalOffset.z);
        if (dir.lengthSqr() < 0.0001) {
            dir = new Vec3(0, 0, 1);
        }
        dir = dir.normalize();

        if (!(renderer instanceof LivingEntityRenderer<?, ?> livingRenderer)) {
            return new SurfaceResult(origin.add(dir.scale(target.getBbWidth() / 2.0)), dir, null);
        }

        // Calculate native model height to find the actual visual scale applied by the renderer (e.g. Giants = 6x)
        float visualScale = geometry.visualScale;

        Vec3 farPoint = origin.add(dir.scale(10.0));

        Vec3 bestHit = null;
        Vec3 bestNormal = null;
        String bestPath = null;
        double maxDist = -1;

        for (CubeInfo info : geometry.cubes) {
            org.joml.Matrix4f inv = new org.joml.Matrix4f(info.matrix).invert();
            
            org.joml.Vector4f localOriginVec = new org.joml.Vector4f((float)(origin.x / visualScale), (float)(origin.y / visualScale), (float)(origin.z / visualScale), 1.0f);
            org.joml.Vector4f localFarVec = new org.joml.Vector4f((float)(farPoint.x / visualScale), (float)(farPoint.y / visualScale), (float)(farPoint.z / visualScale), 1.0f);
            
            inv.transform(localOriginVec);
            inv.transform(localFarVec);

            Vec3 localOrigin = new Vec3(localOriginVec.x(), localOriginVec.y(), localOriginVec.z());
            Vec3 localFar = new Vec3(localFarVec.x(), localFarVec.y(), localFarVec.z());

            Optional<Vec3> hitOpt = info.localBox.clip(localFar, localOrigin);
            if (hitOpt.isPresent()) {
                Vec3 localHit = hitOpt.get();
                Vec3 localNormal = getNormal(info.localBox, localHit);
                
                org.joml.Vector4f worldHitVec = new org.joml.Vector4f((float)localHit.x, (float)localHit.y, (float)localHit.z, 1.0f);
                info.matrix.transform(worldHitVec);
                Vec3 worldHit = new Vec3(worldHitVec.x() * visualScale, worldHitVec.y() * visualScale, worldHitVec.z() * visualScale);
                
                org.joml.Vector4f worldNormalVec = new org.joml.Vector4f((float)localNormal.x, (float)localNormal.y, (float)localNormal.z, 0.0f);
                info.matrix.transform(worldNormalVec);
                Vec3 worldNormal = new Vec3(worldNormalVec.x(), worldNormalVec.y(), worldNormalVec.z()).normalize();
                
                double dist = worldHit.distanceToSqr(origin);
                if (dist > maxDist) {
                    maxDist = dist;
                    bestHit = worldHit;
                    bestNormal = worldNormal;
                    bestPath = info.path;
                }
            }
        }

        if (bestHit != null && bestNormal != null) {
            return new SurfaceResult(bestHit, bestNormal, bestPath);
        }

        return new SurfaceResult(origin.add(dir.scale(target.getBbWidth() / 2.0)), dir, null);
    }

    private static Vec3 getNormal(AABB box, Vec3 hit) {
        double eps = 1e-3;
        if (Math.abs(hit.x - box.minX) < eps) return new Vec3(-1, 0, 0);
        if (Math.abs(hit.x - box.maxX) < eps) return new Vec3(1, 0, 0);
        if (Math.abs(hit.z - box.minZ) < eps) return new Vec3(0, 0, -1);
        if (Math.abs(hit.z - box.maxZ) < eps) return new Vec3(0, 0, 1);
        if (Math.abs(hit.y - box.minY) < eps) return new Vec3(0, -1, 0);
        if (Math.abs(hit.y - box.maxY) < eps) return new Vec3(0, 1, 0);
        return new Vec3(0, 0, 0);
    }

    public static class CubeInfo {
        public final AABB localBox;
        public final AABB worldBox;
        public final String path;
        public final Matrix4f matrix;

        public CubeInfo(AABB localBox, AABB worldBox, String path, Matrix4f matrix) {
            this.localBox = localBox;
            this.worldBox = worldBox;
            this.path = path;
            this.matrix = matrix;
        }
    }

    public static class ModelGeometry {
        public final List<CubeInfo> cubes = new ArrayList<>();
        public final Map<String, Matrix4f> boneTransforms = new java.util.HashMap<>();
        public float visualScale = 1.0f;
    }

    public static ModelGeometry getModelGeometry(LivingEntity target) {
        EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(target);
        if (!(renderer instanceof LivingEntityRenderer<?, ?> livingRenderer)) {
            return new ModelGeometry();
        }

        EntityModel<?> model = livingRenderer.getModel();
        Map<String, ModelPart> rootParts = extractModelParts(model);

        ModelGeometry geometry = new ModelGeometry();
        Matrix4f baseMatrix = new Matrix4f();
        
        com.mojang.blaze3d.vertex.PoseStack poseStack = new com.mojang.blaze3d.vertex.PoseStack();
        try {
            if (SETUP_ROTATIONS_METHOD != null) {
                float partialTick = 1.0f;
                float ageInTicks = target.tickCount + partialTick;
                // SetupRotations args: entity, poseStack, ageInTicks, bodyRot, partialTick
                SETUP_ROTATIONS_METHOD.invoke(livingRenderer, target, poseStack, ageInTicks, 0.0f, partialTick);
            } else {
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0f));
            }
        } catch (Exception e) {
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0f));
        }

        // Minecraft standard entity transform post setupRotations
        baseMatrix.set(poseStack.last().pose());
        baseMatrix.scale(-1.0f, -1.0f, 1.0f);
        baseMatrix.translate(0, -1.501f, 0);

        extractCubes(rootParts, "", baseMatrix, geometry);

        float nativeMinY = Float.MAX_VALUE;
        float nativeMaxY = -Float.MAX_VALUE;
        for (CubeInfo info : geometry.cubes) {
            if (info.worldBox.minY < nativeMinY) nativeMinY = (float)info.worldBox.minY;
            if (info.worldBox.maxY > nativeMaxY) nativeMaxY = (float)info.worldBox.maxY;
        }

        float nativeHeight = nativeMaxY - nativeMinY;
        if (nativeHeight < 0.1f) nativeHeight = 1.95f;
        geometry.visualScale = target.getBbHeight() / nativeHeight;

        return geometry;
    }

    private static Map<String, ModelPart> extractModelParts(EntityModel<?> model) {
        Map<String, ModelPart> parts = new java.util.HashMap<>();
        if (model instanceof HierarchicalModel<?> hm) {
            parts.put("root", hm.root());
        } else {
            List<Field> fields = MODEL_PART_FIELDS.computeIfAbsent(model.getClass(), clazz -> {
                List<Field> found = new ArrayList<>();
                Class<?> current = clazz;
                while (current != null && current != EntityModel.class && current != Object.class) {
                    for (Field f : current.getDeclaredFields()) {
                        if (ModelPart.class.isAssignableFrom(f.getType())) {
                            f.setAccessible(true);
                            found.add(f);
                        }
                    }
                    current = current.getSuperclass();
                }
                return found;
            });

            for (Field f : fields) {
                try {
                    ModelPart part = (ModelPart) f.get(model);
                    if (part != null) parts.put(f.getName(), part);
                } catch (Exception ignored) {}
            }
        }
        return parts;
    }

    private static Field CUBES_FIELD;
    private static Field CHILDREN_FIELD;

    static {
        try {
            CUBES_FIELD = ModelPart.class.getDeclaredField("cubes");
            CUBES_FIELD.setAccessible(true);
            CHILDREN_FIELD = ModelPart.class.getDeclaredField("children");
            CHILDREN_FIELD.setAccessible(true);
        } catch (Exception e) {
            // Ignorar erros silenciosamente ou reportar em debug
        }
    }

    private static void extractCubes(Map<String, ModelPart> parts, String parentPath, Matrix4f parentMatrix, ModelGeometry geometry) {
        if (CUBES_FIELD == null || CHILDREN_FIELD == null) return;

        for (Map.Entry<String, ModelPart> entry : parts.entrySet()) {
            String name = entry.getKey();
            ModelPart part = entry.getValue();
            if (!part.visible) continue;

            String path = parentPath.isEmpty() ? name : parentPath + "." + name;

            Matrix4f localMatrix = new Matrix4f(parentMatrix);
            localMatrix.translate(part.x / 16.0f, part.y / 16.0f, part.z / 16.0f);
            if (part.zRot != 0.0f) localMatrix.rotateZ(part.zRot);
            if (part.yRot != 0.0f) localMatrix.rotateY(part.yRot);
            if (part.xRot != 0.0f) localMatrix.rotateX(part.xRot);

            geometry.boneTransforms.put(path, new Matrix4f(localMatrix));

            try {
                List<ModelPart.Cube> cubes = (List<ModelPart.Cube>) CUBES_FIELD.get(part);
                if (cubes != null) {
                    for (ModelPart.Cube cube : cubes) {
                        Vector4f[] corners = new Vector4f[8];
                        float minX = cube.minX / 16.0f; float minY = cube.minY / 16.0f; float minZ = cube.minZ / 16.0f;
                        float maxX = cube.maxX / 16.0f; float maxY = cube.maxY / 16.0f; float maxZ = cube.maxZ / 16.0f;

                        corners[0] = new Vector4f(minX, minY, minZ, 1.0f);
                        corners[1] = new Vector4f(maxX, minY, minZ, 1.0f);
                        corners[2] = new Vector4f(minX, maxY, minZ, 1.0f);
                        corners[3] = new Vector4f(maxX, maxY, minZ, 1.0f);
                        corners[4] = new Vector4f(minX, minY, maxZ, 1.0f);
                        corners[5] = new Vector4f(maxX, minY, maxZ, 1.0f);
                        corners[6] = new Vector4f(minX, maxY, maxZ, 1.0f);
                        corners[7] = new Vector4f(maxX, maxY, maxZ, 1.0f);

                        float finalMinX = Float.MAX_VALUE, finalMinY = Float.MAX_VALUE, finalMinZ = Float.MAX_VALUE;
                        float finalMaxX = -Float.MAX_VALUE, finalMaxY = -Float.MAX_VALUE, finalMaxZ = -Float.MAX_VALUE;

                        for (Vector4f corner : corners) {
                            localMatrix.transform(corner);
                            if (corner.x() < finalMinX) finalMinX = corner.x();
                            if (corner.y() < finalMinY) finalMinY = corner.y();
                            if (corner.z() < finalMinZ) finalMinZ = corner.z();
                            if (corner.x() > finalMaxX) finalMaxX = corner.x();
                            if (corner.y() > finalMaxY) finalMaxY = corner.y();
                            if (corner.z() > finalMaxZ) finalMaxZ = corner.z();
                        }

                        AABB localBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
                        AABB worldBox = new AABB(finalMinX, finalMinY, finalMinZ, finalMaxX, finalMaxY, finalMaxZ);
                        geometry.cubes.add(new CubeInfo(localBox, worldBox, path, new Matrix4f(localMatrix)));
                    }
                }

                Map<String, ModelPart> children = (Map<String, ModelPart>) CHILDREN_FIELD.get(part);
                if (children != null) {
                    extractCubes(children, path, localMatrix, geometry);
                }
            } catch (Exception e) {
                // Ignore
            }
        }
    }
}
