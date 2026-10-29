package net.dndats.hackersandslashers.client.utils;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketAwardGlitchAchievement;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.HashSet;
import java.util.Set;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;

@OnlyIn(Dist.CLIENT)
public class SpamTracker {
    private static int spamCount = 0;
    private static long spamStartTick = 0;
    private static long lastActionTick = 0;
    private static final Set<String> uniqueActions = new HashSet<>();

    public static void trackAction(String action) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        
        if (!ItemHelper.isMeleeWeapon(mc.player.getMainHandItem())) {
            return;
        }

        long currentTick = mc.level.getGameTime();

        // Se passar mais de 40 ticks sem apertar nada ou for a primeira vez
        if (currentTick - lastActionTick > 40) {
            spamCount = 1;
            spamStartTick = currentTick;
            uniqueActions.clear();
            uniqueActions.add(action);
        } else {
            spamCount++;
            uniqueActions.add(action);
            
            // 15 clicks within 2 seconds (40 ticks) AND at least 2 distinct mechanics
            if (spamCount >= 15 && (currentTick - spamStartTick) <= 40) {
                if (uniqueActions.size() >= 2) {
                    PacketDistributor.sendToServer(new C2S_PacketAwardGlitchAchievement());
                }
                // Resets count after reaching 15, regardless of outcome
                spamCount = 0;
                uniqueActions.clear();
            }
        }
        lastActionTick = currentTick;
    }
}
