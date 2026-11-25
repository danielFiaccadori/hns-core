package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPlaySoundById;
import net.dndats.hackersandslashers.common.setup.ModAttributes;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hnscript.utils.helper.ResourceHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import java.util.concurrent.ConcurrentHashMap;


public class PlayerHelper {

    private static final double HEAVY_ATTACK_SPEED = 1.4;
    private static final double LIGHT_ATTACK_SPEED = 1.9;

    private static final Map<Class<?>, Boolean> INTERACTABLE_BLOCK_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Boolean> INTERACTABLE_ENTITY_CACHE = new ConcurrentHashMap<>();

    private static final Map<String, AttributeModifier> PARRY_MODIFIERS = Map.of(
            "heavy", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "parry_heavy_modifier"),
                    -0.045, AttributeModifier.Operation.ADD_VALUE),
            "generic", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "parry_generic_modifier"),
                    -0.045, AttributeModifier.Operation.ADD_VALUE),
            "light", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "parry_light_modifier"),
                    -0.045, AttributeModifier.Operation.ADD_VALUE)
    );

    private static final Map<String, AttributeModifier> SNEAK_SPRINT_MODIFIER = Map.of(
            "sneak_sprint", new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath("hackersandslashers", "sneak_sprint_modifier"),
                    0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
    );

    // Custom sounds

    public static void playSoundById(Entity entity, String soundId, float volume, float pitch) {
        playSoundInternal(entity, soundId, volume, pitch, false);
    }

    /**
     * Plays a sound strictly locally on the client without broadcasting to other players,
     * used for script actions scoped with {@code for self}.
     */
    public static void playLocalSoundOnly(Entity entity, String soundId, float volume, float pitch) {
        playSoundInternal(entity, soundId, volume, pitch, true);
    }

    private static void playSoundInternal(Entity entity, String soundId, float volume, float pitch, boolean clientLocalOnly) {
        if (entity == null || soundId == null || soundId.isEmpty()) return;

        ResourceLocation soundLoc = ResourceHelper.resolveSoundLocation(soundId);
        if (soundLoc == null) {
            return;
        }

        SoundEvent soundEvent = SoundEvent.createVariableRangeEvent(soundLoc);

        if (entity.level().isClientSide()) {
            entity.level().playLocalSound(
                    entity.getX(), entity.getY(), entity.getZ(),
                    soundEvent,
                    SoundSource.PLAYERS,
                    volume,
                    pitch,
                    false
            );

            if (!clientLocalOnly) {
                PacketDistributor.sendToServer(new C2S_PacketPlaySoundById(soundLoc.toString(), volume, pitch));
            }

        } else if (!clientLocalOnly) {
            entity.level().playSound(
                    null,
                    entity.getX(), entity.getY(), entity.getZ(),
                    soundEvent,
                    SoundSource.PLAYERS,
                    volume,
                    pitch
            );
        }
    }

    // Server animations

    public static float calculateAnimSpeed(Player player) {
        ItemStack weapon = PlayerHelper.getLastAttackItem(player);
        CombatItem override = ItemHelper.resolveScriptStats(weapon, player);

        float haste = 1;

        var attackAction = override != null && override.moveset != null ? override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event") : null;
        if (attackAction != null && attackAction.hasAnySteps()) {
            WeaponComboStep step = PlayerHelper.lastComboStep(player);
            if (step != null && step.haste != null) {
                haste = step.haste;
            }
        }

        float attackSpeed = ItemHelper.getAttackSpeed(weapon, player);
        float normalizedSpeed = attackSpeed / 2.0f;
        float hasteFactor = haste;

        return Mth.clamp(normalizedSpeed * hasteFactor, 0.1f, 5f);
    }

    // Checkers

    public static float getSneakyAttackFactorAugment(Player player) {
        return (float) getAttributeValue(player, ModAttributes.SNEAKY_ATTACK_POWER);
    }

    public static float getRiposteFactorAugment(Player player) {
        return (float) getAttributeValue(player, ModAttributes.RIPOSTE_POWER);
    }

    public static float getHeadshotFactorAugment(Player player) {
        return (float) getAttributeValue(player, ModAttributes.HEADSHOT_POWER);
    }

    public static boolean isDodging(Player player) {
        return player.getData(ModDataAttachments.IS_DODGING).getIsDodging();
    }

    public static boolean isInvulnerable(Player player) {
        return player.getData(ModDataAttachments.IS_INVULNERABLE).getIsInvulnerable();
    }

    /**
     * Centralized method to activate invulnerability ticks for a player.
     * Updates data attachments, syncs with server, and triggers client-side visual effects.
     *
     * @param player the player to make invulnerable
     * @param durationTicks the duration in ticks
     */
    public static void setInvulnerable(Player player, int durationTicks) {
        if (player == null || durationTicks <= 0) {
            return;
        }

        var invData = player.getData(ModDataAttachments.IS_INVULNERABLE);
        invData.setInvulnerable(true);
        invData.setDuration(durationTicks);

        if (player.level().isClientSide()) {
            PacketDistributor.sendToServer(new C2S_PacketSetInvulnerable(invData, durationTicks));
        }
    }

    /**
     * Checks whether the player is currently in a defensive or guarding stance.
     * This includes blocking with a shield, actively holding use with a shield, or parrying.
     */
    public static boolean isGuarding(Player player) {
        if (player == null) return false;
        return player.isBlocking()
                || (player.isUsingItem() && ItemHelper.isShield(player.getUseItem()))
                || isParrying(player);
    }

    public static boolean isParrying(Player player) {
        return player != null && player.getData(ModDataAttachments.IS_PARRYING).getIsParrying();
    }

    public static long getDefenseStartTick(Player player) {
        return player != null ? player.getData(ModDataAttachments.IS_PARRYING).getDefenseStartTick() : -1L;
    }

    public static boolean isGrappling(Player player) {
        if (player == null) return false;
        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            return state != null && state.grappledEntity != null;
        }
        return player.getData(ModDataAttachments.PLAYER_COMBO_DATA).isGrappling();
    }

    /**
     * Checks if the player is currently flying (creative flight, spectator, modded abilities, or elytra gliding).
     */
    public static boolean isFlying(Player player) {
        if (player == null) return false;
        return player.getAbilities().flying || player.isFallFlying();
    }

    /**
     * Checks if the player is moving horizontally (walking or running).
     * Uses direct input on client (LocalPlayer) for precision, or delta movement for remote players.
     */
    public static boolean isWalkingOrRunning(Player player) {
        if (player instanceof LocalPlayer localPlayer) {
            return localPlayer.input.up || localPlayer.input.down || localPlayer.input.left || localPlayer.input.right;
        }
        return player.getDeltaMovement().horizontalDistanceSqr() > 0.001;
    }

    // verifies if a player is mounted on a living entity
    public static boolean isMounted(Player player) {
        return player.isPassenger() && player.getVehicle() instanceof LivingEntity;
    }

    // end of new code

    public static ItemStack getLastAttackItem(Player player) {
        return player.getData(ModDataAttachments.PLAYER_COMBO_DATA).getLastAttackItem();
    }

    public static void setLastAttackItem(Player player, ItemStack item) {
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).setLastAttackItem(item);
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).syncData(player);
    }

    public static int getComboIndex(Player player) {
        return player.getData(ModDataAttachments.PLAYER_COMBO_DATA).getComboIndex();
    }

    public static void setComboIndex(Player player, int idx) {
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).setComboIndex(idx);
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).syncData(player);
    }

    public static boolean wasLastAttackLeftHanded(Player player) {
        return player.getData(ModDataAttachments.PLAYER_COMBO_DATA).wasLastHandLeft();
    }

    public static void setLastHandLeft(Player player, boolean wasLeftHand) {
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).setLastHandLeft(wasLeftHand);
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).syncData(player);
    }

    public static void setLastStep(Player player, WeaponComboStep step) {
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).setLastStep(step);
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).syncData(player);
    }

    public static WeaponComboStep lastComboStep(Player player) {
        return player.getData(ModDataAttachments.PLAYER_COMBO_DATA).getLastStep();
    }

    public static void setQueue(Player player, List<WeaponComboStep> list) {
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).setQueue(list);
        player.getData(ModDataAttachments.PLAYER_COMBO_DATA).syncData(player);
    }

    public static WeaponComboStep nextComboStep(Player player) {
        return player.getData(ModDataAttachments.PLAYER_COMBO_DATA).nextStep();
    }

    public static boolean hasComboFinished(Player player) {
        return player.getData(ModDataAttachments.PLAYER_COMBO_DATA).isEmpty();
    }

    public static List<WeaponComboStep> buildAlternatingCombo(CombatItem main, CombatItem off) {

        var mainAttack = main.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
        var offAttack = off.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
        List<WeaponComboStep> mainList = mainAttack != null ? mainAttack.oneHanded : new ArrayList<>();
        List<WeaponComboStep> offList  = offAttack != null ? offAttack.oneHanded : new ArrayList<>();

        List<WeaponComboStep> result = new ArrayList<>();

        int max = Math.max(mainList.size(), offList.size());

        for (int i = 0; i < max; i++) {
            if (i < mainList.size()) {
                result.add(mainList.get(i));
            }
            if (i < offList.size()) {
                result.add(offList.get(i));
            }
        }

        return result;
    }

    public static double getVisibilityLevel(Player player) {
        return player == null ? 0 : player.getData(ModDataAttachments.VISIBILITY_LEVEL).getVisibilityLevel();
    }

    public static void updateVisibilityLevel(Player player, double newVisibilityLevel) {
        if (PlayerHelper.getVisibilityLevel(player) != newVisibilityLevel) {
            player.getData(ModDataAttachments.VISIBILITY_LEVEL).setVisibilityLevel(newVisibilityLevel);
            player.getData(ModDataAttachments.VISIBILITY_LEVEL).syncData(player);
        }
    }

    public static boolean isPointingAtInteractable(Player player, boolean isRightClick) {
        if (player.isCrouching()) return false;
        
        HitResult hit = player.pick(5, 0, false);
        
        if (hit.getType() == HitResult.Type.ENTITY) {
            if (!isRightClick) return false;
            
            EntityHitResult entityHit = (EntityHitResult) hit;
            Entity entity = entityHit.getEntity();
            return hasEntityInteraction(entity.getClass());
        }
        
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult) hit;
            BlockPos blockPos = blockHit.getBlockPos();
            Level world = player.level();
            BlockState blockState = world.getBlockState(blockPos);
            
            return hasBlockInteraction(blockState.getBlock().getClass());
        }
        return false;
    }

    public static boolean isInWaterAndNotOnGround(Player player) {
        return player.isInWater() && !player.onGround();
    }

    @OnlyIn(Dist.CLIENT)
    public static boolean isClientPlayerInCombatAction(Player player) {
        ClientCombatState state = ComboManager.getState(player);
        if (state == null) return false;
        
        return state.currentMoveId != null 
            || state.isPowerAttackCharging 
            || PlayerHelper.isParrying(player);
    }

    public static boolean isPointingAtInteractable(Player player) {
        return isPointingAtInteractable(player, true);
    }

    private static boolean hasBlockInteraction(Class<?> blockClass) {
        return INTERACTABLE_BLOCK_CACHE.computeIfAbsent(blockClass, clazz -> {
            Class<?> current = clazz;
            while (current != null && current != Block.class && current != BlockBehaviour.class) {
                try {
                    current.getDeclaredMethod("useWithoutItem", BlockState.class, Level.class, BlockPos.class, Player.class, BlockHitResult.class);
                    return true;
                } catch (NoSuchMethodException ignored) {}
                
                try {
                    current.getDeclaredMethod("useItemOn", ItemStack.class, BlockState.class, Level.class, BlockPos.class, Player.class, InteractionHand.class, BlockHitResult.class);
                    return true;
                } catch (NoSuchMethodException ignored) {}
                
                current = current.getSuperclass();
            }
            return false;
        });
    }

    private static boolean hasEntityInteraction(Class<?> entityClass) {
        return INTERACTABLE_ENTITY_CACHE.computeIfAbsent(entityClass, clazz -> {
            Class<?> current = clazz;
            while (current != null && current != Entity.class && current != LivingEntity.class && current != Mob.class) {
                try {
                    current.getDeclaredMethod("mobInteract", Player.class, InteractionHand.class);
                    return true;
                } catch (NoSuchMethodException ignored) {}
                
                try {
                    current.getDeclaredMethod("interact", Player.class, InteractionHand.class);
                    return true;
                } catch (NoSuchMethodException ignored) {}
                
                try {
                    current.getDeclaredMethod("interactAt", Player.class, Vec3.class, InteractionHand.class);
                    return true;
                } catch (NoSuchMethodException ignored) {}
                
                current = current.getSuperclass();
            }
            return false;
        });
    }

    // Setters

    /**
     * Aligns the player's body rotation axis and previous body rotation to the head rotation axis,
     * eliminating tick delay and ensuring smooth, jitter-free combat facing.
     *
     * @param player The target player entity.
     */
    public static void alignPlayerAxis(Player player) {
        player.setYBodyRot(player.getYHeadRot());
        player.yBodyRotO = player.yHeadRotO;
    }

    // Modifiers

    public static boolean hasSneakSprintModifier(Player player) {
        if (player.getAttribute(Attributes.MOVEMENT_SPEED) == null) return false;
        return player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SNEAK_SPRINT_MODIFIER.get("sneak_sprint").id());
    }

    public static void addSneakSprintModifier(Player player) {
        applyModifier(player, Attributes.MOVEMENT_SPEED, SNEAK_SPRINT_MODIFIER.get("sneak_sprint"));
    }

    public static void removeSneakSprintModifier(Player player) {
        SNEAK_SPRINT_MODIFIER.values().forEach(modifier -> removeModifier(player, Attributes.MOVEMENT_SPEED, modifier.id()));
    }

    public static void addSpeedModifier(Player player, ItemStack item) {
        if (!player.level().isClientSide) {
            double attackSpeed = ItemHelper.getAttackSpeed(item, player);
            if (attackSpeed <= HEAVY_ATTACK_SPEED) {
                applyModifier(player, Attributes.MOVEMENT_SPEED, PARRY_MODIFIERS.get("heavy"));
            } else if (attackSpeed >= LIGHT_ATTACK_SPEED) {
                applyModifier(player, Attributes.MOVEMENT_SPEED, PARRY_MODIFIERS.get("light"));
            } else {
                applyModifier(player, Attributes.MOVEMENT_SPEED, PARRY_MODIFIERS.get("generic"));
            }
        }
    }

    public static void addStunModifiers(Player player) {
        if (!player.level().isClientSide()) {
            applyModifier(player, Attributes.MOVEMENT_SPEED, new AttributeModifier(ResourceLocation.fromNamespaceAndPath("hackersandslashers", "stun_movement_modifier"),
                    -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

        }
    }

    public static void removeStunModifiers(Player player) {
        if (!player.level().isClientSide) {
            removeModifier(player, Attributes.MOVEMENT_SPEED,ResourceLocation.fromNamespaceAndPath("hackersandslashers", "stun_movement_modifier"));

        }
    }

    public static double getAttributeValue(Player player, DeferredHolder<Attribute, Attribute> attribute) {
        return Objects.requireNonNull(player.getAttribute(attribute)).getValue();
    }

    public static void removeSpeedModifier(Player player) {
        if (!player.level().isClientSide) {
            PARRY_MODIFIERS.values().forEach(modifier -> removeModifier(player, Attributes.MOVEMENT_SPEED, modifier.id()));
        }
    }

    private static void applyModifier(Player player, Holder<Attribute> attribute, AttributeModifier modifier) {
        // Get the attribute instance from the player
        var attributeInstance = Objects.requireNonNull(player.getAttribute(attribute));

        // Ensure the modifier isn't already applied before adding it
        if (!attributeInstance.hasModifier(modifier.id())) {
            attributeInstance.addTransientModifier(modifier);
        }
    }

    private static void removeModifier(Player player, Holder<Attribute> attribute, ResourceLocation location) {
        var attributeInstance = Objects.requireNonNull(player.getAttribute(attribute));
        if (attributeInstance.hasModifier(location)) {
            attributeInstance.removeModifier(location);
        }
    }

}
