package net.dndats.hackersandslashers.client.effects.vfx.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Vector3f;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java parser for Blockbench Bedrock {@code .geo.json} files without any external runtime dependency.
 * Extracts only the target VFX bone/folder subtree while inheriting ancestor transforms and
 * player-rig bone attachment.
 */
public final class BedrockGeoModelParser {

    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);

    private BedrockGeoModelParser() {
    }

    /**
     * Parses raw UTF-8 {@code .geo.json} bytes into a {@link BedrockGeoModel}.
     *
     * @param bytes             Raw JSON bytes.
     * @param modelBaseName     Basename of the model file (used as default target bone name if present).
     * @param requestedRootBone Explicit target bone/folder override from script params (may be null/blank).
     * @return Parsed model ready for rendering, or null if no valid geometry subtree is found.
     */
    public static BedrockGeoModel parse(byte[] bytes, String modelBaseName, String requestedRootBone) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        return parse(new String(bytes, StandardCharsets.UTF_8), modelBaseName, requestedRootBone);
    }

    /**
     * Parses JSON text from a Bedrock {@code .geo.json} file into a {@link BedrockGeoModel}.
     */
    public static BedrockGeoModel parse(String jsonText, String modelBaseName, String requestedRootBone) {
        if (jsonText == null || jsonText.isBlank()) {
            return null;
        }
        JsonObject root = JsonParser.parseString(jsonText).getAsJsonObject();
        ParsedGeometryData geoData = extractPrimaryGeometry(root);
        if (geoData == null || geoData.bones.isEmpty()) {
            return null;
        }

        RawBone targetBone = resolveTargetBone(geoData, modelBaseName, requestedRootBone);
        if (targetBone == null) {
            return null;
        }

        // Walk ancestors to find the nearest enclosing player rig bone (or ROOT if unparented)
        List<RawBone> chainFromRootToTarget = buildAncestorChain(geoData.bones, targetBone);
        int anchorIndex = -1;
        PlayerBoneAnchor resolvedAnchor = PlayerBoneAnchor.ROOT;
        for (int i = chainFromRootToTarget.size() - 2; i >= 0; i--) {
            PlayerBoneAnchor candidate = PlayerBoneAnchor.fromBoneName(chainFromRootToTarget.get(i).name);
            if (candidate != null && candidate != PlayerBoneAnchor.ROOT) {
                resolvedAnchor = candidate;
                anchorIndex = i;
                break;
            }
        }

        float rootRefX = resolvedAnchor.getRefX();
        float rootRefY = resolvedAnchor.getRefY();
        float rootRefZ = resolvedAnchor.getRefZ();

        // Intermediate bones between the player anchor and targetBone carry transforms/rotations without rig dummy cubes
        Map<String, ModelPart> animatedParts = new LinkedHashMap<>();
        BedrockGeoModel.BedrockBoneNode topNode = buildHierarchyWithAncestors(
                chainFromRootToTarget,
                anchorIndex + 1,
                rootRefX,
                rootRefY,
                rootRefZ,
                geoData.texWidth,
                geoData.texHeight,
                animatedParts
        );

        return new BedrockGeoModel(resolvedAnchor, topNode, animatedParts);
    }

    private static BedrockGeoModel.BedrockBoneNode buildHierarchyWithAncestors(
            List<RawBone> chain,
            int index,
            float parentPivotX,
            float parentPivotY,
            float parentPivotZ,
            float texWidth,
            float texHeight,
            Map<String, ModelPart> animatedParts
    ) {
        RawBone bone = chain.get(index);
        boolean isTargetSubtree = (index == chain.size() - 1);

        PartPose restPose = computeBonePose(bone, parentPivotX, parentPivotY, parentPivotZ);
        if (isTargetSubtree) {
            return buildSubtreeNode(bone, restPose, texWidth, texHeight, animatedParts);
        }

        BedrockGeoModel.BedrockBoneNode child = buildHierarchyWithAncestors(
                chain,
                index + 1,
                bone.pivotX,
                bone.pivotY,
                bone.pivotZ,
                texWidth,
                texHeight,
                animatedParts
        );

        Map<String, ModelPart> childParts = Map.of(child.name(), child.modelPart());
        ModelPart modelPart = new ModelPart(Collections.emptyList(), childParts);
        modelPart.loadPose(restPose);
        animatedParts.put(bone.name, modelPart);

        return new BedrockGeoModel.BedrockBoneNode(
                bone.name,
                modelPart,
                restPose,
                Collections.emptyList(),
                List.of(child)
        );
    }

    private static BedrockGeoModel.BedrockBoneNode buildSubtreeNode(
            RawBone bone,
            PartPose restPose,
            float texWidth,
            float texHeight,
            Map<String, ModelPart> animatedParts
    ) {
        List<BedrockGeoModel.BedrockCube> unrotatedCubes = new ArrayList<>();
        List<BedrockGeoModel.BedrockBoneNode> childNodes = new ArrayList<>();
        Map<String, ModelPart> childModelParts = new LinkedHashMap<>();

        int rotatedIndex = 0;
        for (RawCube rawCube : bone.cubes) {
            if (rawCube.hasRotation()) {
                String syntheticName = bone.name + "__cube_" + (rotatedIndex++);
                PartPose cubePose = PartPose.offsetAndRotation(
                        rawCube.pivotX - bone.pivotX,
                        bone.pivotY - rawCube.pivotY,
                        rawCube.pivotZ - bone.pivotZ,
                        rawCube.rotX * DEG_TO_RAD,
                        rawCube.rotY * DEG_TO_RAD,
                        rawCube.rotZ * DEG_TO_RAD
                );
                BedrockGeoModel.BedrockCube built = buildCube(
                        rawCube, rawCube.pivotX, rawCube.pivotY, rawCube.pivotZ, texWidth, texHeight
                );
                ModelPart cubePart = new ModelPart(Collections.emptyList(), Collections.emptyMap());
                cubePart.loadPose(cubePose);
                childModelParts.put(syntheticName, cubePart);
                childNodes.add(new BedrockGeoModel.BedrockBoneNode(
                        syntheticName,
                        cubePart,
                        cubePose,
                        built != null ? List.of(built) : Collections.emptyList(),
                        Collections.emptyList()
                ));
            } else {
                BedrockGeoModel.BedrockCube built = buildCube(
                        rawCube, bone.pivotX, bone.pivotY, bone.pivotZ, texWidth, texHeight
                );
                if (built != null) {
                    unrotatedCubes.add(built);
                }
            }
        }

        for (RawBone child : bone.children) {
            PartPose childPose = computeBonePose(child, bone.pivotX, bone.pivotY, bone.pivotZ);
            BedrockGeoModel.BedrockBoneNode childNode = buildSubtreeNode(
                    child, childPose, texWidth, texHeight, animatedParts
            );
            childNodes.add(childNode);
            childModelParts.put(childNode.name(), childNode.modelPart());
        }

        ModelPart modelPart = new ModelPart(Collections.emptyList(), childModelParts);
        modelPart.loadPose(restPose);
        animatedParts.put(bone.name, modelPart);

        return new BedrockGeoModel.BedrockBoneNode(bone.name, modelPart, restPose, unrotatedCubes, childNodes);
    }

    private static PartPose computeBonePose(RawBone bone, float parentPivotX, float parentPivotY, float parentPivotZ) {
        return PartPose.offsetAndRotation(
                bone.pivotX - parentPivotX,
                parentPivotY - bone.pivotY,
                bone.pivotZ - parentPivotZ,
                bone.rotX * DEG_TO_RAD,
                bone.rotY * DEG_TO_RAD,
                bone.rotZ * DEG_TO_RAD
        );
    }

    private static BedrockGeoModel.BedrockCube buildCube(
            RawCube raw,
            float pivotX,
            float pivotY,
            float pivotZ,
            float texWidth,
            float texHeight
    ) {
        float inf = raw.inflate;
        float x0 = raw.originX - pivotX - inf;
        float x1 = raw.originX + raw.sizeX - pivotX + inf;
        // Flip Y from Bedrock Y-up to ModelPart Y-down
        float y0 = pivotY - (raw.originY + raw.sizeY) - inf;
        float y1 = pivotY - raw.originY + inf;
        float z0 = raw.originZ - pivotZ - inf;
        float z1 = raw.originZ + raw.sizeZ - pivotZ + inf;

        float mx0 = x0 / 16.0f;
        float my0 = y0 / 16.0f;
        float mz0 = z0 / 16.0f;
        float mx1 = x1 / 16.0f;
        float my1 = y1 / 16.0f;
        float mz1 = z1 / 16.0f;

        Vector3f p000 = new Vector3f(mx0, my0, mz0);
        Vector3f p100 = new Vector3f(mx1, my0, mz0);
        Vector3f p110 = new Vector3f(mx1, my1, mz0);
        Vector3f p010 = new Vector3f(mx0, my1, mz0);
        Vector3f p001 = new Vector3f(mx0, my0, mz1);
        Vector3f p101 = new Vector3f(mx1, my0, mz1);
        Vector3f p111 = new Vector3f(mx1, my1, mz1);
        Vector3f p011 = new Vector3f(mx0, my1, mz1);

        List<BedrockGeoModel.BedrockQuad> quads = new ArrayList<>(6);
        boolean nonZeroX = Math.abs(mx1 - mx0) > 1.0e-5f;
        boolean nonZeroY = Math.abs(my1 - my0) > 1.0e-5f;
        boolean nonZeroZ = Math.abs(mz1 - mz0) > 1.0e-5f;

        if (raw.perFaceUv != null) {
            addFaceIfPresent(quads, raw.perFaceUv.get("up"), nonZeroX && nonZeroZ,
                    p101, p001, p000, p100, new Vector3f(0, -1, 0), texWidth, texHeight);
            addFaceIfPresent(quads, raw.perFaceUv.get("down"), nonZeroX && nonZeroZ,
                    p110, p010, p011, p111, new Vector3f(0, 1, 0), texWidth, texHeight);
            addFaceIfPresent(quads, raw.perFaceUv.get("north"), nonZeroX && nonZeroY,
                    p100, p000, p010, p110, new Vector3f(0, 0, -1), texWidth, texHeight);
            addFaceIfPresent(quads, raw.perFaceUv.get("south"), nonZeroX && nonZeroY,
                    p001, p101, p111, p011, new Vector3f(0, 0, 1), texWidth, texHeight);
            addFaceIfPresent(quads, raw.perFaceUv.get("west"), nonZeroY && nonZeroZ,
                    p000, p001, p011, p010, new Vector3f(-1, 0, 0), texWidth, texHeight);
            addFaceIfPresent(quads, raw.perFaceUv.get("east"), nonZeroY && nonZeroZ,
                    p101, p100, p110, p111, new Vector3f(1, 0, 0), texWidth, texHeight);
        } else {
            float u = raw.boxU;
            float v = raw.boxV;
            int dx = Math.round(raw.sizeX);
            int dy = Math.round(raw.sizeY);
            int dz = Math.round(raw.sizeZ);

            // Standard Bedrock box UV layout matching Mojang ModelPart.Cube
            if (nonZeroX && nonZeroZ) {
                quads.add(buildQuad(p101, p001, p000, p100,
                        u + dz + dx, v, u + dz, v + dz, texWidth, texHeight, raw.mirror, new Vector3f(0, -1, 0)));
                quads.add(buildQuad(p110, p010, p011, p111,
                        u + dz + dx, v + dz, u + dz + dx + dx, v, texWidth, texHeight, raw.mirror, new Vector3f(0, 1, 0)));
            }
            if (nonZeroX && nonZeroY) {
                quads.add(buildQuad(p100, p000, p010, p110,
                        u + dz, v + dz, u + dz + dx, v + dz + dy, texWidth, texHeight, raw.mirror, new Vector3f(0, 0, -1)));
                quads.add(buildQuad(p001, p101, p111, p011,
                        u + dz + dx + dz, v + dz, u + dz + dx + dz + dx, v + dz + dy, texWidth, texHeight, raw.mirror, new Vector3f(0, 0, 1)));
            }
            if (nonZeroY && nonZeroZ) {
                quads.add(buildQuad(p000, p001, p011, p010,
                        u, v + dz, u + dz, v + dz + dy, texWidth, texHeight, raw.mirror, new Vector3f(-1, 0, 0)));
                quads.add(buildQuad(p101, p100, p110, p111,
                        u + dz + dx, v + dz, u + dz + dx + dz, v + dz + dy, texWidth, texHeight, raw.mirror, new Vector3f(1, 0, 0)));
            }
        }

        if (quads.isEmpty()) {
            return null;
        }
        return new BedrockGeoModel.BedrockCube(quads);
    }

    private static void addFaceIfPresent(
            List<BedrockGeoModel.BedrockQuad> quads,
            FaceUv faceUv,
            boolean hasArea,
            Vector3f v0,
            Vector3f v1,
            Vector3f v2,
            Vector3f v3,
            Vector3f normal,
            float texWidth,
            float texHeight
    ) {
        if (!hasArea || faceUv == null) {
            return;
        }
        quads.add(buildQuad(
                v0, v1, v2, v3,
                faceUv.u, faceUv.v,
                faceUv.u + faceUv.uSize, faceUv.v + faceUv.vSize,
                texWidth, texHeight, false, normal
        ));
    }

    private static BedrockGeoModel.BedrockQuad buildQuad(
            Vector3f p0,
            Vector3f p1,
            Vector3f p2,
            Vector3f p3,
            float uStart,
            float vStart,
            float uEnd,
            float vEnd,
            float texWidth,
            float texHeight,
            boolean mirror,
            Vector3f normal
    ) {
        float u0 = (mirror ? uEnd : uStart) / texWidth;
        float u1 = (mirror ? uStart : uEnd) / texWidth;
        float v0 = vStart / texHeight;
        float v1 = vEnd / texHeight;

        Vector3f[] positions = mirror
                ? new Vector3f[]{p1, p0, p3, p2}
                : new Vector3f[]{p0, p1, p2, p3};
        float[] us = new float[]{u1, u0, u0, u1};
        float[] vs = new float[]{v0, v0, v1, v1};
        return new BedrockGeoModel.BedrockQuad(positions, us, vs, normal);
    }

    private static RawBone resolveTargetBone(ParsedGeometryData geoData, String modelBaseName, String requestedRootBone) {
        if (requestedRootBone != null && !requestedRootBone.isBlank()) {
            RawBone exact = findBoneIgnoreCase(geoData.bones, requestedRootBone);
            if (exact != null) {
                return exact;
            }
        }
        if (modelBaseName != null && !modelBaseName.isBlank()) {
            RawBone byModelName = findBoneIgnoreCase(geoData.bones, modelBaseName);
            if (byModelName != null) {
                return byModelName;
            }
        }
        // Smart fallback: pick the first non-template-rig bone that contains cubes or custom sub-bones
        for (RawBone bone : geoData.bones.values()) {
            if (!PlayerBoneAnchor.isTemplateRigBone(bone.name) && hasAnyCubesInSubtree(bone)) {
                return bone;
            }
        }
        // Last resort: return first bone with cubes
        for (RawBone bone : geoData.bones.values()) {
            if (!bone.cubes.isEmpty()) {
                return bone;
            }
        }
        return null;
    }

    private static RawBone findBoneIgnoreCase(Map<String, RawBone> bones, String name) {
        RawBone exact = bones.get(name);
        if (exact != null) {
            return exact;
        }
        String lower = name.toLowerCase(Locale.ROOT).trim();
        for (RawBone bone : bones.values()) {
            if (bone.name.toLowerCase(Locale.ROOT).equals(lower)) {
                return bone;
            }
        }
        return null;
    }

    private static boolean hasAnyCubesInSubtree(RawBone bone) {
        if (!bone.cubes.isEmpty()) {
            return true;
        }
        for (RawBone child : bone.children) {
            if (hasAnyCubesInSubtree(child)) {
                return true;
            }
        }
        return false;
    }

    private static List<RawBone> buildAncestorChain(Map<String, RawBone> bones, RawBone targetBone) {
        List<RawBone> reversed = new ArrayList<>();
        RawBone current = targetBone;
        int guard = 0;
        while (current != null && guard++ < 64) {
            reversed.add(current);
            current = current.parentName != null ? bones.get(current.parentName) : null;
        }
        Collections.reverse(reversed);
        return reversed;
    }

    private static ParsedGeometryData extractPrimaryGeometry(JsonObject root) {
        if (root.has("minecraft:geometry") && root.get("minecraft:geometry").isJsonArray()) {
            JsonArray geos = root.getAsJsonArray("minecraft:geometry");
            if (!geos.isEmpty() && geos.get(0).isJsonObject()) {
                return parseModernGeometry(geos.get(0).getAsJsonObject());
            }
        }

        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            if (entry.getKey().startsWith("geometry.") && entry.getValue().isJsonObject()) {
                return parseLegacyGeometry(entry.getValue().getAsJsonObject());
            }
        }
        return null;
    }

    private static ParsedGeometryData parseModernGeometry(JsonObject geo) {
        float texW = 64.0f;
        float texH = 64.0f;
        if (geo.has("description") && geo.get("description").isJsonObject()) {
            JsonObject desc = geo.getAsJsonObject("description");
            texW = readFloat(desc, "texture_width", 64.0f);
            texH = readFloat(desc, "texture_height", 64.0f);
        }
        return parseBonesFromObject(geo, texW, texH);
    }

    private static ParsedGeometryData parseLegacyGeometry(JsonObject geo) {
        float texW = readFloat(geo, "texturewidth", readFloat(geo, "texture_width", 64.0f));
        float texH = readFloat(geo, "textureheight", readFloat(geo, "texture_height", 64.0f));
        return parseBonesFromObject(geo, texW, texH);
    }

    private static ParsedGeometryData parseBonesFromObject(JsonObject geo, float texW, float texH) {
        Map<String, RawBone> bones = new LinkedHashMap<>();
        if (geo.has("bones") && geo.get("bones").isJsonArray()) {
            for (JsonElement elem : geo.getAsJsonArray("bones")) {
                if (elem.isJsonObject()) {
                    RawBone rawBone = parseRawBone(elem.getAsJsonObject());
                    if (rawBone != null) {
                        bones.put(rawBone.name, rawBone);
                    }
                }
            }
        }
        for (RawBone bone : bones.values()) {
            if (bone.parentName != null) {
                RawBone parent = bones.get(bone.parentName);
                if (parent != null) {
                    parent.children.add(bone);
                }
            }
        }
        return new ParsedGeometryData(Math.max(1.0f, texW), Math.max(1.0f, texH), bones);
    }

    private static RawBone parseRawBone(JsonObject obj) {
        if (!obj.has("name")) {
            return null;
        }
        String name = obj.get("name").getAsString();
        String parent = obj.has("parent") && !obj.get("parent").isJsonNull() ? obj.get("parent").getAsString() : null;
        float[] pivot = readVec3(obj, "pivot", 0.0f, 0.0f, 0.0f);
        float[] rot = readVec3(obj, "rotation", 0.0f, 0.0f, 0.0f);

        RawBone bone = new RawBone(name, parent, pivot[0], pivot[1], pivot[2], rot[0], rot[1], rot[2]);
        if (obj.has("cubes") && obj.get("cubes").isJsonArray()) {
            for (JsonElement elem : obj.getAsJsonArray("cubes")) {
                if (elem.isJsonObject()) {
                    bone.cubes.add(parseRawCube(elem.getAsJsonObject(), bone));
                }
            }
        }
        return bone;
    }

    private static RawCube parseRawCube(JsonObject obj, RawBone owner) {
        float[] origin = readVec3(obj, "origin", 0.0f, 0.0f, 0.0f);
        float[] size = readVec3(obj, "size", 0.0f, 0.0f, 0.0f);
        float[] pivot = readVec3(obj, "pivot", owner.pivotX, owner.pivotY, owner.pivotZ);
        float[] rot = readVec3(obj, "rotation", 0.0f, 0.0f, 0.0f);
        float inflate = readFloat(obj, "inflate", 0.0f);
        boolean mirror = obj.has("mirror") && obj.get("mirror").getAsBoolean();

        float boxU = 0.0f;
        float boxV = 0.0f;
        Map<String, FaceUv> perFaceUv = null;

        if (obj.has("uv")) {
            JsonElement uvElem = obj.get("uv");
            if (uvElem.isJsonArray()) {
                JsonArray arr = uvElem.getAsJsonArray();
                if (arr.size() >= 2) {
                    boxU = arr.get(0).getAsFloat();
                    boxV = arr.get(1).getAsFloat();
                }
            } else if (uvElem.isJsonObject()) {
                perFaceUv = new HashMap<>();
                for (Map.Entry<String, JsonElement> entry : uvElem.getAsJsonObject().entrySet()) {
                    if (entry.getValue().isJsonObject()) {
                        JsonObject faceObj = entry.getValue().getAsJsonObject();
                        float[] uvPos = readVec2(faceObj, "uv");
                        float[] uvSize = readVec2(faceObj, "uv_size");
                        perFaceUv.put(entry.getKey().toLowerCase(Locale.ROOT),
                                new FaceUv(uvPos[0], uvPos[1], uvSize[0], uvSize[1]));
                    }
                }
            }
        }

        return new RawCube(
                origin[0], origin[1], origin[2],
                size[0], size[1], size[2],
                pivot[0], pivot[1], pivot[2],
                rot[0], rot[1], rot[2],
                inflate, mirror, boxU, boxV, perFaceUv
        );
    }

    private static float readFloat(JsonObject obj, String key, float fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsFloat();
        }
        return fallback;
    }

    private static float[] readVec3(JsonObject obj, String key, float dx, float dy, float dz) {
        if (obj.has(key) && obj.get(key).isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray(key);
            if (arr.size() >= 3) {
                return new float[]{arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat()};
            }
        }
        return new float[]{dx, dy, dz};
    }

    private static float[] readVec2(JsonObject obj, String key) {
        if (obj.has(key) && obj.get(key).isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray(key);
            if (arr.size() >= 2) {
                return new float[]{arr.get(0).getAsFloat(), arr.get(1).getAsFloat()};
            }
        }
        return new float[]{0.0f, 0.0f};
    }

    private record ParsedGeometryData(float texWidth, float texHeight, Map<String, RawBone> bones) {
    }

    private record FaceUv(float u, float v, float uSize, float vSize) {
    }

    private static final class RawBone {
        final String name;
        final String parentName;
        final float pivotX;
        final float pivotY;
        final float pivotZ;
        final float rotX;
        final float rotY;
        final float rotZ;
        final List<RawCube> cubes = new ArrayList<>();
        final List<RawBone> children = new ArrayList<>();

        RawBone(String name, String parentName, float pivotX, float pivotY, float pivotZ, float rotX, float rotY, float rotZ) {
            this.name = name;
            this.parentName = parentName;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
            this.pivotZ = pivotZ;
            this.rotX = rotX;
            this.rotY = rotY;
            this.rotZ = rotZ;
        }
    }

    private record RawCube(
            float originX,
            float originY,
            float originZ,
            float sizeX,
            float sizeY,
            float sizeZ,
            float pivotX,
            float pivotY,
            float pivotZ,
            float rotX,
            float rotY,
            float rotZ,
            float inflate,
            boolean mirror,
            float boxU,
            float boxV,
            Map<String, FaceUv> perFaceUv
    ) {
        boolean hasRotation() {
            return Math.abs(rotX) > 1.0e-4f || Math.abs(rotY) > 1.0e-4f || Math.abs(rotZ) > 1.0e-4f;
        }
    }
}

