package net.dndats.hackersandslashers.client.utils;

import com.mojang.datafixers.util.Either;
import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.data.SoulWeaponData;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.impl.item.RuneItem;
import net.dndats.hackersandslashers.impl.manager.DamageManager;
import net.dndats.hackersandslashers.impl.manager.stats.CriticalStats;
import net.dndats.hackersandslashers.impl.manager.stats.PiercingStats;
import net.dndats.hackersandslashers.impl.manager.stats.WeightStats;
import net.dndats.hackersandslashers.impl.tooltips.AbilityTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.CustomTextTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.HandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.RuneHeaderTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.TooltipElement;
import net.dndats.hackersandslashers.impl.tooltips.WeaponHeaderTooltipComponent;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.ScriptAttributeModifier;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.TooltipData;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TooltipEntry;
import net.dndats.hackersandslashers.utils.helper.ArtifactHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.dndats.hnscript.client.utils.DynamicTextureManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class WeaponTooltipHelper {

    private static final String LEGENDARY_TOOLTIPS_MODID = "legendarytooltips";

    private WeaponTooltipHelper() {
    }

    public static boolean shouldCustomizeTooltip(@Nullable Player player, @Nullable ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) {
            return false;
        }
        return ItemHelper.isMeleeWeapon(stack)
                || ItemHelper.isRangedWeapon(stack)
                || stack.getItem() instanceof ArmorItem;
    }

    public static void skipVanillaAttributeTooltips(GatherSkippedAttributeTooltipsEvent event) {
        Player player = event.getContext().player();
        if (player == null) {
            player = Minecraft.getInstance().player;
        }
        if (shouldCustomizeTooltip(player, event.getStack())) {
            event.setSkipAll(true);
        }
    }

    public static void stripFallbackVanillaAttributes(ItemTooltipEvent event) {
        if (shouldCustomizeTooltip(event.getEntity(), event.getItemStack())) {
            event.getToolTip().removeIf(WeaponTooltipHelper::containsVanillaAttributeKey);
        }
    }

    // Runs at HIGH priority before Enchantment Descriptions so native enchantment components are preserved.
    public static void injectPairedEnchantments(ItemTooltipEvent event) {
        ItemStack primary = event.getItemStack();
        if (!shouldCustomizeTooltip(event.getEntity(), primary) || !SynergyHelper.hasPairedWeapon(primary)) {
            return;
        }

        ItemStack secondary = SynergyHelper.peekSecondaryWeapon(primary);
        if (secondary.isEmpty()) {
            return;
        }

        List<Component> secondaryEnchants = new ArrayList<>();
        ItemEnchantments storedSecondary = secondary.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        storedSecondary.addToTooltip(event.getContext(), secondaryEnchants::add, event.getFlags());

        List<Component> tooltip = event.getToolTip();
        int firstEnchIndex = -1;
        int lastEnchIndex = -1;
        for (int i = 0; i < tooltip.size(); i++) {
            if (isEnchantmentLine(tooltip.get(i))) {
                if (firstEnchIndex == -1) {
                    firstEnchIndex = i;
                }
                lastEnchIndex = i;
            }
        }

        if (firstEnchIndex == -1 && secondaryEnchants.isEmpty()) {
            return;
        }

        int insertAt = firstEnchIndex != -1 ? lastEnchIndex + 1 : Math.min(1, tooltip.size());
        if (firstEnchIndex != -1) {
            tooltip.add(firstEnchIndex, Component.empty());
            tooltip.add(firstEnchIndex + 1, buildEnchantHeader("[R]", "Right Hand"));
            insertAt += 2;
        } else {
            tooltip.add(insertAt++, Component.empty());
        }

        if (!secondaryEnchants.isEmpty()) {
            tooltip.add(insertAt++, buildEnchantHeader("[L]", "Left Hand"));
            tooltip.addAll(insertAt, secondaryEnchants);
        }
    }

    public static void applyGatherComponents(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        Player player = Minecraft.getInstance().player;

        if (shouldCustomizeTooltip(player, stack)) {
            applyWeaponOrArmorTooltip(event, stack, player);
        } else if (stack.getItem() instanceof RuneItem) {
            applyRuneTooltip(event, stack);
        } else if (ArtifactHelper.isArtifactItem(stack)) {
            applyArtifactTooltip(event, stack);
        }
    }

    private static void applyWeaponOrArmorTooltip(RenderTooltipEvent.GatherComponents event, ItemStack stack, Player player) {
        var tooltipElements = event.getTooltipElements();
        if (!tooltipElements.isEmpty()) {
            tooltipElements.remove(0);
        }

        CombatItem baseOverride = ItemHelper.resolveScriptStats(stack);
        CombatItem override = SynergyHelper.resolveEffectivePairedStats(stack, baseOverride);
        String category = resolveCategoryLabel(override);

        tooltipElements.add(0, Either.right(new WeaponHeaderTooltipComponent(stack, stack.getHoverName(), category)));

        int desiredIndex = ModList.get().isLoaded(LEGENDARY_TOOLTIPS_MODID) ? 3 : 1;
        int insertionIndex = Math.min(desiredIndex, tooltipElements.size());

        boolean isPaired = SynergyHelper.hasPairedWeapon(stack);
        ItemStack secondary = isPaired ? SynergyHelper.peekSecondaryWeapon(stack) : ItemStack.EMPTY;

        if (ItemHelper.isMeleeWeapon(stack)) {
            WeaponHandedness handedness = isPaired ? WeaponHandedness.TWO_HANDED : ItemHelper.getHandedness(stack);
            tooltipElements.add(insertionIndex++, Either.right(new HandednessTooltipComponent(handedness)));

            if (isPaired && !secondary.isEmpty()) {
                tooltipElements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(buildHandNameLine("[R]", stack))));
                tooltipElements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(buildHandNameLine("[L]", secondary))));
            }
        }

        if (stack.getItem() instanceof ArmorItem armorItem) {
            WeightStats weightStats = StealthHelper.getArmorWeight(armorItem, player);
            tooltipElements.add(insertionIndex++, iconStat(
                    "textures/gui/icons/armor_weight.png",
                    buildStatText(weightStats.getArmorWeight().getDescription(), "Armor Weight", false)
            ));
        } else {
            insertionIndex = appendWeaponPrimaryStats(tooltipElements, insertionIndex, stack, secondary, isPaired, player);
        }

        List<Either<FormattedText, TooltipComponent>> advancedElements = new ArrayList<>();
        if (!(stack.getItem() instanceof ArmorItem)) {
            appendCoreWeaponModifiers(advancedElements, stack, override, player);
        }
        appendStackAttributeModifiers(advancedElements, stack, secondary, override, isPaired);

        if (!advancedElements.isEmpty()) {
            if (Screen.hasShiftDown()) {
                tooltipElements.addAll(insertionIndex, advancedElements);
                insertionIndex += advancedElements.size();
            } else {
                Component shiftComp = Component.literal(" +" + advancedElements.size() + " Modifiers (Hold SHIFT)")
                        .withStyle(style -> style.withColor(ChatFormatting.DARK_GRAY)
                                .withItalic(true)
                                .withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
                tooltipElements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(shiftComp)));
            }
        }

        appendItemDescriptionAndAbilities(tooltipElements, insertionIndex, override);
    }

    private static int appendWeaponPrimaryStats(
            List<Either<FormattedText, TooltipComponent>> elements,
            int insertionIndex,
            ItemStack primary,
            ItemStack secondary,
            boolean isPaired,
            Player player
    ) {
        float rightDamage = ItemHelper.getBaseAttackDamage(primary, player);
        float leftDamage = isPaired && !secondary.isEmpty() ? ItemHelper.getBaseAttackDamage(secondary, player) : 0.0f;
        if (rightDamage > 0 || leftDamage > 0) {
            String value = formatDualStatValue(rightDamage, leftDamage, isPaired && !secondary.isEmpty());
            elements.add(insertionIndex++, iconStat(
                    "textures/gui/icons/attack_damage.png",
                    buildStatText(value, "Attack Damage", false)
            ));
        }

        float rightSpeed = ItemHelper.getAttackSpeed(primary, player);
        float leftSpeed = isPaired && !secondary.isEmpty() ? ItemHelper.getAttackSpeed(secondary, player) : 0.0f;
        if (rightSpeed > 0 || leftSpeed > 0) {
            String value = formatDualStatValue(rightSpeed, leftSpeed, isPaired && !secondary.isEmpty());
            elements.add(insertionIndex++, iconStat(
                    "textures/gui/icons/attack_speed.png",
                    buildStatText(value, "Attack Speed", false)
            ));
        }

        return insertionIndex;
    }

    private static void appendCoreWeaponModifiers(
            List<Either<FormattedText, TooltipComponent>> advancedElements,
            ItemStack stack,
            @Nullable CombatItem override,
            Player player
    ) {
        CriticalStats criticalStats = DamageManager.calculateCriticalStats(stack, player);
        float critMultiplier = criticalStats.getFinalRounded();
        if (critMultiplier > 1) {
            boolean isEnchanted = criticalStats.enchantmentBonus > 1;
            advancedElements.add(iconStat(
                    "textures/gui/icons/crit.png",
                    buildStatText(critMultiplier + "x", "Critical Multiplier", isEnchanted)
            ));
        }

        PiercingStats piercingStats = DamageManager.calculatePiercingStats(stack, player);
        float armorPenetration = piercingStats.getFinalArmorPenetrationRounded();
        float lethality = piercingStats.getFinalLethalityRounded();

        if (armorPenetration > 0) {
            advancedElements.add(iconStat(
                    "textures/gui/icons/pen.png",
                    buildStatText(armorPenetration + "%", "Armor Penetration", false)
            ));
        }

        if (lethality > 0) {
            advancedElements.add(iconStat(
                    "textures/gui/icons/pen.png",
                    buildStatText(String.valueOf(lethality), "Lethality", false)
            ));
        }

        SoulWeaponData soulData = stack.get(ModDataComponents.SOUL_WEAPON_DATA);
        if (soulData != null) {
            advancedElements.add(iconStat(
                    "textures/gui/icons/soul.png",
                    buildStatText(String.valueOf(soulData.soulCount()), "Souls", false)
            ));
        }

        double totalReach = calculateTotalReach(stack, override, player);
        if (totalReach > 0) {
            advancedElements.add(iconStat(
                    "textures/gui/icons/attack_reach.png",
                    buildStatText(String.format(Locale.US, "%.1f", totalReach), "Attack Reach", false)
            ));
        }
    }

    private static void appendStackAttributeModifiers(
            List<Either<FormattedText, TooltipComponent>> advancedElements,
            ItemStack primary,
            ItemStack secondary,
            @Nullable CombatItem override,
            boolean isPaired
    ) {
        Set<ResourceLocation> coveredAttributes = new LinkedHashSet<>();

        String primaryTag = isPaired && !secondary.isEmpty() ? "[R]" : "";
        collectAttributeModifiersFromStack(advancedElements, primary, primaryTag, coveredAttributes);

        if (isPaired && !secondary.isEmpty()) {
            collectAttributeModifiersFromStack(advancedElements, secondary, "[L]", new LinkedHashSet<>());
        }

        if (override != null && override.attributes != null) {
            for (ScriptAttributeModifier mod : override.attributes) {
                if (mod == null || mod.attribute == null || isCoveredByCoreStats(mod.attribute)) {
                    continue;
                }
                if (coveredAttributes.contains(mod.attribute)) {
                    continue;
                }
                BuiltInRegistries.ATTRIBUTE.getHolder(mod.attribute).ifPresent(holder -> {
                    Component line = formatAttributeStatLine(holder, mod.amount, mod.operation, primaryTag);
                    if (line != null) {
                        advancedElements.add(Either.right(new StatTooltipComponent(List.of(new TooltipElement.TextElement(line)))));
                        coveredAttributes.add(mod.attribute);
                    }
                });
            }
        }
    }

    private static void collectAttributeModifiersFromStack(
            List<Either<FormattedText, TooltipComponent>> advancedElements,
            ItemStack stack,
            String handTag,
            Set<ResourceLocation> seenAttributes
    ) {
        ItemAttributeModifiers modifiers = stack.getAttributeModifiers();
        if (modifiers.modifiers().isEmpty()) {
            return;
        }

        for (ItemAttributeModifiers.Entry entry : modifiers.modifiers()) {
            Holder<Attribute> holder = entry.attribute();
            AttributeModifier modifier = entry.modifier();
            ResourceLocation attrId = holder.unwrapKey().map(k -> k.location()).orElse(null);
            if (attrId == null || isCoveredByCoreStats(attrId) || Math.abs(modifier.amount()) < 1e-6) {
                continue;
            }
            seenAttributes.add(attrId);
            Component line = formatAttributeStatLine(holder, modifier.amount(), modifier.operation(), handTag);
            if (line != null) {
                advancedElements.add(Either.right(new StatTooltipComponent(List.of(new TooltipElement.TextElement(line)))));
            }
        }
    }

    @Nullable
    private static Component formatAttributeStatLine(
            Holder<Attribute> holder,
            double amount,
            AttributeModifier.Operation operation,
            String handTag
    ) {
        if (Math.abs(amount) < 1e-6) {
            return null;
        }
        String name = Component.translatable(holder.value().getDescriptionId()).getString();
        String prefix = amount >= 0 ? "+" : "";
        String valueStr = switch (operation) {
            case ADD_VALUE -> prefix + formatCompactNumber(amount);
            case ADD_MULTIPLIED_BASE, ADD_MULTIPLIED_TOTAL -> prefix + formatCompactNumber(amount * 100.0) + "%";
        };
        String suffix = handTag != null && !handTag.isEmpty() ? " " + handTag : "";
        return buildStatText(valueStr, name + suffix, false);
    }

    private static void applyArtifactTooltip(RenderTooltipEvent.GatherComponents event, ItemStack stack) {
        ArtifactDefinition artifact = ArtifactHelper.resolveArtifact(stack);
        if (artifact == null) {
            return;
        }
        var tooltipElements = event.getTooltipElements();
        if (!tooltipElements.isEmpty()) {
            tooltipElements.remove(0);
        }

        String category = (artifact.tooltipData != null && artifact.tooltipData.tooltipItemCategory != null && !artifact.tooltipData.tooltipItemCategory.isBlank())
                ? artifact.tooltipData.tooltipItemCategory
                : "Artifact";
        tooltipElements.add(0, Either.right(new WeaponHeaderTooltipComponent(stack, stack.getHoverName(), category)));

        int desiredIndex = ModList.get().isLoaded(LEGENDARY_TOOLTIPS_MODID) ? 3 : 1;
        int insertionIndex = Math.min(desiredIndex, tooltipElements.size());
        List<TooltipEntry> resolvedAbilities = AbilityHelper.resolveArtifactTooltipAbilities(artifact);
        appendTooltipBody(tooltipElements, insertionIndex, artifact.tooltipData, resolvedAbilities);
    }

    private static void appendItemDescriptionAndAbilities(
            List<Either<FormattedText, TooltipComponent>> elements,
            int insertionIndex,
            @Nullable CombatItem override
    ) {
        if (override == null) {
            return;
        }
        List<TooltipEntry> resolvedTooltipAbilities = AbilityHelper.resolveItemTooltipAbilities(override);
        appendTooltipBody(elements, insertionIndex, override.tooltipData, resolvedTooltipAbilities);
    }

    private static void appendTooltipBody(
            List<Either<FormattedText, TooltipComponent>> elements,
            int insertionIndex,
            @Nullable TooltipData tooltipData,
            List<TooltipEntry> resolvedTooltipAbilities
    ) {
        if (tooltipData == null && resolvedTooltipAbilities.isEmpty()) {
            return;
        }

        if (tooltipData != null && tooltipData.tooltipItemDescription != null) {
            elements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(Component.empty())));
            for (String line : tooltipData.tooltipItemDescription.split("\n")) {
                elements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(
                        Component.literal(line.replace('&', '§'))
                                .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))
                )));
            }
        }

        if (!resolvedTooltipAbilities.isEmpty()) {
            elements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(Component.empty())));
            for (TooltipEntry entry : resolvedTooltipAbilities) {
                if (entry.icon != null && !entry.icon.isBlank()) {
                    elements.add(insertionIndex++, Either.right(new AbilityTooltipComponent(
                            entry.icon,
                            entry.title,
                            entry.description
                    )));
                    continue;
                }
                if (entry.title != null) {
                    for (String line : entry.title.split("\n")) {
                        elements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(
                                Component.literal(line.replace('&', '§'))
                                        .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT))
                        )));
                    }
                }
                if (entry.description != null) {
                    for (String line : entry.description.split("\n")) {
                        elements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(
                                Component.literal(line.replace('&', '§'))
                                        .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))
                        )));
                    }
                }
            }
        }

        if (tooltipData != null && tooltipData.tooltipItemLore != null) {
            elements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(Component.empty())));
            for (String line : tooltipData.tooltipItemLore.split("\n")) {
                Component loreComponent = Component.literal(line.replace('&', '§'))
                        .withStyle(style -> style.withColor(ChatFormatting.DARK_PURPLE)
                                .withItalic(true)
                                .withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
                elements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(loreComponent)));
            }
        }
    }

    private static void applyRuneTooltip(RenderTooltipEvent.GatherComponents event, ItemStack stack) {
        var tooltipElements = event.getTooltipElements();
        RuneData runeData = stack.get(ModDataComponents.RUNE_DATA.get());
        RuneDefinition def = runeData != null ? RuneDefinitionLoader.INSTANCE.getRune(runeData.runeId()) : null;

        ResourceLocation decoratorTexture = null;
        if (def != null && def.runeTooltipNameDecorator() != null) {
            decoratorTexture = DynamicTextureManager.resolveOrRegister("rune_flourish_" + def.id().getPath(), def.runeTooltipNameDecorator());
        }

        if (!tooltipElements.isEmpty()) {
            tooltipElements.remove(0);
        }

        int insertionIndex = 0;
        if (def != null && def.tooltipAbilities() != null && !def.tooltipAbilities().isEmpty()) {
            tooltipElements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(Component.empty())));
            for (TooltipEntry entry : def.tooltipAbilities()) {
                if (entry.title != null) {
                    for (String line : entry.title.split("\n")) {
                        tooltipElements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(
                                Component.literal(line.replace('&', '§'))
                                        .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT))
                        )));
                    }
                }
                if (entry.description != null) {
                    for (String line : entry.description.split("\n")) {
                        tooltipElements.add(insertionIndex++, Either.right(new CustomTextTooltipComponent(
                                Component.literal(line.replace('&', '§'))
                                        .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))
                        )));
                    }
                }
            }
            tooltipElements.add(insertionIndex, Either.right(new CustomTextTooltipComponent(Component.empty())));
        }

        Font font = Minecraft.getInstance().font;
        int maxTooltipWidth = 0;
        if (font != null) {
            for (Either<FormattedText, TooltipComponent> element : tooltipElements) {
                if (element.left().isPresent()) {
                    maxTooltipWidth = Math.max(maxTooltipWidth, font.width(element.left().get()));
                } else if (element.right().isPresent() && element.right().get() instanceof CustomTextTooltipComponent customText) {
                    if (customText.text() != null) {
                        maxTooltipWidth = Math.max(maxTooltipWidth, font.width(customText.text()) + 8);
                    }
                }
            }
        }

        int color = def != null ? def.colorModifier() : 0xFFFFFFFF;
        tooltipElements.add(0, Either.right(new RuneHeaderTooltipComponent(stack.getHoverName(), decoratorTexture, color, maxTooltipWidth)));
    }

    private static boolean isCoveredByCoreStats(ResourceLocation attrId) {
        return attrId.equals(ModAttributes.CRITICAL_MULTIPLIER.getId())
                || attrId.equals(ModAttributes.ARMOR_PENETRATION.getId())
                || attrId.equals(ModAttributes.LETHALITY.getId())
                || attrId.equals(ModAttributes.ATTACK_REACH.getId())
                || attrId.equals(Attributes.ATTACK_DAMAGE.getKey().location())
                || attrId.equals(Attributes.ATTACK_SPEED.getKey().location());
    }

    private static double calculateTotalReach(ItemStack stack, @Nullable CombatItem override, @Nullable Player player) {
        double baseReach = player != null ? player.getAttributeValue(ModAttributes.ATTACK_REACH) : 0.0;
        float weaponReach = 0.0f;

        if (override != null && override.hitboxData != null) {
            Vector3f trailEnd = override.hitboxData.getTrailEnd();
            if (trailEnd != null) {
                float multiplier = override.hitboxData.rangeMultiplier != null ? override.hitboxData.rangeMultiplier : 1.0f;
                weaponReach = trailEnd.y * multiplier;
            }
        }

        if (weaponReach == 0.0f) {
            var analysis = WeaponAnalyzerCache.getAnalysis(stack);
            float baseLen = analysis.modelLength * analysis.modelScale;
            weaponReach = baseLen * analysis.bladeEndRatio;
            if (override != null && override.hitboxData != null && override.hitboxData.rangeMultiplier != null) {
                weaponReach *= override.hitboxData.rangeMultiplier;
            }
            if (override != null && override.scale != null) {
                if (override.scale.size() >= 3) {
                    weaponReach *= (override.scale.get(1) / (analysis.modelBounds[1] * analysis.modelScale));
                } else if (override.scale.size() == 1) {
                    weaponReach *= (override.scale.get(0) / baseLen);
                }
            }
        }

        return baseReach + weaponReach;
    }

    private static String resolveCategoryLabel(@Nullable CombatItem override) {
        if (override == null) {
            return "";
        }
        if (override.tooltipData != null && override.tooltipData.tooltipItemCategory != null) {
            return override.tooltipData.tooltipItemCategory;
        }
        if (override.weaponStyle == null || override.weaponStyle.isBlank()) {
            return "";
        }
        String[] words = override.weaponStyle.trim().split("[_\\s]+");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) {
                sb.append(word.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }

    private static Either<FormattedText, TooltipComponent> iconStat(String iconPath, Component text) {
        List<TooltipElement> elements = new ArrayList<>(2);
        elements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", iconPath), 9, 9));
        elements.add(new TooltipElement.TextElement(text));
        return Either.right(new StatTooltipComponent(elements));
    }

    private static Component buildHandNameLine(String handTag, ItemStack weapon) {
        return Component.literal(handTag + " ")
                .withStyle(style -> style.withColor(ChatFormatting.GOLD).withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT))
                .append(weapon.getHoverName().copy().withStyle(style ->
                        style.withColor(ChatFormatting.GRAY).withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT)));
    }

    private static Component buildEnchantHeader(String handTag, String label) {
        return Component.literal(handTag + " ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal(label + ":").withStyle(ChatFormatting.GRAY));
    }

    private static boolean isEnchantmentLine(Component component) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            if (translatable.getKey().startsWith("enchantment.")) {
                return true;
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (isEnchantmentLine(sibling)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsVanillaAttributeKey(Component component) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            if (key.startsWith("item.modifiers.")
                    || key.startsWith("attribute.name.")
                    || key.startsWith("attribute.modifier.")
                    || key.startsWith("neoforge.modifier.")
                    || key.startsWith("neoforge.value.")
                    || key.startsWith("itemGroup.")) {
                return true;
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (containsVanillaAttributeKey(sibling)) {
                return true;
            }
        }
        return false;
    }

    private static Component buildStatText(String value, String name, boolean isYellow) {
        int valColor = isYellow ? 0xFFFF55 : 0xFFFFFF;
        MutableComponent valComp = Component.literal(" " + value)
                .withStyle(style -> style.withColor(valColor).withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT));
        MutableComponent nameComp = Component.literal(" " + name)
                .withStyle(style -> style.withColor(0xAAAAAA).withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
        return valComp.append(nameComp);
    }

    private static String formatDualStatValue(float rightVal, float leftVal, boolean isPaired) {
        String rightStr = String.format(Locale.US, "%.1f", rightVal);
        if (!isPaired || leftVal <= 0.0f || Math.abs(rightVal - leftVal) <= 0.05f) {
            return rightStr;
        }
        String leftStr = String.format(Locale.US, "%.1f", leftVal);
        return rightStr + " [R] / " + leftStr + " [L]";
    }

    private static String formatCompactNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 1e-4) {
            return String.format(Locale.US, "%.0f", value);
        }
        return String.format(Locale.US, "%.1f", value);
    }
}
