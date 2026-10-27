package net.dndats.hackersandslashers.datapacks.models;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public class TrailColor {
    private final List<Integer> colors;
    private final float gradientRotation;
    private Float time;
    private TrailColor next;
    private final ColorModifier colorModifier;
    private final List<Float> positions;

    public static class ColorModifier {
        public final String type;
        public final List<float[]> modifiers;

        public ColorModifier(String type, List<float[]> modifiers) {
            this.type = type;
            this.modifiers = modifiers;
        }
    }

    /**
     * Constructs a TrailColor with uniform color distribution.
     *
     * @param colors The list of RGB color integers.
     * @param gradientRotation Rotation angle for gradient evaluation in degrees.
     * @param time Keyframe timestamp.
     * @param next Next color keyframe.
     * @param colorModifier Color modifier descriptor.
     */
    public TrailColor(List<Integer> colors, float gradientRotation, Float time, TrailColor next, ColorModifier colorModifier) {
        this(colors, gradientRotation, time, next, colorModifier, null);
    }

    /**
     * Constructs a TrailColor with explicit gradient stop positions.
     *
     * @param colors The list of RGB color integers.
     * @param gradientRotation Rotation angle for gradient evaluation in degrees.
     * @param time Keyframe timestamp.
     * @param next Next color keyframe.
     * @param colorModifier Color modifier descriptor.
     * @param positions Explicit stop positions between 0.0 and 1.0 for each color.
     */
    public TrailColor(List<Integer> colors, float gradientRotation, Float time, TrailColor next, ColorModifier colorModifier, List<Float> positions) {
        this.colors = colors;
        this.gradientRotation = gradientRotation;
        this.time = time;
        this.next = next;
        this.colorModifier = colorModifier;
        this.positions = positions != null ? positions : List.of();
    }

    /**
     * Serializes this color descriptor to JSON.
     *
     * @return The serialized JsonElement.
     */
    public JsonElement toJson() {
        JsonObject obj = new JsonObject();
        JsonArray colorsArray = new JsonArray();
        for (Integer c : colors) {
            if (c == -1) {
                colorsArray.add("base");
            } else {
                String hex = Integer.toHexString(c & 0xFFFFFF);
                while(hex.length() < 6) hex = "0" + hex;
                colorsArray.add("#" + hex);
            }
        }
        obj.add("colors", colorsArray);
        if (gradientRotation != 0f) obj.addProperty("gradientRotation", gradientRotation);
        if (time != null) obj.addProperty("time", time);
        if (next != null) obj.add("next", next.toJson());
        if (positions != null && !positions.isEmpty()) {
            JsonArray posArray = new JsonArray();
            for (Float p : positions) posArray.add(p);
            obj.add("positions", posArray);
        }
        if (colorModifier != null) {
            JsonObject modObj = new JsonObject();
            modObj.addProperty("type", colorModifier.type);
            JsonArray modsArray = new JsonArray();
            for (float[] m : colorModifier.modifiers) {
                JsonArray mArr = new JsonArray();
                for (float v : m) mArr.add(v);
                modsArray.add(mArr);
            }
            modObj.add("modifiers", modsArray);
            obj.add("colorModifier", modObj);
        }
        return obj;
    }

    public List<Integer> getColors() {
        return colors;
    }
    
    public ColorModifier getColorModifier() {
        return colorModifier;
    }

    public List<Integer> getEvaluatedColors(int weaponColor) {
        if (colorModifier != null && !colorModifier.modifiers.isEmpty()) {
            List<Integer> eval = new ArrayList<>();
            float[] baseComponents = null;
            if ("HSL".equals(colorModifier.type)) {
                baseComponents = rgbToHsl(weaponColor);
            } else {
                baseComponents = new float[] {
                    ((weaponColor >> 16) & 0xFF) / 255.0f,
                    ((weaponColor >> 8) & 0xFF) / 255.0f,
                    (weaponColor & 0xFF) / 255.0f
                };
            }

            for (float[] mod : colorModifier.modifiers) {
                if ("HSL".equals(colorModifier.type)) {
                    float h = baseComponents[0] * mod[0];
                    float s = Math.min(1.0f, baseComponents[1] * mod[1]);
                    float l = Math.min(1.0f, baseComponents[2] * mod[2]);
                    eval.add(hslToRgb(h, s, l));
                } else {
                    float r = Math.min(1.0f, baseComponents[0] * mod[0]);
                    float g = Math.min(1.0f, baseComponents[1] * mod[1]);
                    float b = Math.min(1.0f, baseComponents[2] * mod[2]);
                    
                    int ir = Math.clamp((int)(r * 255.0f), 0, 255);
                    int ig = Math.clamp((int)(g * 255.0f), 0, 255);
                    int ib = Math.clamp((int)(b * 255.0f), 0, 255);
                    eval.add(0xFF000000 | (ir << 16) | (ig << 8) | ib);
                }
            }
            return eval;
        }
        return colors;
    }

    public static float[] rgbToHsl(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float h = 0, s = 0, l = (max + min) / 2.0f;

        if (max != min) {
            float d = max - min;
            s = l > 0.5f ? d / (2.0f - max - min) : d / (max + min);
            if (max == r) {
                h = (g - b) / d + (g < b ? 6.0f : 0.0f);
            } else if (max == g) {
                h = (b - r) / d + 2.0f;
            } else {
                h = (r - g) / d + 4.0f;
            }
            h /= 6.0f;
        }
        return new float[]{h, s, l};
    }

    public static int hslToRgb(float h, float s, float l) {
        float r, g, b;

        if (s == 0.0f) {
            r = g = b = l; 
        } else {
            float q = l < 0.5f ? l * (1.0f + s) : l + s - l * s;
            float p = 2.0f * l - q;
            r = hueToRgb(p, q, h + 1.0f/3.0f);
            g = hueToRgb(p, q, h);
            b = hueToRgb(p, q, h - 1.0f/3.0f);
        }

        int ir = Math.clamp((int)(r * 255.0f), 0, 255);
        int ig = Math.clamp((int)(g * 255.0f), 0, 255);
        int ib = Math.clamp((int)(b * 255.0f), 0, 255);
        return 0xFF000000 | (ir << 16) | (ig << 8) | ib;
    }

    private static float hueToRgb(float p, float q, float t) {
        if (t < 0.0f) t += 1.0f;
        if (t > 1.0f) t -= 1.0f;
        if (t < 1.0f/6.0f) return p + (q - p) * 6.0f * t;
        if (t < 1.0f/2.0f) return q;
        if (t < 2.0f/3.0f) return p + (q - p) * (2.0f/3.0f - t) * 6.0f;
        return p;
    }

    public float getGradientRotation() {
        return gradientRotation;
    }

    public Float getTime() {
        return time;
    }

    public void setTime(Float time) {
        this.time = time;
    }

    public TrailColor getNext() {
        return next;
    }

    public void setNext(TrailColor next) {
        this.next = next;
    }

    public static TrailColor fromJson(JsonElement element) {
        TrailColor root = parseNode(element);

        // Post-process to assign missing times linearly
        int totalNodes = 0;
        TrailColor current = root;
        while (current != null) {
            totalNodes++;
            current = current.getNext();
        }

        current = root;
        int index = 0;
        while (current != null) {
            if (current.getTime() == null) {
                if (totalNodes <= 1) {
                    current.setTime(0.0f);
                } else {
                    current.setTime(index / (float)(totalNodes - 1));
                }
            }
            index++;
            current = current.getNext();
        }

        return root;
    }

    private static TrailColor parseNode(JsonElement element) {
        List<Integer> parsedColors = new ArrayList<>();
        float rotation = 0f;
        Float time = null;
        TrailColor next = null;
        ColorModifier colorModifier = null;

        if (element.isJsonPrimitive()) {
            parsedColors.add(parseColor(element.getAsString()));
        } else if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement e : array) {
                parsedColors.add(parseColor(e.getAsString()));
            }
        } else if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (obj.has("colors")) {
                JsonElement colorsElement = obj.get("colors");
                if (colorsElement.isJsonArray()) {
                    JsonArray array = colorsElement.getAsJsonArray();
                    for (JsonElement e : array) {
                        parsedColors.add(parseColor(e.getAsString()));
                    }
                } else if (colorsElement.isJsonPrimitive()) {
                    parsedColors.add(parseColor(colorsElement.getAsString()));
                }
            }
            if (obj.has("colorModifier")) {
                JsonObject modObj = obj.getAsJsonObject("colorModifier");
                String type = modObj.has("type") ? modObj.get("type").getAsString().toUpperCase() : "HSL";
                List<float[]> mods = new ArrayList<>();
                if (modObj.has("modifiers") && modObj.get("modifiers").isJsonArray()) {
                    JsonArray modsArr = modObj.getAsJsonArray("modifiers");
                    for (JsonElement e : modsArr) {
                        if (e.isJsonArray()) {
                            JsonArray comp = e.getAsJsonArray();
                            float p1 = comp.size() > 0 ? comp.get(0).getAsFloat() : 1.0f;
                            float p2 = comp.size() > 1 ? comp.get(1).getAsFloat() : 1.0f;
                            float p3 = comp.size() > 2 ? comp.get(2).getAsFloat() : 1.0f;
                            mods.add(new float[]{p1, p2, p3});
                        }
                    }
                }
                colorModifier = new ColorModifier(type, mods);
            }
            
            if (obj.has("gradientRotation")) {
                rotation = obj.get("gradientRotation").getAsFloat();
            }
            if (obj.has("time")) {
                time = obj.get("time").getAsFloat();
            }
            if (obj.has("next") && !obj.get("next").isJsonNull()) {
                next = parseNode(obj.get("next"));
            } else if (obj.has("then") && !obj.get("then").isJsonNull()) {
                next = parseNode(obj.get("then"));
            }
        }

        if (parsedColors.isEmpty() && colorModifier == null) {
            parsedColors.add(-1); // Default indicator to use weapon base color
        }
        
        // Limit to 5 colors max as requested
        if (parsedColors.size() > 5) {
            parsedColors = parsedColors.subList(0, 5);
        }
        
        return new TrailColor(parsedColors, rotation, time, next, colorModifier);
    }

    private static int parseColor(String hex) {
        if (hex == null) return -1;
        if (hex.startsWith("#")) hex = hex.substring(1);
        try {
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
