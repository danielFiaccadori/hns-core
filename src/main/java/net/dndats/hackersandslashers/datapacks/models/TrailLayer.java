package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class TrailLayer {
    public static class TrailParticleConfig {
        public final ResourceLocation texture;
        public final String blendMode;
        public final String easeMode;
        public final float durationMultiplier;
        public final float opacity;
        public final float scaleMultiplier;
        public final float density;
        public final TrailColor color;

        public TrailParticleConfig(ResourceLocation texture, String blendMode, String easeMode, float durationMultiplier, float opacity, float scaleMultiplier, float density, TrailColor color) {
            this.texture = texture;
            this.blendMode = blendMode;
            this.easeMode = easeMode;
            this.durationMultiplier = durationMultiplier;
            this.opacity = opacity;
            this.scaleMultiplier = scaleMultiplier;
            this.density = density;
            this.color = color;
        }

        public JsonObject toJson() {
            JsonObject obj = new JsonObject();
            if (texture != null) obj.addProperty("texture", texture.toString());
            if (blendMode != null) obj.addProperty("blendMode", blendMode);
            if (easeMode != null) obj.addProperty("easeMode", easeMode);
            obj.addProperty("durationMultiplier", durationMultiplier);
            obj.addProperty("opacity", opacity);
            obj.addProperty("scaleMultiplier", scaleMultiplier);
            obj.addProperty("density", density);
            if (color != null) obj.add("color", color.toJson());
            return obj;
        }

        public static TrailParticleConfig fromJson(JsonObject obj, TrailLayer parent) {
            ResourceLocation texture = obj.has("texture") ? ResourceLocation.parse(obj.get("texture").getAsString()) : (parent.getTextures() != null && !parent.getTextures().isEmpty() ? parent.getTextures().get(0) : ResourceLocation.parse("minecraft:textures/particle/crit.png"));
            String blendMode = obj.has("blendMode") ? obj.get("blendMode").getAsString() : parent.getBlendMode();
            String easeMode = obj.has("easeMode") ? obj.get("easeMode").getAsString() : parent.getEaseMode();
            float durationMultiplier = obj.has("durationMultiplier") ? obj.get("durationMultiplier").getAsFloat() : parent.getDurationMultiplier();
            float opacity = obj.has("opacity") ? obj.get("opacity").getAsFloat() : parent.getOpacity();
            float scaleMultiplier = obj.has("scaleMultiplier") ? obj.get("scaleMultiplier").getAsFloat() : parent.getScaleMultiplier();
            float density = obj.has("density") ? obj.get("density").getAsFloat() : 1.0f;
            TrailColor color = obj.has("color") ? TrailColor.fromJson(obj.get("color")) : parent.getColor();
            return new TrailParticleConfig(texture, blendMode, easeMode, durationMultiplier, opacity, scaleMultiplier, density, color);
        }
    }

    private final String id;
    private final List<ResourceLocation> textures;
    private final String blendMode;
    private final TrailColor color;
    private final String easeMode;
    private final float durationMultiplier;
    private final String condition;
    private final float opacity;
    private final float scaleMultiplier;
    private final List<TrailLayer> variants;
    private TrailParticleConfig particles;

    public TrailLayer(String id, List<ResourceLocation> textures, String blendMode, TrailColor color, String easeMode, float durationMultiplier, String condition, float opacity, float scaleMultiplier, List<TrailLayer> variants) {
        this.id = id;
        this.textures = textures;
        this.blendMode = blendMode;
        this.color = color;
        this.easeMode = easeMode;
        this.durationMultiplier = durationMultiplier;
        this.condition = condition;
        this.opacity = opacity;
        this.scaleMultiplier = scaleMultiplier;
        this.variants = variants;
    }

    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        if (id != null) obj.addProperty("id", id);
        if (textures != null && !textures.isEmpty()) {
            JsonArray texArray = new JsonArray();
            for (ResourceLocation tex : textures) texArray.add(tex.toString());
            obj.add("textures", texArray);
        }
        if (blendMode != null) obj.addProperty("blendMode", blendMode);
        if (color != null) obj.add("color", color.toJson());
        if (easeMode != null) obj.addProperty("easeMode", easeMode);
        obj.addProperty("durationMultiplier", durationMultiplier);
        if (condition != null) obj.addProperty("condition", condition);
        obj.addProperty("opacity", opacity);
        obj.addProperty("scaleMultiplier", scaleMultiplier);
        if (variants != null && !variants.isEmpty()) {
            JsonArray varArray = new JsonArray();
            for (TrailLayer v : variants) varArray.add(v.toJson());
            obj.add("variants", varArray);
        }
        if (particles != null) obj.add("particles", particles.toJson());
        return obj;
    }

    public void setParticles(TrailParticleConfig particles) {
        this.particles = particles;
    }

    public TrailParticleConfig getParticles() {
        return particles;
    }

    public String getId() {
        return id;
    }

    public List<ResourceLocation> getTextures() {
        return textures;
    }


    public String getBlendMode() {
        return blendMode;
    }

    public TrailColor getColor() {
        return color;
    }

    public String getEaseMode() {
        return easeMode;
    }

    public float getDurationMultiplier() {
        return durationMultiplier;
    }

    public String getCondition() {
        return condition;
    }

    public float getOpacity() {
        return opacity;
    }

    public float getScaleMultiplier() {
        return scaleMultiplier;
    }

    public List<TrailLayer> getVariants() {
        return variants;
    }

    private boolean evaluateCondition(String cond, net.minecraft.world.entity.LivingEntity living, net.minecraft.world.item.ItemStack weapon) {
        if (cond == null || cond.isEmpty()) {
            return true;
        }
        if (living != null && weapon != null) {
            try {
                var holder = net.dndats.hackersandslashers.utils.helper.ItemHelper.getEnchantmentHolder(living.level(), cond);
                if (weapon.getEnchantmentLevel(holder) > 0) {
                    return true;
                }
            } catch (Exception ignored) {}
        }
        return false;
    }

    public TrailLayer resolveVariant(net.minecraft.world.entity.LivingEntity living, net.minecraft.world.item.ItemStack weapon) {
        if (variants == null || variants.isEmpty()) {
            return evaluateCondition(this.condition, living, weapon) ? this : null;
        }

        for (TrailLayer variant : variants) {
            if (evaluateCondition(variant.getCondition(), living, weapon)) {
                return variant;
            }
        }

        return evaluateCondition(this.condition, living, weapon) ? this : null;
    }

    public static TrailLayer fromJson(JsonObject obj) {
        String id = obj.has("id") ? obj.get("id").getAsString() : "base";
        
        List<ResourceLocation> textures = new ArrayList<>();
        if (obj.has("textures")) {
            JsonArray texArray = obj.getAsJsonArray("textures");
            for (JsonElement element : texArray) {
                textures.add(ResourceLocation.parse(element.getAsString()));
            }
        }

        String blendMode = obj.has("blendMode") ? obj.get("blendMode").getAsString() : "translucent";
        
        JsonElement colorElement = obj.has("color") ? obj.get("color") : (obj.has("colorMultiplier") ? obj.get("colorMultiplier") : null);
        TrailColor color = colorElement != null ? TrailColor.fromJson(colorElement) : new TrailColor(List.of(-1), 0f, null, null, null);
        
        String easeMode = obj.has("easeMode") ? obj.get("easeMode").getAsString() : "shrink_and_fade";
        float durationMultiplier = obj.has("durationMultiplier") ? obj.get("durationMultiplier").getAsFloat() : 1.0f;
        String condition = obj.has("condition") ? obj.get("condition").getAsString() : null;
        float opacity = obj.has("opacity") ? obj.get("opacity").getAsFloat() : 1.0f;
        float scaleMultiplier = obj.has("scaleMultiplier") ? obj.get("scaleMultiplier").getAsFloat() : 1.0f;

        List<TrailLayer> variants = null;
        if (obj.has("variants")) {
            variants = new ArrayList<>();
            JsonArray varArray = obj.getAsJsonArray("variants");
            for (JsonElement element : varArray) {
                JsonObject varObj = element.getAsJsonObject();
                JsonObject merged = new JsonObject();
                // Inherit properties from base object
                for (java.util.Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                    if (!entry.getKey().equals("variants") && !entry.getKey().equals("condition")) {
                        merged.add(entry.getKey(), entry.getValue());
                    }
                }
                // Override with variant properties
                for (java.util.Map.Entry<String, JsonElement> entry : varObj.entrySet()) {
                    merged.add(entry.getKey(), entry.getValue());
                }
                variants.add(TrailLayer.fromJson(merged));
            }
        }

        TrailLayer layer = new TrailLayer(id, textures, blendMode, color, easeMode, durationMultiplier, condition, opacity, scaleMultiplier, variants);
        if (obj.has("particles")) {
            layer.setParticles(TrailParticleConfig.fromJson(obj.getAsJsonObject("particles"), layer));
        }
        
        return layer;
    }
}
