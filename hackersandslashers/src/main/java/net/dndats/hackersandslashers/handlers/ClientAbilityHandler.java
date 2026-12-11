package net.dndats.hackersandslashers.handlers;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerAbility;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper.ResolvedAbility;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;


@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class ClientAbilityHandler {

    private static final Map<KeyMapping, String> ABILITY_KEYBINDS = Map.of(
            ModKeybinds.ULTIMATE, "ultimate",
            ModKeybinds.ABILITY_1, "ability_1",
            ModKeybinds.ABILITY_2, "ability_2",
            ModKeybinds.ABILITY_3, "ability_3",
            ModKeybinds.ABILITY_4, "ability_4"
    );

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (Minecraft.getInstance().screen == null) {
            handleAbilityInputs();
        }
    }

    @SubscribeEvent
    public static void onMouseInput(InputEvent.MouseButton.Pre event) {
        if (Minecraft.getInstance().screen == null) {
            handleAbilityInputs();
        }
    }

    private static void handleAbilityInputs() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        float moveForward = ClientUtils.getForwardImpulse();
        float moveStrafe = ClientUtils.getLeftImpulse();
        boolean isAttacking = CombatHelper.isAttacking(player);
        for (Map.Entry<KeyMapping, String> entry : ABILITY_KEYBINDS.entrySet()) {
            KeyMapping mapping = entry.getKey();
            String logicalKeybind = entry.getValue();
            while (mapping.consumeClick()) {
                ResolvedAbility resolved = AbilityHelper.findAbilityByKeybind(player, logicalKeybind);
                if (resolved != null) {
                    if (AbilityHelper.canAffordAbility(player, resolved.ability())) {
                        PacketDistributor.sendToServer(new C2S_PacketTriggerAbility(logicalKeybind, moveForward, moveStrafe, isAttacking));
                    }
                } else if ("ultimate".equals(logicalKeybind)
                        && StyleResourceHelper.getStylePoints(player) >= StyleResourceHelper.getMaxStylePoints()) {
                    PacketDistributor.sendToServer(new C2S_PacketTriggerAbility(logicalKeybind, moveForward, moveStrafe, isAttacking));
                }
            }
        }
    }
}
