package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.common.data.WeaponStatsData;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.SynergyManager;
import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.enums.ItemCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.enums.WeaponMaterial;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ItemHelper {

    // Damage Methods

    public static void damageBlockWeapon(LivingEntity livingEntity, int amount) {
        if (livingEntity == null) return;
        ItemStack mainHand = livingEntity.getMainHandItem();
        if (SynergyHelper.hasPairedWeapon(mainHand)) {
            if (livingEntity.level() instanceof ServerLevel serverLevel) {
                int half = Math.max(1, amount / 2);
                mainHand.hurtAndBreak(half, serverLevel, livingEntity, s -> {});
                SynergyManager.damageSecondaryWeapon(serverLevel, livingEntity, mainHand, half);
            }
            return;
        }
        ItemStack offHand = livingEntity.getOffhandItem();
        if (mainHand.getItem() instanceof SwordItem && offHand.getItem() instanceof SwordItem) {
            damageAndDistribute(livingEntity.level(), mainHand, offHand, amount);
        } else {
            damage(livingEntity.level(), mainHand, amount);
        }
    }

    private static void damage(LevelAccessor world, ItemStack item, int amount) {
        if (isNullOrInvalid(world, item)) return;
        if (world instanceof ServerLevel level) {
            SoundEvent breakSound = item.getBreakingSound();
            item.hurtAndBreak(amount, level, null, stackProvider -> {});
            level.playSound(null, BlockPos.ZERO, breakSound, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    private static void damageAndDistribute(LevelAccessor world, ItemStack item1, ItemStack item2, int amount) {
        if (isNullOrInvalid(world, item1) || isNullOrInvalid(world, item2)) return;
        if (world instanceof ServerLevel level) {
            int halfAmount = amount / 2;
            item1.hurtAndBreak(halfAmount, level, null, stackProvider -> {});
            item2.hurtAndBreak(halfAmount, level, null, stackProvider -> {});
        }
    }

    private static boolean isNullOrInvalid(LevelAccessor world, ItemStack item) {
        return world == null || item == null || item.isEmpty();
    }

    // Item Checks

    public static boolean isHoldingDefenseItem(Player player) {
        if (player == null) return false;
        CombatItem effective = FightStyleHelper.resolveEffectiveMainStats(player);
        if (effective != null && effective.stances != null && effective.stances.onDefense != null) {
            return true;
        }
        return isDefenseItem(player.getMainHandItem());
    }

    /**
     * Returns true if the player is holding any item that can participate in the combo system.
     * This includes defensive combat items in the main hand, or any item with {@code canOffhandAttack = true}
     * and combat scripts in the offhand.
     */
    public static boolean isHoldingCombatItem(Player player) {
        if (player == null) return false;
        if (isDefenseItem(player.getMainHandItem())) return true;

        CombatItem mainOverride = FightStyleHelper.resolveEffectiveMainStats(player);
        if (hasCombatScripts(mainOverride)) return true;

        CombatItem offOverride = player.getOffhandItem().isEmpty() ? null : resolveScriptStats(player.getOffhandItem());
        if (offOverride != null && offOverride.canOffhandAttack
                && hasCombatScripts(offOverride)) return true;

        return false;
    }

    private static boolean hasCombatScripts(CombatItem item) {
        if (item == null) return false;
        if (item.moveset != null && !item.moveset.isEmpty()) return true;
        if (item.synergies != null && !item.synergies.isEmpty()) return true;
        return !AbilitiesComponent.getAttachedEntries(item).isEmpty();
    }

    // HANDLES DATA-DRIVEN WEAPON TYPE

    private static final Map<Item, CombatItem> RESOLVED_SCRIPTS_CACHE = new ConcurrentHashMap<>();

    public static void clearScriptCache() {
        RESOLVED_SCRIPTS_CACHE.clear();
        SynergyHelper.clearCache();
    }

    public static CombatItem resolveScriptStats(ItemStack stack) {
        return resolveScriptStats(stack, null);
    }

    public static CombatItem resolveScriptStats(ItemStack stack, Player player) {
        if (stack.isEmpty()) {
            CombatItem base = getFightStyleOverride(player);
            return applyRedirectedStyleIfPresent(base, player);
        }

        Item item = stack.getItem();
        CombatItem cached = RESOLVED_SCRIPTS_CACHE.get(item);
        if (cached != null) {
            return applyRedirectedStyleIfPresent(cached, player);
        }

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        CombatItem specific = CombatItemLoader.INSTANCE.getOverride(id);

        if (specific == null) {
            for (CombatItem override : CombatItemLoader.INSTANCE.overrides.values()) {
                List<String> identifiers = override.byIdentifier;
                if (identifiers != null && identifiers.contains(id.toString())) {
                    specific = override;
                    break;
                }
            }
        }

        if (specific == null) {
            for (CombatItem override : CombatItemLoader.INSTANCE.overrides.values()) {
                List<String> identifiers = override.byIdentifier;
                if (identifiers != null) {
                    for (String t : identifiers) {
                        if (t.startsWith("#")) {
                            TagKey<Item> tagKey = TagKey.create(Registries.ITEM, ResourceLocation.parse(t.substring(1)));
                            if (stack.is(tagKey)) {
                                specific = override;
                                break;
                            }
                        }
                    }
                }
                if (specific != null) break;
            }
        }

        if (specific == null) {
            String regPath = id.getPath().toLowerCase(Locale.ROOT);
            String[] words = regPath.split("[^a-z0-9]+");
            CombatItem bestKeywordMatch = null;
            int longestMatch = 0;

            for (CombatItem override : CombatItemLoader.INSTANCE.overrides.values()) {
                if (override.byKeywords != null) {
                    for (String kw : override.byKeywords) {
                        if (matchesKeyword(regPath, words, kw) && kw.length() > longestMatch) {
                            bestKeywordMatch = override;
                            longestMatch = kw.length();
                        }
                    }
                }
            }

            if (bestKeywordMatch != null) {
                specific = bestKeywordMatch;
            }
        }

        if (specific == null) {
            return null;
        }

        CombatItem finalStats = specific.mergeWith(specific);
        if (finalStats.fightstyle != null && !finalStats.fightstyle.isBlank()) {
            ResourceLocation fightStyleId = finalStats.fightstyle.contains(":")
                    ? ResourceLocation.parse(finalStats.fightstyle)
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, finalStats.fightstyle);
            FightStyle fightStyle = FightStyleLoader.INSTANCE.getStyle(fightStyleId);
            if (fightStyle != null) {
                attachFightStyle(finalStats, fightStyle);
            }
        }

        RESOLVED_SCRIPTS_CACHE.put(item, finalStats);
        return applyRedirectedStyleIfPresent(finalStats, player);

    }

    private static void attachFightStyle(CombatItem target, FightStyle fightStyle) {
        if (target == null || fightStyle == null) {
            return;
        }
        if (target.stances == null) {
            target.stances = fightStyle.stances;
        } else if (fightStyle.stances != null) {
            target.stances = target.stances.mergeWith(fightStyle.stances);
        }

        if (target.moveset == null || target.moveset.isEmpty()) {
            target.moveset = fightStyle.moveset;
        } else if (fightStyle.moveset != null) {
            target.moveset = target.moveset.mergeWith(fightStyle.moveset);
        }
    }

    private static CombatItem applyRedirectedStyleIfPresent(CombatItem base, Player player) {
        if (base == null) {
            return null;
        }
        if (player != null && FightStyleManager.hasRedirectedStyle(player)) {
            ResourceLocation redirectedId = FightStyleManager.getRedirectedStyle(player);
            FightStyle redirectedStyle = FightStyleLoader.INSTANCE.getStyle(redirectedId);
            if (redirectedStyle != null) {
                CombatItem redirectedItem = base.mergeWith(base);
                if (redirectedStyle.moveset != null) {
                    redirectedItem.moveset = redirectedStyle.moveset;
                }
                if (redirectedStyle.stances != null) {
                    redirectedItem.stances = redirectedStyle.stances;
                }
                if (!redirectedStyle.getEvents().isEmpty()) {
                    redirectedItem.getEvents().putAll(redirectedStyle.getEvents());
                }
                return redirectedItem;
            }
        }
        return base;
    }

    private static CombatItem getFightStyleOverride(Player player) {
        ResourceLocation defaultId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "punches");
        CombatItem punchesItem = CombatItemLoader.INSTANCE.getItem(defaultId);
        if (punchesItem == null) {
            return null;
        }
        CombatItem resolved = punchesItem.mergeWith(punchesItem);
        if (resolved.fightstyle != null && !resolved.fightstyle.isBlank()) {
            ResourceLocation styleId = ScriptIdHelper.resolveScriptId(resolved.fightstyle);
            FightStyle punchesStyle = styleId != null ? FightStyleLoader.INSTANCE.getStyle(styleId) : null;
            if (punchesStyle != null) {
                attachFightStyle(resolved, punchesStyle);
            }
        }
        return resolved;
    }

    /**
     * Resolves the weapon style of an item stack by checking its resolved combat script configuration.
     *
     * @param stack the item stack to inspect
     * @return the associated weapon style identifier, or {@code null} if not a combat item
     */
    public static String getWeaponStyle(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CombatItem resolved = resolveScriptStats(stack);
        if (resolved != null && resolved.weaponStyle != null && !resolved.weaponStyle.isBlank()) {
            return resolved.weaponStyle;
        }
        return null;
    }

    public static boolean isSameStyle(ItemStack stack1, ItemStack stack2) {
        if (stack1.isEmpty() && stack2.isEmpty()) return true;
        if (stack1.isEmpty() || stack2.isEmpty()) return false;

        String s1 = getWeaponStyle(stack1);
        String s2 = getWeaponStyle(stack2);
        return s1 != null && s1.equalsIgnoreCase(s2);
    }

    public static WeaponHandedness getHandedness(ItemStack stack) {
        if (stack.isEmpty()) return WeaponHandedness.ONE_HANDED;

        CombatItem stats = resolveScriptStats(stack);
        if (stats != null && stats.handedness != null) {
            return stats.handedness;
        }
        return WeaponHandedness.ONE_HANDED;
    }

    public static WeaponWeight getWeaponWeight(Player player, ItemStack itemStack) {
        if (ItemHelper.getAttackSpeed(itemStack, player) >= 2.25) {
            return WeaponWeight.LIGHT;
        }
        if (ItemHelper.getAttackSpeed(itemStack, player) >= 1.5) {
            return WeaponWeight.MEDIUM;
        }
        if (ItemHelper.getAttackSpeed(itemStack, player) < 1.5) {
            return WeaponWeight.HEAVY;
        }
        return WeaponWeight.MEDIUM;
    }

    private static boolean matchesKeyword(String regPath, String[] words, String keyword) {
        String cleanKw = keyword.toLowerCase(Locale.ROOT).trim();
        if (cleanKw.isEmpty()) return false;
        if (cleanKw.contains("_") || cleanKw.contains("-")) {
            return regPath.equals(cleanKw)
                    || regPath.startsWith(cleanKw + "_")
                    || regPath.endsWith("_" + cleanKw)
                    || regPath.contains("_" + cleanKw + "_")
                    || regPath.startsWith(cleanKw + "-")
                    || regPath.endsWith("-" + cleanKw)
                    || regPath.contains("-" + cleanKw + "-");
        }
        for (String word : words) {
            if (word.equals(cleanKw)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isRangedWeapon(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        CombatItem resolved = resolveScriptStats(item);
        return resolved != null && WeaponCategory.RANGED.equals(resolved.weaponCategory);
    }

    public static boolean isShield(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        CombatItem resolved = resolveScriptStats(item);
        return resolved != null && "SHIELD".equalsIgnoreCase(resolved.weaponStyle);
    }

    public static boolean isMeleeWeapon(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        CombatItem resolved = resolveScriptStats(item);
        return resolved != null && WeaponCategory.MELEE.equals(resolved.weaponCategory);
    }

    public static ItemCategory getItemCategory(ItemStack itemStack) {
        if (itemStack == null) return null;
        CombatItem resolved = resolveScriptStats(itemStack);
        return resolved != null ? resolved.itemCategory : null;
    }

    public static Holder<Enchantment> getEnchantmentHolder(Level level, String enchantmentName) {
        Registry<Enchantment> enchantmentRegistry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ResourceKey<Enchantment> enchantmentKey = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(enchantmentName));
        return enchantmentRegistry.getHolderOrThrow(enchantmentKey);
    }

    /**
     * Returns {@code true} if the given item defines a defense guard stance ({@code stances.onDefense}).
     *
     * @param item the item stack to inspect
     * @return {@code true} when the item supports the defense stance mechanic
     */
    public static boolean isDefenseItem(ItemStack item) {
        CombatItem override = resolveScriptStats(item);
        if (override != null && override.stances != null) {
            return override.stances.onDefense != null;
        }
        return false;
    }

    /**
     * Returns {@code true} if the item explicitly allows independent offhand attacks/actions
     * ({@code canOffhandAttack = true}).
     */
    public static boolean canOffhandAttack(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return false;
        }
        CombatItem resolved = resolveScriptStats(item);
        return resolved != null && resolved.canOffhandAttack;
    }

    /**
     * Checks whether the player currently has a valid basic melee attack moveset
     * from either their effective main-hand weapon/pair or an offhand item with {@code canOffhandAttack = true}.
     *
     * @param player The player to inspect.
     * @return {@code true} if {@code onBasicAttack} contains at least one attack step.
     */
    public static boolean hasBasicAttackMoveset(Player player) {
        if (player == null) {
            return false;
        }
        CombatItem mainStats = FightStyleHelper.resolveEffectiveMainStats(player);
        if (hasAttackSteps(mainStats)) {
            return true;
        }
        ItemStack offHand = player.getOffhandItem();
        if (!offHand.isEmpty()) {
            CombatItem offStats = resolveScriptStats(offHand, player);
            return offStats != null
                    && offStats.canOffhandAttack
                    && hasAttackSteps(offStats);
        }
        return false;
    }

    /**
     * Checks whether the player holds a vanilla shield (or shield-typed item) in either hand.
     *
     * @param player The player to inspect.
     * @return The equipped shield {@link ItemStack}, or {@link ItemStack#EMPTY} if none.
     */
    public static ItemStack getEquippedShieldStack(Player player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack main = player.getMainHandItem();
        if (isShield(main)) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (isShield(off)) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    /**
     * Checks whether a resolved {@link CombatItem} declares at least one basic attack combo step.
     *
     * @param stats The resolved combat item statistics (may be null).
     * @return {@code true} if {@code onBasicAttack} has at least one step.
     */
    public static boolean hasAttackSteps(CombatItem stats) {
        return stats != null && stats.moveset != null && stats.moveset.hasBasicAttackSteps();
    }

    // Attribute Getters

    public static WeaponStatsData getOrCalculateWeaponStats(ItemStack stack, Player player) {
        boolean isClient = player != null && player.level().isClientSide();
        if (stack.has(ModDataComponents.WEAPON_STATS.get())) {
            return stack.get(ModDataComponents.WEAPON_STATS.get());
        }

        CombatItem override = resolveScriptStats(stack);
        float range = 1.0f;
        if (override != null) {
            if (override.hitboxData != null && override.hitboxData.rangeMultiplier != null) {
                range = override.hitboxData.rangeMultiplier;
            } else {
                Double reachAttr = override.getAttributeAmount(ModAttributes.ATTACK_REACH.getId());
                if (reachAttr != null) {
                    range = reachAttr.floatValue();
                }
            }
        }

        float crit = 0.0f;
        float armPen = 0.0f;
        float lethality = 0.0f;
        if (override != null) {
            Double c = override.getAttributeAmount(ModAttributes.CRITICAL_MULTIPLIER.getId());
            if (c != null) crit = c.floatValue();

            Double a = override.getAttributeAmount(ModAttributes.ARMOR_PENETRATION.getId());
            if (a != null) armPen = a.floatValue();

            Double l = override.getAttributeAmount(ModAttributes.LETHALITY.getId());
            if (l != null) lethality = l.floatValue();
        }

        WeaponStatsData newData = new WeaponStatsData(range, crit, armPen, lethality);
        if (!isClient) {
            stack.set(ModDataComponents.WEAPON_STATS.get(), newData);
        }
        return newData;
    }

    public static StancesData getStances(ItemStack stack) {
        CombatItem preset = resolveScriptStats(stack);
        if (preset != null && preset.stances != null) {
            return preset.stances;
        }
        return null;
    }

    public static float getAttackSpeed(ItemStack item, Player player) {
        if (item == null || player == null) return 0;
        AttributeInstance attr = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attr == null) return 1.0f;

        float speed;

        if (ItemStack.isSameItemSameComponents(item, player.getMainHandItem())) {
            speed = (float) attr.getValue();
        } else {
            double weaponSpeedMod = item.getAttributeModifiers().modifiers().stream()
                    .filter(entry -> entry.attribute() == Attributes.ATTACK_SPEED)
                    .map(entry -> entry.modifier().amount())
                    .findFirst()
                    .orElse(0.0);

            CombatItem override = resolveScriptStats(item);
            if (override != null && override.attributes != null) {
                for (var config : override.attributes) {
                    if (config.isSet && (config.attribute.getPath().equals("attack_speed") 
                            || config.attribute.getPath().equals("generic.attack_speed"))) {
                        weaponSpeedMod = config.amount - attr.getBaseValue();
                        break;
                    }
                }
            }

            double base = attr.getBaseValue();
            double sumAdd = base + weaponSpeedMod;
            double sumMultBase = 0.0;
            double multTotal = 1.0;

            for (AttributeModifier mod : attr.getModifiers()) {
                String path = mod.id().getPath();
                if (mod.id().equals(Item.BASE_ATTACK_SPEED_ID) || path.contains("base_attack_") || path.contains("weapon") || path.contains("mainhand") || path.contains("tool") || path.startsWith("preset_") || path.startsWith("bonding_")) {
                    continue;
                }
                switch (mod.operation()) {
                    case ADD_VALUE -> sumAdd += mod.amount();
                    case ADD_MULTIPLIED_BASE -> sumMultBase += mod.amount();
                    case ADD_MULTIPLIED_TOTAL -> multTotal *= (1.0 + mod.amount());
                }
            }

            speed = (float) (sumAdd * (1.0 + sumMultBase) * multTotal);
        }

        if (player.isInWater()) {
            boolean ignorePenalty = player.hasEffect(MobEffects.CONDUIT_POWER);
            if (!ignorePenalty) {
                try {
                    var aqua = getEnchantmentHolder(player.level(), "aqua_affinity");
                    var depth = getEnchantmentHolder(player.level(), "depth_strider");
                    for (ItemStack armor : player.getArmorSlots()) {
                        if (armor.getEnchantmentLevel(aqua) > 0 || armor.getEnchantmentLevel(depth) > 0) {
                            ignorePenalty = true;
                            break;
                        }
                    }
                } catch (Exception ignored) {}
            }
            if (!ignorePenalty) {
                speed *= 0.6f;
            }
        } else if (player.isInLava()) {
            speed *= 0.3f;
        }

        return speed;
    }

    /**
     * Calculates the baseline attack speed of the weapon combined with the player's base speed,
     * ignoring any additional external modifiers (such as runes, haste effects, or temporary buffs).
     * Used for non-basic attacks (power attacks, jump attacks, ultimates).
     *
     * @param item The weapon item stack.
     * @param player The player wielding the weapon.
     * @return The baseline attack speed (clamped to at least 0.1).
     */
    public static float getBaseWeaponAttackSpeed(ItemStack item, Player player) {
        if (item == null || player == null) return 0.0f;

        CombatItem override = resolveScriptStats(item);
        if (override != null && override.attributes != null) {
            for (var config : override.attributes) {
                if (config.isSet && (config.attribute.getPath().equals("attack_speed") 
                        || config.attribute.getPath().equals("generic.attack_speed"))) {
                    return (float) config.amount;
                }
            }
        }

        AttributeInstance attr = player.getAttribute(Attributes.ATTACK_SPEED);
        double base = attr != null ? attr.getBaseValue() : 4.0;

        double weaponSpeedMod = 0.0;
        boolean foundMod = false;

        for (var entry : item.getAttributeModifiers().modifiers()) {
            if (entry.attribute() == Attributes.ATTACK_SPEED) {
                AttributeModifier mod = entry.modifier();
                String path = mod.id().getPath();
                if (mod.id().equals(Item.BASE_ATTACK_SPEED_ID) || path.contains("base_attack_") || path.contains("weapon") || path.contains("mainhand") || path.contains("tool") || path.startsWith("preset_") || path.startsWith("bonding_")) {
                    weaponSpeedMod += mod.amount();
                    foundMod = true;
                }
            }
        }

        if (!foundMod && attr != null && ItemStack.isSameItemSameComponents(item, player.getMainHandItem())) {
            for (AttributeModifier mod : attr.getModifiers()) {
                String path = mod.id().getPath();
                if (mod.id().equals(Item.BASE_ATTACK_SPEED_ID) || path.contains("base_attack_") || path.contains("weapon") || path.contains("mainhand") || path.contains("tool") || path.startsWith("preset_") || path.startsWith("bonding_")) {
                    weaponSpeedMod += mod.amount();
                }
            }
        }

        float speed = (float) Math.max(0.1, base + weaponSpeedMod);

        if (player.isInWater()) {
            boolean ignorePenalty = player.hasEffect(MobEffects.CONDUIT_POWER);
            if (!ignorePenalty) {
                try {
                    var aqua = getEnchantmentHolder(player.level(), "aqua_affinity");
                    var depth = getEnchantmentHolder(player.level(), "depth_strider");
                    for (ItemStack armor : player.getArmorSlots()) {
                        if (armor.getEnchantmentLevel(aqua) > 0 || armor.getEnchantmentLevel(depth) > 0) {
                            ignorePenalty = true;
                            break;
                        }
                    }
                } catch (Exception ignored) {}
            }
            if (!ignorePenalty) {
                speed *= 0.6f;
            }
        } else if (player.isInLava()) {
            speed *= 0.3f;
        }

        return speed;
    }

    public static float getBaseAttackDamage(ItemStack item, Player player) {
        if (item == null || player == null) return 0;

        CombatItem override = resolveScriptStats(item);
        if (override != null && override.attributes != null) {
            for (var config : override.attributes) {
                if (config.isSet && (config.attribute.getPath().equals("attack_damage") 
                        || config.attribute.getPath().equals("generic.attack_damage"))) {
                    return (float) config.amount;
                }
            }
        }

        AttributeInstance attr = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attr == null) return 0f;
        if (ItemStack.isSameItemSameComponents(item, player.getMainHandItem())) {
            return (float) attr.getValue();
        }

        double weaponDmgMod = item.getAttributeModifiers().modifiers().stream()
                .filter(entry -> entry.attribute() == Attributes.ATTACK_DAMAGE)
                .map(entry -> entry.modifier().amount())
                .findFirst()
                .orElse(0.0);
        if (weaponDmgMod <= 0.0) {
            return 0f;
        }

        double base = attr.getBaseValue();
        double sumAddValue = base + weaponDmgMod;
        double sumMultiplyBase = 0.0;
        double multTotal = 1.0;

        for (AttributeModifier mod : attr.getModifiers()) {
            String path = mod.id().getPath();
            if (mod.id().equals(Item.BASE_ATTACK_DAMAGE_ID) || path.contains("base_attack_") || path.contains("weapon") || path.contains("mainhand") || path.contains("tool") || path.startsWith("preset_") || path.startsWith("bonding_")) {
                continue;
            }
            switch (mod.operation()) {
                case ADD_VALUE -> sumAddValue += mod.amount();
                case ADD_MULTIPLIED_BASE -> sumMultiplyBase += mod.amount();
                case ADD_MULTIPLIED_TOTAL -> multTotal *= (1.0 + mod.amount());
            }
        }

        return (float) (sumAddValue * (1.0 + sumMultiplyBase) * multTotal);
    }

    // Utility

    public static String getRegistryName(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) return "unknown_item";
        return itemStack.getItem().toString().toLowerCase();
    }

    public static WeaponMaterial getWeaponMaterial(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) return WeaponMaterial.METAL;
        if (itemStack.is(ItemTags.PLANKS) || itemStack.is(ItemTags.LOGS) || itemStack.is(ItemTags.WOODEN_BUTTONS) || itemStack.is(ItemTags.WOODEN_DOORS) || itemStack.is(ItemTags.WOODEN_FENCES) || itemStack.is(ItemTags.WOODEN_PRESSURE_PLATES) || itemStack.is(ItemTags.WOODEN_SLABS) || itemStack.is(ItemTags.WOODEN_STAIRS) || itemStack.is(ItemTags.WOODEN_TRAPDOORS)) {
            return WeaponMaterial.WOOD;
        }
        if (itemStack.getItem() instanceof TieredItem tieredItem) {
            if (tieredItem.getTier() == Tiers.WOOD) {
                return WeaponMaterial.WOOD;
            }
        }
        if (itemStack.getTags().anyMatch(tag -> tag.location().getPath().contains("wooden") || tag.location().getPath().contains("wood"))) {
            return WeaponMaterial.WOOD;
        }
        if (getRegistryName(itemStack).contains("wood")) {
            return WeaponMaterial.WOOD;
        }
        return WeaponMaterial.METAL;
    }

}

