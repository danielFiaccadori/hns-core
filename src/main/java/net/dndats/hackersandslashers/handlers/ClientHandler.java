package net.dndats.hackersandslashers.handlers;

import net.dndats.api.animations.HnSPlayerActionController;
import net.dndats.api.animations.HnSPlayerDefenseController;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.ParryHitManager;
import net.dndats.hackersandslashers.client.effects.SpeedLineRenderer;
import net.dndats.hackersandslashers.client.effects.vfx.PlayerVfxManager;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.client.utils.DynamicTextureManager;
import net.dndats.hackersandslashers.client.utils.PlayerPreviewTracker;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.viewport.CrosshairClientManager;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.common.data.RuneData;
import net.dndats.hackersandslashers.common.data.SoulWeaponData;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataComponents;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.ScriptAttributeModifier;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.TooltipAbility;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.EnvelopmentManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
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
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.OverlayHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.mojang.datafixers.util.Either;
import com.mojang.math.Axis;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientHandler {

    @SubscribeEvent
    public static void handleAttackInput(InputEvent.MouseButton.Pre event) {
        try {
            ComboManager.handleInput(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @SubscribeEvent
    public static void onScreenOpen(ScreenEvent.Opening event) {
        if (event.getNewScreen() != null) {
            ComboManager.cancelCharge(ClientUtils.getClientPlayer());
        }
    }

    @SubscribeEvent
    public static void onScreenMouseClicked(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() == 0) {
            if (PlayerPreviewTracker.handleScreenClick(event.getScreen(), event.getMouseX(), event.getMouseY())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        Player player = Minecraft.getInstance().player;

        if (player != null && (ItemHelper.isMeleeWeapon(stack) || ItemHelper.isRangedWeapon(stack) || stack.getItem() instanceof ArmorItem)) {
            var tooltipElements = event.getTooltipElements();

            // Remove the vanilla item name (first element is always Either.left(Component))
            if (!tooltipElements.isEmpty()) {
                tooltipElements.remove(0);
            }

            CombatItem override = ItemHelper.resolveScriptStats(stack);
            String category = "";
            if (override != null) {
                if (override.tooltipData != null && override.tooltipData.tooltipItemCategory != null) {
                    category = override.tooltipData.tooltipItemCategory;
                } else if (override.weaponStyle != null && !override.weaponStyle.isBlank()) {
                    String[] words = override.weaponStyle.trim().split("[_\\s]+");
                    StringBuilder sb = new StringBuilder();
                    for (String word : words) {
                        if (!word.isEmpty()) {
                            if (!sb.isEmpty()) sb.append(" ");
                            sb.append(Character.toUpperCase(word.charAt(0)));
                            if (word.length() > 1) {
                                sb.append(word.substring(1).toLowerCase(Locale.ROOT));
                            }
                        }
                    }
                    category = sb.toString();
                }
            }

            // Insert the weapon header (baked model + name) at position 0
            Component itemName = stack.getHoverName();
            tooltipElements.add(0, Either.right(new WeaponHeaderTooltipComponent(stack, itemName, category)));

            int desiredIndex;
            if (ModList.get().isLoaded("legendarytooltips")) {
                desiredIndex = 3;
            } else {
                desiredIndex = 1;
            }
            int insertionIndex = Math.min(desiredIndex, tooltipElements.size());

            if (ItemHelper.isMeleeWeapon(stack)) {
                WeaponHandedness handedness = ItemHelper.getHandedness(stack);
                event.getTooltipElements().add(insertionIndex, Either.right(new HandednessTooltipComponent(handedness)));
                insertionIndex++;
            }

            if (stack.getItem() instanceof ArmorItem armorItem) {
                WeightStats weightStats = StealthHelper.getArmorWeight(armorItem, player);
                List<TooltipElement> armorElements = new ArrayList<>();
                armorElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/armor_weight.png"), 9, 9));
                armorElements.add(new TooltipElement.TextElement(buildStatText(weightStats.getArmorWeight().getDescription(), "Armor Weight", false)));
                event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(armorElements)));
                insertionIndex++;
            } else {
                float attackDamage = ItemHelper.getBaseAttackDamage(stack, player);
                if (attackDamage > 0) {
                    List<TooltipElement> dmgElements = new ArrayList<>();
                    dmgElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/attack_damage.png"), 9, 9));
                    dmgElements.add(new TooltipElement.TextElement(buildStatText(String.format(Locale.US, "%.1f", attackDamage), "Attack Damage", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(dmgElements)));
                    insertionIndex++;
                }

                float attackSpeed = ItemHelper.getAttackSpeed(stack, player);
                if (attackSpeed > 0) {
                    List<TooltipElement> speedElements = new ArrayList<>();
                    speedElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/attack_speed.png"), 9, 9));
                    speedElements.add(new TooltipElement.TextElement(buildStatText(String.format(Locale.US, "%.1f", attackSpeed), "Attack Speed", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(speedElements)));
                    insertionIndex++;
                }
                
                boolean isShiftDown = Screen.hasShiftDown();
                int hiddenStatsCount = 0;
                
                List<Either<FormattedText, TooltipComponent>> advancedElements = new ArrayList<>();

                CriticalStats criticalStats = DamageManager.calculateCriticalStats(stack, player);
                float critMultiplier = criticalStats.getFinalRounded();
                if (critMultiplier > 1) {
                    List<TooltipElement> critElements = new ArrayList<>();
                    critElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/crit.png"), 9, 9));
                    boolean isEnchanted = criticalStats.enchantmentBonus > 1;
                    critElements.add(new TooltipElement.TextElement(buildStatText(critMultiplier + "x", "Critical Multiplier", isEnchanted)));
                    advancedElements.add(Either.right(new StatTooltipComponent(critElements)));
                    hiddenStatsCount++;
                }

                PiercingStats piercingStats = DamageManager.calculatePiercingStats(stack, player);
                float armorPenetration = piercingStats.getFinalArmorPenetrationRounded();
                float lethality = piercingStats.getFinalLethalityRounded();

                if (armorPenetration > 0) {
                    List<TooltipElement> penElements = new ArrayList<>();
                    penElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/pen.png"), 9, 9));
                    penElements.add(new TooltipElement.TextElement(buildStatText(armorPenetration + "%", "Armor Penetration", false)));
                    advancedElements.add(Either.right(new StatTooltipComponent(penElements)));
                    hiddenStatsCount++;
                }

                if (lethality > 0) {
                    List<TooltipElement> letElements = new ArrayList<>();
                    letElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/pen.png"), 9, 9));
                    letElements.add(new TooltipElement.TextElement(buildStatText(String.valueOf(lethality), "Lethality", false)));
                    advancedElements.add(Either.right(new StatTooltipComponent(letElements)));
                    hiddenStatsCount++;
                }

                SoulWeaponData soulData = stack.get(ModDataComponents.SOUL_WEAPON_DATA);
                if (soulData != null) {
                    List<TooltipElement> soulElements = new ArrayList<>();
                    soulElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/soul.png"), 9, 9));
                    soulElements.add(new TooltipElement.TextElement(buildStatText(String.valueOf(soulData.soulCount()), "Souls", false)));
                    advancedElements.add(Either.right(new StatTooltipComponent(soulElements)));
                    hiddenStatsCount++;
                }
                
                // Add Attack Reach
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
                    if (override != null && override.scale_override != null) {
                        if (override.scale_override.size() >= 3) {
                            weaponReach *= (override.scale_override.get(1) / (analysis.modelBounds[1] * analysis.modelScale));
                        } else if (override.scale_override.size() == 1) {
                            weaponReach *= (override.scale_override.get(0) / baseLen);
                        }
                    }
                }

                double totalReach = baseReach + weaponReach;
                if (totalReach > 0) {
                    List<TooltipElement> reachElements = new ArrayList<>();
                    reachElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/attack_reach.png"), 9, 9));
                    reachElements.add(new TooltipElement.TextElement(buildStatText(String.format(Locale.US, "%.1f", totalReach), "Attack Reach", false)));
                    advancedElements.add(Either.right(new StatTooltipComponent(reachElements)));
                    hiddenStatsCount++;
                }

                if (override != null && override.attributes != null) {
                    for (ScriptAttributeModifier mod : override.attributes) {
                        if (mod.attribute.equals(ModAttributes.CRITICAL_MULTIPLIER.getId())
                                || mod.attribute.equals(ModAttributes.ARMOR_PENETRATION.getId())
                                || mod.attribute.equals(ModAttributes.LETHALITY.getId())
                                || mod.attribute.equals(ModAttributes.ATTACK_REACH.getId())
                                || mod.attribute.equals(Attributes.ATTACK_DAMAGE.getKey().location())
                                || mod.attribute.equals(Attributes.ATTACK_SPEED.getKey().location())) {
                            continue;
                        }
                        var holderOpt = BuiltInRegistries.ATTRIBUTE.getHolder(mod.attribute);
                        if (holderOpt.isPresent()) {
                            String name = Component.translatable(holderOpt.get().value().getDescriptionId()).getString();
                            String prefix = mod.amount >= 0 ? "+" : "";
                            String valueStr = prefix + (mod.operation == AttributeModifier.Operation.ADD_VALUE ? String.format(Locale.US, "%.1f", mod.amount) : String.format(Locale.US, "%.1f%%", mod.amount * 100));
                            List<TooltipElement> customElements = new ArrayList<>();
                            customElements.add(new TooltipElement.ImageElement(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/pen.png"), 9, 9));
                            customElements.add(new TooltipElement.TextElement(buildStatText(valueStr, name, false)));
                            advancedElements.add(Either.right(new StatTooltipComponent(customElements)));
                            hiddenStatsCount++;
                        }
                    }
                }
                
                if (hiddenStatsCount > 0) {
                    if (isShiftDown) {
                        event.getTooltipElements().addAll(insertionIndex, advancedElements);
                        insertionIndex += advancedElements.size();
                    } else {
                        Component shiftComp = Component.literal(" +" + hiddenStatsCount + " Modifiers (Hold SHIFT)")
                            .withStyle(style -> style.withColor(ChatFormatting.DARK_GRAY).withItalic(true).withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
                        event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(shiftComp)));
                        insertionIndex++;
                    }
                }
            }

            if (override != null && override.tooltipData != null) {
                boolean addedSpacing = false;

                if (override.tooltipData.tooltipItemDescription != null) {
                    event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(Component.empty())));
                    insertionIndex++;
                    addedSpacing = true;

                    for (String line : override.tooltipData.tooltipItemDescription.split("\n")) {
                        event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(
                                Component.literal(line.replace('&', '§'))
                                        .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))
                        )));
                        insertionIndex++;
                    }
                }

                if (override.tooltipData.tooltipItemAbilities != null && !override.tooltipData.tooltipItemAbilities.isEmpty()) {
                    if (!addedSpacing) {
                        event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(Component.empty())));
                        insertionIndex++;
                    } else {
                        event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(Component.empty())));
                        insertionIndex++;
                    }

                    for (TooltipAbility ability : override.tooltipData.tooltipItemAbilities) {
                        if (ability.icon != null && !ability.icon.isBlank()) {
                            event.getTooltipElements().add(insertionIndex, Either.right(new AbilityTooltipComponent(
                                    ability.icon,
                                    ability.abilityTitle,
                                    ability.abilityDescription
                            )));
                            insertionIndex++;
                        } else {
                            if (ability.abilityTitle != null) {
                                for (String line : ability.abilityTitle.split("\n")) {
                                    event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(
                                            Component.literal(line.replace('&', '§'))
                                                    .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT))
                                    )));
                                    insertionIndex++;
                                }
                            }
                            if (ability.abilityDescription != null) {
                                for (String line : ability.abilityDescription.split("\n")) {
                                    event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(
                                            Component.literal(line.replace('&', '§'))
                                                    .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))
                                    )));
                                    insertionIndex++;
                                }
                            }
                        }
                    }
                }

                if (override.tooltipData.tooltipItemLore != null) {
                    event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(Component.empty())));
                    insertionIndex++;
                    for (String line : override.tooltipData.tooltipItemLore.split("\n")) {
                        Component loreComponent = Component.literal(line.replace('&', '§'))
                                .withStyle(style -> style.withColor(ChatFormatting.DARK_PURPLE)
                                        .withItalic(true)
                                        .withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
                        event.getTooltipElements().add(insertionIndex, Either.right(new CustomTextTooltipComponent(loreComponent)));
                        insertionIndex++;
                    }
                }
            }
        } else if (stack.getItem() instanceof RuneItem runeItem) {
            var tooltipElements = event.getTooltipElements();

            RuneData runeData = stack.get(ModDataComponents.RUNE_DATA.get());
            RuneDefinition def = runeData != null ? RuneDefinitionLoader.INSTANCE.getRune(runeData.runeId()) : null;

            Component itemName = stack.getHoverName();
            ResourceLocation decoratorTexture = null;
            if (def != null && def.runeTooltipNameDecorator() != null) {
                decoratorTexture = DynamicTextureManager.resolveOrRegister("rune_flourish_" + def.id().getPath(), def.runeTooltipNameDecorator());
            }

            if (!tooltipElements.isEmpty()) {
                tooltipElements.remove(0);
            }

            int insertionIndex = 0;

            if (def != null && def.tooltipAbilities() != null && !def.tooltipAbilities().isEmpty()) {
                tooltipElements.add(insertionIndex, Either.right(new CustomTextTooltipComponent(Component.empty())));
                insertionIndex++;

                for (TooltipAbility ability : def.tooltipAbilities()) {
                    if (ability.abilityTitle != null) {
                        for (String line : ability.abilityTitle.split("\n")) {
                            tooltipElements.add(insertionIndex, Either.right(new CustomTextTooltipComponent(
                                    Component.literal(line.replace('&', '§'))
                                            .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT))
                            )));
                            insertionIndex++;
                        }
                    }
                    if (ability.abilityDescription != null) {
                        for (String line : ability.abilityDescription.split("\n")) {
                            tooltipElements.add(insertionIndex, Either.right(new CustomTextTooltipComponent(
                                    Component.literal(line.replace('&', '§'))
                                            .withStyle(style -> style.withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))
                            )));
                            insertionIndex++;
                        }
                    }
                }

                tooltipElements.add(insertionIndex, Either.right(new CustomTextTooltipComponent(Component.empty())));
                insertionIndex++;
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
            tooltipElements.add(0, Either.right(new RuneHeaderTooltipComponent(itemName, decoratorTexture, color, maxTooltipWidth)));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Player player = event.getEntity();

        if (player != null && (ItemHelper.isMeleeWeapon(stack) || ItemHelper.isRangedWeapon(stack) || stack.getItem() instanceof ArmorItem)) {
            event.getToolTip().removeIf(component -> containsVanillaAttributeKey(component));
        }
    }

    /**
     * Recursively checks a Component and all its siblings for TranslatableContents
     * with keys matching vanilla attribute tooltip patterns.
     */
    private static boolean containsVanillaAttributeKey(Component component) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            if (key.startsWith("item.modifiers.") || key.startsWith("attribute.name.") || key.startsWith("attribute.modifier.") || key.startsWith("itemGroup.")) {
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
        int valColor = isYellow ? 0xFFFF55 : 0xFFFFFF; // Yellow if enchanted, white otherwise
        MutableComponent valComp = Component.literal(" " + value)
                .withStyle(style -> style.withColor(valColor).withFont(ClientStatTooltipComponent.PIXELOID_BOLD_FONT));
        MutableComponent nameComp = Component.literal(" " + name)
                .withStyle(style -> style.withColor(0xAAAAAA).withFont(ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
        return valComp.append(nameComp);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
        SpeedLineRenderer.render(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        StealthClientManager.updateAnimation();
        Overlay.renderStealthOMeter(event);
        Overlay.renderCooldownOverlay(event);
        Overlay.renderEnergyOverlay(event);
        Overlay.renderCombatHud(event);
        CameraEffects.renderDamageVignette(event);
    }

    @SubscribeEvent
    public static void cancelCrosshairRender(RenderGuiLayerEvent.Pre event) {
        if (event.getName() != VanillaGuiLayers.CROSSHAIR) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        if (CrosshairClientManager.shouldRender(mc.player) && mc.options.getCameraType().isFirstPerson()) {
            event.setCanceled(true);
            return;
        }

        if (!ServerConfig.ENABLE_STEALTH_SYSTEM.get()) return;
        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.DISABLED) return;

        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.CROSSHAIR) {
            if (mc.player.isCrouching() && mc.options.getCameraType().isFirstPerson()) {
                event.setCanceled(true);
            }
        }
    }


    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        CameraEffects.tick();
        SpeedLineRenderer.tick();
        ComboManager.handleComboReset(event);
        EnergyManager.updateStaggerTimer();
        ParryHitManager.tick();
        EnvelopmentManager.tickClient();
        PlayerVfxManager.tick();
    }

    private static boolean wasOnGround = true;
    private static double lastYMotion = 0;

    @SubscribeEvent
    public static void checkLanding(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (!wasOnGround && player.onGround()) {
            if (lastYMotion < -0.3) {
                spawnLandingParticles(player);
            }
        }
        
        wasOnGround = player.onGround();
        lastYMotion = player.getDeltaMovement().y;
    }

    private static void spawnLandingParticles(LocalPlayer player) {
        int count = 12 + player.getRandom().nextInt(5); // 12 to 16 particles
        double radius = 0.5;
        
        for (int i = 0; i < count; i++) {
            // Randomize angle completely for a natural clumpy distribution
            double angle = player.getRandom().nextDouble() * 2 * Math.PI;
            
            double offsetX = Math.cos(angle) * radius;
            double offsetZ = Math.sin(angle) * radius;
            
            // Reduced speed significantly so it travels max 1.5 blocks
            double speed = 0.005; 
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            double vy = 0.02 + player.getRandom().nextDouble() * 0.03;
            
            player.level().addParticle(
                ModParticles.ACTION_SMOKE.get(),
                player.getX() + offsetX, player.getY(), player.getZ() + offsetZ,
                vx, vy, vz
            );
        }
    }

    @SubscribeEvent
    public static void enforceSprintCancellation(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        
        if (PlayerHelper.isMounted(player)) {
            boolean sprintKeyDown = Minecraft.getInstance().options.keySprint.isDown();
            if (sprintKeyDown && player.input.forwardImpulse > 0) {
                player.setSprinting(true);
            } else {
                player.setSprinting(false);
            }
        }

        if (player.isSprinting()) {
            boolean shouldCancelSprint = false;

            if (player.isUsingItem()) {
                shouldCancelSprint = true;
            } else {
                var actionLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ACTION_LAYER);
                var defenseLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.DEFENSE_LAYER);

                if (actionLayer instanceof HnSPlayerActionController actCtrl) {
                    if (actCtrl.isActive() && actCtrl.currentAnim != null) {
                        String animPath = actCtrl.currentAnim.getPath();
                        if (!animPath.equals("idle") && !animPath.contains("dash") && !animPath.contains("roll")) {
                            shouldCancelSprint = true;
                        }
                    }
                }
                if (defenseLayer instanceof HnSPlayerDefenseController defCtrl) {
                    if (defCtrl.isActive() && defCtrl.currentAnim != null && !defCtrl.currentAnim.getPath().equals("idle")) {
                        shouldCancelSprint = true;
                    }
                }
            }

            if (shouldCancelSprint) {
                player.setSprinting(false);
            }
        }
    }

    // ─── Hit Stop: Timer Tick ──────────────────────────────────────────────────

    /**
     * Decrementa o timer do Hit Stop a cada tick do client.
     * Usa ClientTickEvent.Pre para garantir que o estado é atualizado ANTES
     * de qualquer lógica de animação/render no mesmo frame.
     */
    @SubscribeEvent
    public static void onHitStopTick(ClientTickEvent.Pre event) {
        HitStopManager.tick();
    }

    // ─── Hit Stop: Freeze da Vítima ───────────────────────────────────────────

    /**
     * Intercepta o render de LivingEntities para congelar a pose do modelo
     * da vítima durante o hit stop.
     *
     * IMPORTANTE: NÃO cancela o evento (setCanceled) — isso faria o mob sumir
     * e impediria o DamageFlashLayer de ser renderizado. Em vez disso,
     * sobrescrevemos a WalkAnimationState com o snapshot capturado no trigger,
     * fazendo o modelo virar uma "estátua" com a pose do impacto.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (!HitStopManager.isActive()) return;

        LivingEntity entity = event.getEntity();
        if (entity == null || entity != HitStopManager.getFrozenTarget()) return;

        // 1. Congela a interpolação de movimento físico!
        // Impede que o mob deslize para trás com o knockback durante o Hit Stop
        entity.xo = entity.getX();
        entity.yo = entity.getY();
        entity.zo = entity.getZ();

        // 2. Congela a interpolação de rotação (cabeça, corpo e visão)
        entity.yBodyRotO = entity.yBodyRot;
        entity.yHeadRotO = entity.yHeadRot;
        entity.xRotO = entity.getXRot();
        entity.yRotO = entity.getYRot();

        // 3. Trava a animação de andar das pernas e braços
        entity.walkAnimation.setSpeed(0.0f);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRenderPlayerGrapple(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof LocalPlayer player) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null && state.grappledEntity != null && state.grappledEntity.isAlive()) {
                float partialTick = event.getPartialTick();
                double renderX = Mth.lerp(partialTick, player.xo, player.getX());
                double renderY = Mth.lerp(partialTick, player.yo, player.getY());
                double renderZ = Mth.lerp(partialTick, player.zo, player.getZ());

                Vec3 idealPos = ClientMovementHelper.getInterpolatedGrapplePos(state.grappledEntity, state.grappleLocalOffset, partialTick);
                double dx = idealPos.x - renderX;
                double dy = idealPos.y - renderY;
                double dz = idealPos.z - renderZ;

                event.getPoseStack().translate(dx, dy, dz);

                if (state.attachedBonePath != null) {
                    float roll = state.targetBoneRoll;
                    float pitch = state.targetBonePitch;
                    if (Math.abs(roll) > 0.1f || Math.abs(pitch) > 0.1f) {
                        // Tilted around the waist/center of the player (approx 1.0 block high)
                        event.getPoseStack().translate(0.0, 1.0, 0.0);
                        
                        // Minecraft's entity model renders Pitch inverted (positive = down), so we negate it for the visual model
                        event.getPoseStack().mulPose(Axis.XP.rotationDegrees(-pitch));
                        event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(roll));
                        
                        event.getPoseStack().translate(0.0, -1.0, 0.0);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void renderCameraEffects(ViewportEvent.ComputeCameraAngles event) {
        CameraEffects.applyCameraEffects(event);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        CameraEffects.applyFovEffects(event);
    }

    /**
     * Intercepts post-tick processing on client-side player entities to maintain
     * deterministic body axis alignment during attacks and manage flinch/stagger cancellations.
     *
     * @param event The entity post-tick event.
     */
    @SubscribeEvent
    public static void onEntityTickClient(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof AbstractClientPlayer player) {
            if (CombatHelper.isAttacking(player)) {
                PlayerHelper.alignPlayerAxis(player);
            }

            if (player instanceof LocalPlayer localPlayer) {
                if (localPlayer.hasEffect(ModMobEffects.STAGGER) || localPlayer.hasEffect(ModMobEffects.FLINCH)) {
                    var state = ComboManager.getState(localPlayer);
                    if (state.isPowerAttackCharging || state.currentMoveId != null || state.pressStartTick != -1) {
                        Animator.cancelAnimation(localPlayer, PlayerAnimator.ACTION_LAYER);
                        Animator.cancelAnimation(localPlayer, PlayerAnimator.ATTACK_LAYER);
                        BladeTracker.forceStopAttack();
                        state.resetCharge();
                        state.currentMoveId = null;
                        state.attackSlowdownTicks = 0;
                    }
                }
            }
        }
    }

}
