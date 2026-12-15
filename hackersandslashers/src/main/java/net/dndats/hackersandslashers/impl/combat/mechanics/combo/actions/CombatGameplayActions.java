package net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerAutoAttack;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatEventDispatcher;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.DefenseModificationHelper;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import org.jetbrains.annotations.Nullable;

/**
 * Declarative {@link HnsAction} definitions for gameplay mutations: damage/defense modification,
 * healing, combustion, status effects, attributes, energy/resources, fightstyle overrides, and attacks.
 */
public final class CombatGameplayActions {

    private static final String ENERGY_RESOURCE = "hackersandslashers:energy";

    private CombatGameplayActions() {
    }

    @HnsAction("igniteTarget")
    public static void igniteTarget(
            CombatContext context,
            @HnsParam(value = "duration", defaultInt = 3) int duration
    ) {
        Entity target = CombatActionSupport.resolveTargetSubject(context);
        if (target != null) {
            target.igniteForSeconds(duration);
        }
    }

    @HnsAction("heal")
    public static void heal(
            CombatContext context,
            @HnsParam(value = "amount", defaultDouble = 2.0) float amount
    ) {
        if (CombatActionSupport.resolveActorSubject(context) instanceof LivingEntity living) {
            living.heal(amount);
        }
    }

    @HnsAction("modifyComboStep")
    public static void modifyComboStep(ActionParams params) {
        DamageModificationHelper.applyModifyComboStepParams(params);
    }

    @HnsAction("modifyDefense")
    public static void modifyDefense(ActionParams params) {
        DefenseModificationHelper.applyModifyDefenseParams(params);
    }

    @HnsAction("dealDamage")
    public static void dealDamage(CombatContext context, ActionParams params) {
        if (!(context.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (CombatActionSupport.resolveTargetSubject(context) instanceof LivingEntity livingTarget) {
            DamageModificationHelper.executeDealDamage(serverLevel, CombatActionSupport.resolvePlayerActor(context), livingTarget, params);
        }
    }

    @HnsAction("restoreEnergy")
    public static void restoreEnergy(
            CombatContext context,
            @HnsParam(value = "amount", defaultDouble = 1.0) float amount
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player != null && !player.level().isClientSide() && amount > 0.0f) {
            CombatResourceHelper.restore(player, ENERGY_RESOURCE, amount);
        }
    }

    @HnsAction("consumeEnergy")
    public static void consumeEnergy(
            CombatContext context,
            @HnsParam(value = "ignoreCreative", defaultBoolean = false) boolean ignoreCreative,
            @HnsParam(value = "amount", defaultDouble = 1.0) float amount
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player == null || player.level().isClientSide()) {
            return;
        }
        if (!ignoreCreative && player.isCreative()) {
            return;
        }
        if (amount > 0.0f) {
            CombatResourceHelper.tryConsume(player, ENERGY_RESOURCE, amount, false);
        }
    }

    @HnsAction("consumeResource")
    public static void consumeResource(
            CombatContext context,
            @HnsParam(value = "ignoreCreative", defaultBoolean = false) boolean ignoreCreative,
            @HnsParam("resource") String resource,
            @HnsParam(value = "amount", defaultDouble = 1.0) double amount,
            @HnsParam(value = "simulate", defaultBoolean = false) boolean simulate,
            @HnsParam(value = "requireResource", defaultBoolean = false) boolean requireResource
    ) {
        if (!(CombatActionSupport.resolveActorSubject(context) instanceof LivingEntity living)) {
            return;
        }
        if (living.level() != null && living.level().isClientSide()) {
            return;
        }
        if (!ignoreCreative && living instanceof Player player && player.isCreative()) {
            return;
        }
        if (resource != null && amount > 0.0) {
            CombatResourceHelper.tryConsume(living, resource, amount, simulate, requireResource);
        }
    }

