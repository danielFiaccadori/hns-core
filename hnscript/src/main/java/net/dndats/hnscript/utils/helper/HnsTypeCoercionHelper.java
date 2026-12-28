package net.dndats.hnscript.utils.helper;

import net.dndats.hnscript.api.annotations.HnsParam;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public final class HnsTypeCoercionHelper {

    public static final String UNSET_STRING_SENTINEL = "\0";

    private HnsTypeCoercionHelper() {
    }

    @Nullable
    public static Object coerce(@Nullable Object raw, Class<?> targetType, @Nullable HnsParam param) {
        if (raw == null) {
            return resolveDefault(param, targetType);
        }

        if (targetType == Object.class || targetType.isInstance(raw)) {
            return raw;
        }

        if (targetType == String.class) {
            return String.valueOf(raw);
        }
        if (targetType == double.class || targetType == Double.class) {
            return toDouble(raw, resolveDoubleDefault(param, 0.0));
        }
        if (targetType == float.class || targetType == Float.class) {
            return (float) toDouble(raw, resolveDoubleDefault(param, 0.0));
        }
        if (targetType == int.class || targetType == Integer.class) {
            return (int) Math.round(toDouble(raw, resolveIntDefault(param, 0)));
        }
        if (targetType == long.class || targetType == Long.class) {
            return Math.round(toDouble(raw, resolveIntDefault(param, 0)));
        }
        if (targetType == boolean.class || targetType == Boolean.class) {
            return toBoolean(raw, param != null && param.defaultBoolean());
        }
        if (targetType == ResourceLocation.class) {
            String str = String.valueOf(raw).trim();
            if (str.isEmpty()) {
                return resolveResourceDefault(param);
            }
            ResourceLocation parsed = ResourceLocation.tryParse(str);
            return parsed != null ? parsed : resolveResourceDefault(param);
        }
        if (targetType == Vec3.class) {
            Vec3 vec = toVec3(raw);
            return vec != null ? vec : null;
        }
        if (targetType == List.class && raw instanceof List<?> list) {
            return list;
        }
        if (targetType == Map.class && raw instanceof Map<?, ?> map) {
            return map;
        }

        return targetType.isPrimitive() ? resolveDefault(param, targetType) : null;
    }

    @Nullable
    public static Object resolveDefault(@Nullable HnsParam param, Class<?> targetType) {
        if (targetType == double.class || targetType == Double.class) {
            return param != null && !Double.isNaN(param.defaultDouble())
                    ? param.defaultDouble()
                    : (targetType.isPrimitive() ? 0.0 : (param != null && param.defaultInt() != Integer.MIN_VALUE ? (double) param.defaultInt() : null));
        }
        if (targetType == float.class || targetType == Float.class) {
            if (param != null && !Double.isNaN(param.defaultDouble())) {
                return (float) param.defaultDouble();
            }
            if (param != null && param.defaultInt() != Integer.MIN_VALUE) {
                return (float) param.defaultInt();
            }
            return targetType.isPrimitive() ? 0.0f : null;
        }
        if (targetType == int.class || targetType == Integer.class) {
            if (param != null && param.defaultInt() != Integer.MIN_VALUE) {
                return param.defaultInt();
            }
            if (param != null && !Double.isNaN(param.defaultDouble())) {
                return (int) Math.round(param.defaultDouble());
            }
            return targetType.isPrimitive() ? 0 : null;
        }
        if (targetType == long.class || targetType == Long.class) {
            if (param != null && param.defaultInt() != Integer.MIN_VALUE) {
                return (long) param.defaultInt();
            }
            if (param != null && !Double.isNaN(param.defaultDouble())) {
                return Math.round(param.defaultDouble());
            }
            return targetType.isPrimitive() ? 0L : null;
        }
        if (targetType == boolean.class || targetType == Boolean.class) {
            if (param != null) {
                return param.defaultBoolean();
            }
            return targetType.isPrimitive() ? Boolean.FALSE : null;
        }
        if (targetType == String.class) {
            if (param != null && !UNSET_STRING_SENTINEL.equals(param.defaultString())) {
                return param.defaultString();
            }
            return null;
        }
        if (targetType == ResourceLocation.class) {
            return resolveResourceDefault(param);
        }
        return null;
    }

    public static double toDouble(@Nullable Object value, double fallback) {
        if (value instanceof Number n) {
            double d = n.doubleValue();
            return Double.isFinite(d) ? d : fallback;
        }
        if (value instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        if (value instanceof String s) {
            try {
                double parsed = Double.parseDouble(s.trim());
                return Double.isFinite(parsed) ? parsed : fallback;
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public static boolean toBoolean(@Nullable Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.doubleValue() != 0.0;
        }
        if (value instanceof String s) {
            String trimmed = s.trim();
            if ("true".equalsIgnoreCase(trimmed)) {
                return true;
            }
            if ("false".equalsIgnoreCase(trimmed)) {
                return false;
            }
            return !trimmed.isEmpty();
        }
        return true;
    }

    @Nullable
    public static Vec3 toVec3(@Nullable Object raw) {
        if (raw instanceof Vec3 vec) {
            return vec;
        }
        if (raw instanceof List<?> list && list.size() >= 3) {
            return new Vec3(
                    toDouble(list.get(0), 0.0),
                    toDouble(list.get(1), 0.0),
                    toDouble(list.get(2), 0.0)
            );
        }
        return null;
    }

    private static double resolveDoubleDefault(@Nullable HnsParam param, double fallback) {
        if (param == null) {
            return fallback;
        }
        if (!Double.isNaN(param.defaultDouble())) {
            return param.defaultDouble();
        }
        if (param.defaultInt() != Integer.MIN_VALUE) {
            return param.defaultInt();
        }
        return fallback;
    }

    private static int resolveIntDefault(@Nullable HnsParam param, int fallback) {
        if (param == null) {
            return fallback;
        }
        if (param.defaultInt() != Integer.MIN_VALUE) {
            return param.defaultInt();
        }
        if (!Double.isNaN(param.defaultDouble())) {
            return (int) Math.round(param.defaultDouble());
        }
        return fallback;
    }

    @Nullable
    public static Integer tryParseHexColor(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String clean = raw.trim();
        String digits;
        if (clean.startsWith("#")) {
            digits = clean.substring(1).trim();
        } else if (clean.startsWith("0x") || clean.startsWith("0X")) {
            digits = clean.substring(2).trim();
        } else {
            return null;
        }
        if (digits.isEmpty() || digits.length() > 8) {
            return null;
        }
        try {
            long val = Long.parseLong(digits, 16);
            if (digits.length() <= 6) {
                return (int) (0xFF000000L | val);
            }
            return (int) val;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static int parseRgbHex(@Nullable String raw, int fallback) {
        Integer argb = tryParseHexColor(raw);
        return (argb != null ? argb : fallback) & 0xFFFFFF;
    }

    @Nullable
    private static ResourceLocation resolveResourceDefault(@Nullable HnsParam param) {
        if (param == null || UNSET_STRING_SENTINEL.equals(param.defaultString())) {
            return null;
        }
        String trimmed = param.defaultString().trim();
        return trimmed.isEmpty() ? null : ResourceLocation.tryParse(trimmed);
    }
}
