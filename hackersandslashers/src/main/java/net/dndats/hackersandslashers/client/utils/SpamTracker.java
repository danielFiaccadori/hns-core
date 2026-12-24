package net.dndats.hackersandslashers.client.utils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketAwardGlitchAchievement;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;

@OnlyIn(Dist.CLIENT)
public class SpamTracker {
    private static final int RAPID_CONFLICT_THRESHOLD = 8;
    private static final int MIN_DISTINCT_MECHANICS = 3;
    private static final int MAX_TICK_DELTA_FOR_CONFLICT = 2;
    private static final int MAX_TICK_DELTA_TO_PRESERVE_STREAK = 4;
    private static final int FEINT_SPAM_WINDOW_TICKS = 40;
    private static final int FEINT_SPAM_THRESHOLD = 5;

    private static boolean awarded = false;
    private static ClientLevel lastLevel = null;

    private static long lastActionTick = -1;
    private static String lastAction = "";
    private static int rapidConflictStreak = 0;
    private static final Set<String> distinctMechanicsInStreak = new HashSet<>();

    private static final List<Long> feintTimestamps = new ArrayList<>();

    public static void trackAction(String action) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        if (mc.level != lastLevel) {
            resetSession(mc.level);
        }

        if (awarded || !ItemHelper.isMeleeWeapon(mc.player.getMainHandItem())) {
            return;
        }

        long currentTick = mc.level.getGameTime();

        if (lastActionTick >= 0 && (currentTick - lastActionTick) <= MAX_TICK_DELTA_FOR_CONFLICT && !action.equals(lastAction)) {
            rapidConflictStreak++;
            distinctMechanicsInStreak.add(action);
            distinctMechanicsInStreak.add(lastAction);

            if (rapidConflictStreak >= RAPID_CONFLICT_THRESHOLD && distinctMechanicsInStreak.size() >= MIN_DISTINCT_MECHANICS) {
                awardGlitchAchievement();
                resetCounters();
            }
        } else if (lastActionTick >= 0 && (currentTick - lastActionTick) > MAX_TICK_DELTA_TO_PRESERVE_STREAK) {
            rapidConflictStreak = 0;
            distinctMechanicsInStreak.clear();
        }

        lastActionTick = currentTick;
        lastAction = action;
    }

    public static void trackFeint() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }

        if (mc.level != lastLevel) {
            resetSession(mc.level);
        }

        if (awarded || !ItemHelper.isMeleeWeapon(mc.player.getMainHandItem())) {
            return;
        }

        long currentTick = mc.level.getGameTime();
        feintTimestamps.removeIf(tick -> (currentTick - tick) > FEINT_SPAM_WINDOW_TICKS);
        feintTimestamps.add(currentTick);

        if (feintTimestamps.size() >= FEINT_SPAM_THRESHOLD) {
            awardGlitchAchievement();
            feintTimestamps.clear();
        }
    }

    private static void awardGlitchAchievement() {
        awarded = true;
        PacketDistributor.sendToServer(new C2S_PacketAwardGlitchAchievement());
    }

    private static void resetCounters() {
        rapidConflictStreak = 0;
        distinctMechanicsInStreak.clear();
    }

    private static void resetSession(ClientLevel newLevel) {
        lastLevel = newLevel;
        awarded = false;
        resetCounters();
        feintTimestamps.clear();
        lastActionTick = -1;
        lastAction = "";
    }
}