    @HnsAction("restoreResource")
    public static void restoreResource(
            CombatContext context,
            @HnsParam("resource") String resource,
            @HnsParam(value = "amount", defaultDouble = 1.0) double amount
    ) {
        if (!(CombatActionSupport.resolveActorSubject(context) instanceof LivingEntity living)) {
            return;
        }
        if ((living.level() == null || !living.level().isClientSide()) && resource != null && amount > 0.0) {
            CombatResourceHelper.restore(living, resource, amount);
        }
    }

    @HnsAction("setResource")
    public static void setResource(
            CombatContext context,
            ActionParams params,
            @HnsParam("resource") String resource,
            @HnsParam(value = "value", defaultDouble = 0.0) double value
    ) {
        if (!(CombatActionSupport.resolveActorSubject(context) instanceof LivingEntity living)) {
            return;
        }
        if ((living.level() == null || !living.level().isClientSide()) && resource != null) {
            double resolvedValue = params.has("value") ? params.getDouble("value", value) : value;
            CombatResourceHelper.set(living, resource, resolvedValue);
        }
    }

    @HnsAction("applyEffect")
    public static void applyEffect(
            CombatContext context,
            ActionParams params,
            @HnsParam("effect") ResourceLocation effectLoc,
            @HnsParam(value = "target", defaultString = "TARGET") String target
    ) {
        if (effectLoc == null) {
            return;
        }
        Holder<MobEffect> effectHolder = BuiltInRegistries.MOB_EFFECT.getHolder(effectLoc).orElse(null);
        if (effectHolder == null) {
            return;
        }
        if (context.hasExplicitSubject() && !params.has("target")) {
            if (context.subject() instanceof LivingEntity living) {
                living.addEffect(createEffectInstance(effectHolder, params));
            }
            return;
        }
        String targetType = target != null ? target.toUpperCase() : "TARGET";
        if ((targetType.equals("TARGET") || targetType.equals("BOTH")) && context.target() instanceof LivingEntity living) {
            living.addEffect(createEffectInstance(effectHolder, params));
        }
        if ((targetType.equals("PLAYER") || targetType.equals("BOTH")) && context.player() != null) {
            context.player().addEffect(createEffectInstance(effectHolder, params));
        }
    }

    @HnsAction("triggerAutoAttack")
    public static void triggerAutoAttack(CombatContext context, ActionParams params) {
        executeCustomAttackOrTrigger(context, params, false);
    }

    @HnsAction("performAttack")
    public static void performAttack(CombatContext context, ActionParams params) {
        executeCustomAttackOrTrigger(context, params, true);
    }

    @HnsAction("consumeInput")
    public static void consumeInput() {
        CombatEventDispatcher.consumeCurrentAttackInput();
    }

