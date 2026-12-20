package net.dndats.hackersandslashers.client.events;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketButterfingers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSwapPairedWeapons;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientInputEventHandler {

    private static long lastLockSoundTime = 0;

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (BladeTracker.isHitboxActive) {
            event.setCanceled(true);
            playWeaponLockSound();
        }
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;

            if (mc.options.keySwapOffhand.matches(event.getKey(), event.getScanCode())) {
                boolean isTwoHanded = ItemHelper.getHandedness(mc.player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
                if (BladeTracker.isHitboxActive || isTwoHanded) {
                    while (mc.options.keySwapOffhand.consumeClick()) {}
                    if (BladeTracker.isHitboxActive) playWeaponLockSound();
                    return;
                }
                if (SynergyHelper.hasPairedWeapon(mc.player.getMainHandItem())) {
                    while (mc.options.keySwapOffhand.consumeClick()) {}
                    if (!PlayerHelper.isGuarding(mc.player)) {
                        PacketDistributor.sendToServer(new C2S_PacketSwapPairedWeapons());
                    }
                    return;
                }
            }

            if (BladeTracker.isHitboxActive) {
                // Check hotbar keys
                for (int i = 0; i < 9; i++) {
                    if (mc.options.keyHotbarSlots[i].matches(event.getKey(), event.getScanCode())) {
                        while (mc.options.keyHotbarSlots[i].consumeClick()) {}
                        playWeaponLockSound();
                        return;
                    }
                }
            }

            // Check drop item (Butterfingers!)
            if (BladeTracker.isHitboxActive || ComboManager.getState(mc.player).currentMoveId != null) {
                if (mc.options.keyDrop.matches(event.getKey(), event.getScanCode())) {
                    BladeTracker.forceStopAttack();
                    ClientCombatState state = ComboManager.getState(mc.player);
                    state.attackSlowdownTicks = 0;
                    PacketDistributor.sendToServer(new C2S_PacketButterfingers());
                    // We don't cancel this event, so vanilla drops the item.
                }
            }
        }
    }

    private static void playWeaponLockSound() {
        long time = System.currentTimeMillis();
        if (time - lastLockSoundTime < 300) return;
        lastLockSoundTime = time;
        
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.3f, 2.0f);
        }
    }
}
