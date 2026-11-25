package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.HackersAndSlashers;

import net.dndats.hackersandslashers.client.utils.ClientUtils;

import net.dndats.hackersandslashers.common.data.WeaponStatsData;

import net.dndats.hackersandslashers.common.setup.ModAttributes;

import net.dndats.hackersandslashers.common.setup.ModDataComponents;

import net.dndats.hackersandslashers.scripting.enums.ItemCategory;

import net.dndats.hackersandslashers.scripting.enums.WeaponCategory;

import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;

import net.dndats.hackersandslashers.scripting.enums.WeaponMaterial;

import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;

import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;

import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;

import net.dndats.hackersandslashers.scripting.script_classes.StancesData;

import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;

import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;

import net.dndats.hackersandslashers.impl.manager.stats.PiercingStats;

import net.dndats.hackersandslashers.impl.tooltips.WeaponWeight;

import net.minecraft.core.BlockPos;

import net.minecraft.core.Holder;

import net.minecraft.core.Registry;

import net.minecraft.core.component.DataComponents;

import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.core.registries.Registries;

import net.minecraft.resources.ResourceKey;

import net.minecraft.resources.ResourceLocation;

import net.minecraft.server.level.ServerLevel;

import net.minecraft.world.item.Item;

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

import net.minecraft.world.item.ItemStack;

import net.minecraft.world.item.ProjectileWeaponItem;

import net.minecraft.world.item.ShieldItem;

import net.minecraft.world.item.SwordItem;

import net.minecraft.world.item.TieredItem;

import net.minecraft.world.item.Tiers;

import net.minecraft.world.item.component.ItemAttributeModifiers;

import net.minecraft.world.item.enchantment.Enchantment;

import net.minecraft.world.level.Level;

import net.minecraft.world.level.LevelAccessor;