    @HnsAction("applyAttributeModifier")
    public static void applyAttributeModifier(
            CombatContext context,
            ActionParams params,
            @HnsParam("attribute") ResourceLocation attrId,
            @HnsParam(value = "charges", defaultInt = 0) int charges,
            @HnsParam(value = "duration", defaultInt = 0) int duration,
            @HnsParam("id") String idStr
    ) {
        if (!(CombatActionSupport.resolveActorSubject(context) instanceof LivingEntity actor)) {
            return;
        }
        if (attrId == null || !params.has("amount")) {
            return;
        }
        double amount = params.getDouble("amount", 0.0);

        AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;
        Object opRaw = params.getRaw("operation");
        if (opRaw instanceof Number n) {
            int opInt = n.intValue();
            if (opInt == 1) {
                operation = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            } else if (opInt == 2) {
                operation = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            }
        } else if (opRaw != null) {
            operation = ItemScriptableObject.ScriptAttributeModifier.parseOperation(String.valueOf(opRaw));
        }

        ResourceLocation customId = null;
        if (idStr != null) {
            customId = idStr.contains(":")
                    ? ResourceLocation.parse(idStr)
                    : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idStr);
        }
        TemporaryAttributeManager.applyModifier(actor, attrId, amount, operation, charges, duration, customId);
    }

    @HnsAction("redirectFightstyle")
    public static void redirectFightstyle(
            CombatContext context,
            @HnsParam("style") String styleStr
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player == null || styleStr == null) {
            return;
        }
        ResourceLocation styleId = ScriptIdHelper.resolveScriptId(styleStr);
        if (styleId != null) {
            FightStyleManager.setRedirectedStyle(player, styleId);
        }
    }

    public static void resetCooldown(CombatContext context, @Nullable String abilityStr) {
        resetCooldown(context, abilityStr, 0);
    }

    @HnsAction("resetCooldown")
    public static void resetCooldown(
            CombatContext context,
            @HnsParam("ability") @Nullable String abilityStr,
            @HnsParam(value = "ticks", defaultInt = 0) int ticks
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player == null) {
            return;
        }
        String rawId = (abilityStr != null && !abilityStr.isBlank())
                ? abilityStr
                : (context.getParameter("abilityId") instanceof String ctxId ? ctxId : null);
        ResourceLocation abilityId = ScriptIdHelper.resolveScriptId(rawId);
        if (abilityId != null) {
            if (ticks > 0) {
                AbilityManager.startCooldown(player, abilityId, ticks);
            } else {
                AbilityManager.resetCooldown(player, abilityId);
            }
        }
    }

    @HnsAction("resetFightstyle")
    public static void resetFightstyle(CombatContext context) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player != null) {
            FightStyleManager.clearRedirectedStyle(player);
        }
    }

    private static MobEffectInstance createEffectInstance(Holder<MobEffect> effectHolder, ActionParams params) {
        int duration = params.getInt("duration", 60);
        int amplifier = params.getInt("amplifier", 0);
        boolean ambient = params.getBoolean("ambient", false);
        boolean visible = params.getBoolean("visible", true);
        boolean showIcon = params.has("showIcon") ? params.getBoolean("showIcon", visible) : visible;
        return new MobEffectInstance(effectHolder, duration, amplifier, ambient, visible, showIcon);
    }

    private static void executeCustomAttackOrTrigger(
            CombatContext context,
            ActionParams params,
            boolean consumeInputOnSuccess
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player == null) {
            return;
        }
        int count = params.getInt("count", 1);
        boolean isPowerAttack = params.getBoolean("power", false);
        int comboIndex = params.has("index") ? params.getInt("index", -1) : params.getInt("comboIndex", -1);

        JsonObject stepObj = null;
        if (params.has("attack") || params.has("step") || params.has("hitType")) {
            ActionParams nestedStep = params.getObject("step");
            JsonObject rawStep = nestedStep != null ? nestedStep.toJsonObject() : params.toJsonObject();
            stepObj = rawStep.deepCopy();
            if (consumeInputOnSuccess && !stepObj.has("respectCooldown")) {
                stepObj.addProperty("respectCooldown", true);
            }
            if (!stepObj.has("sourceAbilityId")
                    && context.getParameter("abilityId") instanceof String srcAbility
                    && !srcAbility.isBlank()) {
                stepObj.addProperty("sourceAbilityId", srcAbility);
            }
        }
        String customStepJson = stepObj != null ? stepObj.toString() : "";

        if (player instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerAutoAttack(count, isPowerAttack, comboIndex, customStepJson));
        } else if (player.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge == null) {
                return;
            }
            if (stepObj != null) {
                boolean started = bridge.triggerCustomAttackStep(player, stepObj);
                if (started && consumeInputOnSuccess) {
                    CombatEventDispatcher.consumeCurrentAttackInput();
                }
                return;
            }
            bridge.triggerComboAutoAttack(player, count, isPowerAttack, comboIndex);
            if (consumeInputOnSuccess) {
                CombatEventDispatcher.consumeCurrentAttackInput();
            }
        }
    }
}
