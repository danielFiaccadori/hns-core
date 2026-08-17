package net.dndats.hackersandslashers.handlers;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.config.ServerConfig;


import com.mojang.datafixers.util.Either;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.HackersAndSlashersClient;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.SpeedLineRenderer;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.viewport.Overlay;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.config.StealthoMeterStyle;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.impl.tooltips.HandednessTooltipComponent;
import net.dndats.hackersandslashers.impl.tooltips.StatTooltipComponent;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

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

            net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride override = ItemHelper.resolvePresetStats(stack);
            String category = "";
            if (override != null) {
                if (override.tooltipData != null && override.tooltipData.tooltipItemCategory != null) {
                    category = override.tooltipData.tooltipItemCategory;
                } else if (override.weaponStyle != null) {
                    String styleName = override.weaponStyle.name();
                    category = styleName.substring(0, 1).toUpperCase() + styleName.substring(1).toLowerCase();
                }
            }

            // Insert the weapon header (baked model + name) at position 0
            net.minecraft.network.chat.Component itemName = stack.getHoverName();
            tooltipElements.add(0, Either.right(new net.dndats.hackersandslashers.impl.tooltips.WeaponHeaderTooltipComponent(stack, itemName, category)));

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
                net.dndats.hackersandslashers.impl.manager.stats.WeightStats weightStats = net.dndats.hackersandslashers.utils.helper.StealthHelper.getArmorWeight(armorItem, player);
                java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> armorElements = new java.util.ArrayList<>();
                armorElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/armor_weight.png"), 9, 9));
                armorElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(weightStats.getArmorWeight().getDescription(), "Armor Weight", false)));
                event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(armorElements)));
                insertionIndex++;
            } else {
                float attackDamage = ItemHelper.getBaseAttackDamage(stack, player);
                if (attackDamage > 0) {
                    java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> dmgElements = new java.util.ArrayList<>();
                    dmgElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/attack_damage.png"), 9, 9));
                    dmgElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(String.format(java.util.Locale.US, "%.1f", attackDamage), "Attack Damage", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(dmgElements)));
                    insertionIndex++;
                }

                float attackSpeed = ItemHelper.getAttackSpeed(stack, player);
                if (attackSpeed > 0) {
                    java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> speedElements = new java.util.ArrayList<>();
                    speedElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/attack_speed.png"), 9, 9));
                    speedElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(String.format(java.util.Locale.US, "%.1f", attackSpeed), "Attack Speed", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(speedElements)));
                    insertionIndex++;
                }

                net.dndats.hackersandslashers.impl.manager.stats.CriticalStats criticalStats = net.dndats.hackersandslashers.impl.manager.DamageManager.calculateCriticalStats(stack, player);
                float critMultiplier = criticalStats.getFinalRounded();
                if (critMultiplier > 1) {
                    java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> critElements = new java.util.ArrayList<>();
                    critElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/crit.png"), 9, 9));
                    boolean isEnchanted = criticalStats.enchantmentBonus > 1;
                    critElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(critMultiplier + "x", "Critical Multiplier", isEnchanted)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(critElements)));
                    insertionIndex++;
                }

                net.dndats.hackersandslashers.impl.manager.stats.PiercingStats piercingStats = net.dndats.hackersandslashers.impl.manager.DamageManager.calculatePiercingStats(stack, player);
                float armorPenetration = piercingStats.getFinalArmorPenetrationRounded();
                float lethality = piercingStats.getFinalLethalityRounded();

                if (armorPenetration > 0) {
                    java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> penElements = new java.util.ArrayList<>();
                    penElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/pen.png"), 9, 9));
                    penElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(armorPenetration + "%", "Armor Penetration", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(penElements)));
                    insertionIndex++;
                }

                if (lethality > 0) {
                    java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> letElements = new java.util.ArrayList<>();
                    letElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/pen.png"), 9, 9));
                    letElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(String.valueOf(lethality), "Lethality", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(letElements)));
                    insertionIndex++;
                }

                net.dndats.hackersandslashers.common.data.SoulWeaponData soulData = stack.get(net.dndats.hackersandslashers.common.setup.ModDataComponents.SOUL_WEAPON_DATA);
                if (soulData != null) {
                    java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> soulElements = new java.util.ArrayList<>();
                    soulElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/soul.png"), 9, 9));
                    soulElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(String.valueOf(soulData.soulCount()), "Souls", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(soulElements)));
                    insertionIndex++;
                }
                // Add Attack Reach
                double baseReach = player != null ? player.getAttributeValue(net.dndats.hackersandslashers.common.setup.ModAttributes.ATTACK_REACH) : 0.0;
                float weaponReach = 0.0f;
                if (override != null && override.hitboxData != null) {
                    org.joml.Vector3f trailEnd = override.hitboxData.getTrailEnd();
                    if (trailEnd != null) {
                        float multiplier = override.hitboxData.rangeMultiplier != null ? override.hitboxData.rangeMultiplier : 1.0f;
                        weaponReach = trailEnd.y * multiplier;
                    }
                }
                
                if (weaponReach == 0.0f) {
                    var analysis = net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache.getAnalysis(stack);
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
                    java.util.List<net.dndats.hackersandslashers.impl.tooltips.TooltipElement> reachElements = new java.util.ArrayList<>();
                    reachElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.ImageElement(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hackersandslashers", "textures/gui/icons/attack_reach.png"), 9, 9));
                    reachElements.add(new net.dndats.hackersandslashers.impl.tooltips.TooltipElement.TextElement(buildStatText(String.format(java.util.Locale.US, "%.1f", totalReach), "Attack Reach", false)));
                    event.getTooltipElements().add(insertionIndex, Either.right(new StatTooltipComponent(reachElements)));
                    insertionIndex++;
                }
            }

            if (override != null && override.tooltipData != null) {
                boolean addedSpacing = false;

                if (override.tooltipData.tooltipItemDescription != null) {
                    event.getTooltipElements().add(insertionIndex, Either.left(net.minecraft.network.chat.Component.literal(" ")));
                    insertionIndex++;
                    addedSpacing = true;

                    event.getTooltipElements().add(insertionIndex, Either.left(net.minecraft.network.chat.Component.literal(override.tooltipData.tooltipItemDescription.replace('&', '§'))
                            .withStyle(style -> style.withFont(net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))));
                    insertionIndex++;
                }

                if (override.tooltipData.tooltipItemAbilities != null && !override.tooltipData.tooltipItemAbilities.isEmpty()) {
                    if (!addedSpacing) {
                        event.getTooltipElements().add(insertionIndex, Either.left(net.minecraft.network.chat.Component.literal(" ")));
                        insertionIndex++;
                    } else {
                        event.getTooltipElements().add(insertionIndex, Either.left(net.minecraft.network.chat.Component.empty()));
                        insertionIndex++;
                    }

                    for (net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride.TooltipAbility ability : override.tooltipData.tooltipItemAbilities) {
                        if (ability.abilityTitle != null) {
                            event.getTooltipElements().add(insertionIndex, Either.left(net.minecraft.network.chat.Component.literal(ability.abilityTitle.replace('&', '§'))
                                    .withStyle(style -> style.withFont(net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent.PIXELOID_BOLD_FONT))));
                            insertionIndex++;
                        }
                        if (ability.abilityDescription != null) {
                            event.getTooltipElements().add(insertionIndex, Either.left(net.minecraft.network.chat.Component.literal(ability.abilityDescription.replace('&', '§'))
                                    .withStyle(style -> style.withFont(net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent.PIXELOID_NORMAL_FONT))));
                            insertionIndex++;
                        }
                    }
                }

                if (override.tooltipData.tooltipItemLore != null) {
                    event.getTooltipElements().add(insertionIndex, Either.left(net.minecraft.network.chat.Component.empty()));
                    insertionIndex++;
                    net.minecraft.network.chat.Component loreComponent = net.minecraft.network.chat.Component.literal(override.tooltipData.tooltipItemLore.replace('&', '§'))
                            .withStyle(style -> style.withColor(net.minecraft.ChatFormatting.DARK_PURPLE)
                                    .withItalic(true)
                                    .withFont(net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
                    event.getTooltipElements().add(insertionIndex, Either.left(loreComponent));
                    insertionIndex++;
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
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
    private static boolean containsVanillaAttributeKey(net.minecraft.network.chat.Component component) {
        if (component.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translatable) {
            String key = translatable.getKey();
            if (key.startsWith("item.modifiers.") || key.startsWith("attribute.name.") || key.startsWith("attribute.modifier.") || key.startsWith("itemGroup.")) {
                return true;
            }
        }
        for (net.minecraft.network.chat.Component sibling : component.getSiblings()) {
            if (containsVanillaAttributeKey(sibling)) {
                return true;
            }
        }
        return false;
    }

    private static net.minecraft.network.chat.Component buildStatText(String value, String name, boolean isYellow) {
        int valColor = isYellow ? 0xFFFF55 : 0xFFFFFF; // Yellow if enchanted, white otherwise
        net.minecraft.network.chat.MutableComponent valComp = net.minecraft.network.chat.Component.literal(" " + value)
                .withStyle(style -> style.withColor(valColor).withFont(net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent.PIXELOID_BOLD_FONT));
        net.minecraft.network.chat.MutableComponent nameComp = net.minecraft.network.chat.Component.literal(" " + name)
                .withStyle(style -> style.withColor(0xAAAAAA).withFont(net.dndats.hackersandslashers.impl.tooltips.ClientStatTooltipComponent.PIXELOID_NORMAL_FONT));
        return valComp.append(nameComp);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderOverlay(RenderGuiEvent.Pre event) {
        SpeedLineRenderer.render(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        StealthClientManager.updateAnimation();
        Overlay.renderStealthOMeter(event);
        Overlay.renderCooldownOverlay(event);
        Overlay.renderEnergyOverlay(event);
    }

    @SubscribeEvent
    public static void cancelCrosshairRender(RenderGuiLayerEvent.Pre event) {
        if (Minecraft.getInstance().player == null || !ServerConfig.ENABLE_STEALTH_SYSTEM.get()) return;
        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.DISABLED) return;

        if (ClientConfig.STEALTHO_METER_STYLE.get() == StealthoMeterStyle.CROSSHAIR) {
            if (Minecraft.getInstance().player.isCrouching() && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                if (event.getName() == VanillaGuiLayers.CROSSHAIR) {
                    event.setCanceled(true);
                }
            }
        }
    }


    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        CameraEffects.tick();
        SpeedLineRenderer.tick();
        ComboManager.handleComboReset(event);
        EnergyManager.updateStaggerTimer();
    }

    @SubscribeEvent
    public static void enforceSprintCancellation(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.isSprinting()) {
            boolean shouldCancelSprint = false;

            if (player.isUsingItem()) {
                shouldCancelSprint = true;
            } else {
                var actionLayer = com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimationLayer(player, net.dndats.api.animations.PlayerAnimator.ACTION_LAYER);
                var defenseLayer = com.zigythebird.playeranim.api.PlayerAnimationAccess.getPlayerAnimationLayer(player, net.dndats.api.animations.PlayerAnimator.DEFENSE_LAYER);

                if (actionLayer instanceof net.dndats.api.animations.HnSPlayerActionController actCtrl) {
                    if (actCtrl.isActive() && actCtrl.currentAnim != null) {
                        String animPath = actCtrl.currentAnim.getPath();
                        if (!animPath.equals("idle") && !animPath.contains("dash") && !animPath.contains("roll")) {
                            shouldCancelSprint = true;
                        }
                    }
                }
                if (defenseLayer instanceof net.dndats.api.animations.HnSPlayerDefenseController defCtrl) {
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

    @SubscribeEvent
    public static void renderCameraEffects(ViewportEvent.ComputeCameraAngles event) {
        CameraEffects.applyCameraEffects(event);
    }

}