import net.neoforged.fml.loading.FMLEnvironment;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public class ItemHelper {

    // Damage Methods

    public static void damageBlockWeapon(LivingEntity livingEntity, int amount) {

        if (livingEntity == null) return;

        ItemStack mainHand = livingEntity.getMainHandItem();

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

    public static boolean isHoldingParryItem(Player player) {

        if (player == null) return false;

        return isParryItem(player.getMainHandItem());

    }

    /**

     * Returns true if the player is holding any item that can participate in the combo system.

     * This includes parry items (weapons) in the main hand, or any MULTI_HANDED item with a moveset in either hand.

     */

    public static boolean isHoldingCombatItem(Player player) {

        if (player == null) return false;

        if (isParryItem(player.getMainHandItem())) return true;

        // Check if mainhand has a moveset

        CombatItem mainOverride = resolveScriptStats(player.getMainHandItem());

        if (mainOverride != null && mainOverride.moveset != null && !mainOverride.moveset.actions.isEmpty()) return true;

        // Check if offhand is MULTI_HANDED with a moveset

        CombatItem offOverride = resolveScriptStats(player.getOffhandItem());

        if (offOverride != null && offOverride.handedness == WeaponHandedness.MULTI_HANDED

                && offOverride.moveset != null && !offOverride.moveset.actions.isEmpty()) return true;

        return false;

    }

    // HANDLES DATA-DRIVEN WEAPON TYPE

    private static final Map<Item, CombatItem> RESOLVED_SCRIPTS_CACHE = new ConcurrentHashMap<>();

    public static void clearScriptCache() {

        RESOLVED_SCRIPTS_CACHE.clear();

    }

    /**

     * @deprecated Use {@link #clearScriptCache()} instead.

     */

    @Deprecated

    public static void clearPresetCache() {

        clearScriptCache();

    }

    public static CombatItem resolveScriptStats(ItemStack stack) {

        return resolveScriptStats(stack, null);

    }

    /**

     * @deprecated Use {@link #resolveScriptStats(ItemStack)} instead.

     */

    @Deprecated

    public static CombatItem resolvePresetStats(ItemStack stack) {

        return resolveScriptStats(stack);

    }

    /**

     * @deprecated Use {@link #resolveScriptStats(ItemStack, Player)} instead.

     */

    @Deprecated

    public static CombatItem resolvePresetStats(ItemStack stack, Player player) {

        return resolveScriptStats(stack, player);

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

        // 1. Exact item ID match in CombatItem byIdentifier / target
        if (specific == null) {
            for (CombatItem override : CombatItemLoader.INSTANCE.overrides.values()) {
                List<String> identifiers = override.byIdentifier != null ? override.byIdentifier : override.target;
                if (identifiers != null && identifiers.contains(id.toString())) {
                    specific = override;
                    break;
                }
            }
        }

        // 2. Tag match in byIdentifier / target (starting with '#')
        if (specific == null) {
            for (CombatItem override : CombatItemLoader.INSTANCE.overrides.values()) {
                List<String> identifiers = override.byIdentifier != null ? override.byIdentifier : override.target;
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

        // 3. Keyword matching (longest match wins)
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

        if (specific == null && !isMeleeWeapon(stack) && !isRangedWeapon(stack) && !isShield(stack)) {
            return null;
        }

        String style = null;
        if (specific != null && specific.weaponStyle != null && !specific.weaponStyle.isBlank()) {
            style = specific.weaponStyle;
        } else if (isRangedWeapon(stack)) {
            style = "BOW";
        } else if (isShield(stack)) {
            style = "SHIELD";
        } else {
            style = "SWORD";
        }

        String stylePresetName = style.toLowerCase(Locale.ROOT);
        ResourceLocation styleId = stylePresetName.contains(":")
                ? ResourceLocation.parse(stylePresetName)
                : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, stylePresetName);
        CombatItem defaultItem = CombatItemLoader.INSTANCE.getOverride(styleId);

        CombatItem finalStats;
        if (specific != null && defaultItem != null && specific != defaultItem) {
            finalStats = specific.mergeWith(defaultItem);
        } else if (specific != null) {
            finalStats = specific;
        } else {
            finalStats = defaultItem;
        }

        ResourceLocation fightStyleId = null;
        if (finalStats != null && finalStats.fightstyle != null && !finalStats.fightstyle.isBlank()) {
            fightStyleId = finalStats.fightstyle.contains(":")
                    ? ResourceLocation.parse(finalStats.fightstyle)
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, finalStats.fightstyle);
        } else if (style != null && !style.isBlank()) {
            fightStyleId = stylePresetName.contains(":")
                    ? ResourceLocation.parse(stylePresetName)
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, stylePresetName);
        }

        if (fightStyleId != null) {
            FightStyle fightStyle = FightStyleLoader.INSTANCE.getStyle(fightStyleId);
            if (fightStyle != null) {
                if (finalStats == null) {
                    finalStats = fightStyle.toCombatItem();
                } else {
                    if (finalStats.stances == null) {
                        finalStats.stances = fightStyle.stances;
                    } else if (fightStyle.stances != null) {
                        finalStats.stances = finalStats.stances.mergeWith(fightStyle.stances);
                    }

                    if (finalStats.moveset == null || finalStats.moveset.actions.isEmpty()) {
                        finalStats.moveset = fightStyle.moveset;
                    } else if (fightStyle.moveset != null) {
                        finalStats.moveset = finalStats.moveset.mergeWith(fightStyle.moveset);
                    }

                    if (finalStats.weaponCategory == null && fightStyle.weaponCategory != null) {
                        finalStats.weaponCategory = fightStyle.weaponCategory;
                    }
                    if (finalStats.handedness == null && fightStyle.handedness != null) {
                        finalStats.handedness = fightStyle.handedness;
                    }
                    if (finalStats.ultimateId == null && fightStyle.ultimateId != null) {
                        finalStats.ultimateId = fightStyle.ultimateId;
                    }
                }
            }
        }

        if (finalStats != null) {
            RESOLVED_SCRIPTS_CACHE.put(item, finalStats);
        }
        return applyRedirectedStyleIfPresent(finalStats, player);

    }

    private static CombatItem applyRedirectedStyleIfPresent(CombatItem base, Player player) {
        if (player != null && FightStyleManager.hasRedirectedStyle(player)) {
            ResourceLocation redirectedId = FightStyleManager.getRedirectedStyle(player);
            FightStyle redirectedStyle = FightStyleLoader.INSTANCE.getStyle(redirectedId);
            if (redirectedStyle != null) {
                CombatItem redirectedItem = (base != null)
                        ? base.mergeWith(redirectedStyle.toCombatItem())
                        : redirectedStyle.toCombatItem();
                if (redirectedStyle.moveset != null) {
                    redirectedItem.moveset = redirectedStyle.moveset;
                }
                if (redirectedStyle.stances != null) {
                    redirectedItem.stances = redirectedStyle.stances;
                }
                return redirectedItem;
            }
        }
        return base;
    }

    private static CombatItem getFightStyleOverride(Player player) {

        if (player == null && FMLEnvironment.dist.isClient()) {

            player = ClientUtils.getClientPlayer();

        }

        FightStyle activeStyle = null;

        if (player != null) {

            for (FightStyle style : FightStyleLoader.INSTANCE.fightStyles.values()) {

                for (String trigger : style.triggerItems) {

                    if (trigger.startsWith("#")) {

                        TagKey<Item> tagKey = TagKey.create(Registries.ITEM, ResourceLocation.parse(trigger.substring(1)));

                        for (ItemStack armor : player.getArmorSlots()) {

                            if (armor.is(tagKey)) {

                                if (activeStyle == null || style.priority > activeStyle.priority) {

                                    activeStyle = style;

                                }

                            }

                        }

                    } else {

                        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(trigger));

                        for (ItemStack armor : player.getArmorSlots()) {

                            if (armor.getItem() == item) {

                                if (activeStyle == null || style.priority > activeStyle.priority) {

                                    activeStyle = style;

                                }

                            }

                        }

                    }

                }

            }

        }

        if (activeStyle != null) {

            return activeStyle.toOverride();

        }

        ResourceLocation defaultId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "punches");

        FightStyle defaultStyle = FightStyleLoader.INSTANCE.getStyle(defaultId);

        if (defaultStyle != null) {

            return defaultStyle.toOverride();

        }

        return null;

    }

    /**
     * Resolves the weapon style of an item stack by checking its resolved combat script configuration.
     *
     * @param stack the item stack to inspect
     * @return the associated weapon style identifier, or {@code "SWORD"} if none could be identified
     */
    public static String getWeaponStyle(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "SWORD";
        CombatItem resolved = resolveScriptStats(stack);
        if (resolved != null && resolved.weaponStyle != null && !resolved.weaponStyle.isBlank()) {
            return resolved.weaponStyle;
        }
        return "SWORD";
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
        if (item.getItem() instanceof ProjectileWeaponItem) return true;

        CombatItem cached = RESOLVED_SCRIPTS_CACHE.get(item.getItem());
        if (cached != null && cached.weaponCategory != null) {
            return cached.weaponCategory.equals(WeaponCategory.RANGED);
        }

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem());
        CombatItem override = CombatItemLoader.INSTANCE.getOverride(id);
        if (override != null && override.weaponCategory != null) {
            return override.weaponCategory.equals(WeaponCategory.RANGED);
        }

        return false;
    }

    public static boolean isShield(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        if (item.getItem() instanceof ShieldItem) return true;

        CombatItem cached = RESOLVED_SCRIPTS_CACHE.get(item.getItem());
        if (cached != null && cached.weaponStyle != null) {
            return cached.weaponStyle.equalsIgnoreCase("SHIELD");
        }

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem());
        CombatItem override = CombatItemLoader.INSTANCE.getOverride(id);
        if (override != null && override.weaponStyle != null) {
            return override.weaponStyle.equalsIgnoreCase("SHIELD");
        }

        return false;
    }

    public static boolean isMeleeWeapon(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return false;
        }

        CombatItem cached = RESOLVED_SCRIPTS_CACHE.get(item.getItem());
        if (cached != null && cached.weaponCategory != null) {
            return cached.weaponCategory.equals(WeaponCategory.MELEE);
        }

        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem());
        CombatItem override = CombatItemLoader.INSTANCE.getOverride(id);
        if (override != null && override.weaponCategory != null) {
            return override.weaponCategory.equals(WeaponCategory.MELEE);
        }

        if (getItemCategory(item).equals(ItemCategory.WEAPON) || getItemCategory(item).equals(ItemCategory.WEAPON_TOOL)) {
            return true;
        }

        ItemAttributeModifiers modifiers = item.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (modifiers != null) {
            return modifiers.modifiers().stream().anyMatch(entry ->
                    entry.attribute().equals(Attributes.ATTACK_SPEED) || entry.attribute().equals(Attributes.ATTACK_DAMAGE)
            );
        }

        return false;
    }

    public static ItemCategory getItemCategory(ItemStack itemStack) {

        boolean isSword = itemStack.is(ItemTags.SWORD_ENCHANTABLE);

        boolean isMace = itemStack.is(ItemTags.MACE_ENCHANTABLE);

        boolean isTrident = itemStack.is(ItemTags.TRIDENT_ENCHANTABLE);

        boolean isAxe = itemStack.is(ItemTags.AXES);

        boolean isKnife = itemStack.getTags().anyMatch(tag -> tag.location().getPath().contains("knife"));

//        boolean isPickaxe = itemStack.is(ItemTags.,PICKAXES);

//        boolean isShovel = itemStack.is(ItemTags.SHOVELS);

        if (isSword || isMace || isTrident) return ItemCategory.WEAPON;

        else if (isAxe || isKnife) return ItemCategory.WEAPON_TOOL;

        else return ItemCategory.TOOL;

    }

    public static Holder<Enchantment> getEnchantmentHolder(Level level, String enchantmentName) {

        Registry<Enchantment> enchantmentRegistry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);

        ResourceKey<Enchantment> enchantmentKey = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(enchantmentName));

        return enchantmentRegistry.getHolderOrThrow(enchantmentKey);

    }

        public static boolean isParryItem(ItemStack item) {

        CombatItem override = resolveScriptStats(item);

        if (override != null && override.stances != null) {

            return override.stances.onParry != null;

        }

        return false;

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

            } else if (override.weaponAttributes != null && override.weaponAttributes.attackRange != null) {

                range = override.weaponAttributes.attackRange;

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

