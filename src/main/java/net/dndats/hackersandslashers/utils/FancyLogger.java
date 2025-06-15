package net.dndats.hackersandslashers.utils;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class FancyLogger {

    private static final Map<String, Long> errorLogTimes = new ConcurrentHashMap<>();
    private static final long LOG_INTERVAL_MS = 60000;

    public static void log(Exception e, Player player) {
        if (e == null) return;

        String errorSignature = "Unknown Location";
        if (e.getStackTrace().length > 0) {
            errorSignature = e.getClass().getSimpleName() + "@" + e.getStackTrace()[0].toString();
        }

        long currentTime = System.currentTimeMillis();
        long lastLogTime = errorLogTimes.getOrDefault(errorSignature, 0L);

        if (currentTime - lastLogTime > LOG_INTERVAL_MS) {
            errorLogTimes.put(errorSignature, currentTime);

            String errorId = UUID.randomUUID().toString().substring(0, 8);

            HackersAndSlashers.LOGGER.error(
                    "[FancyLogger] An error occurred with ID [{}]. Signature: {}. Suppressing further logs for {}s.",
                    errorId, errorSignature, LOG_INTERVAL_MS / 1000, e);

            if (player != null && player.hasPermissions(2)) {
                sendFancyChatMessage(player, errorId);
            }
        }
    }

    public static void log(Exception e) {
        log(e, null);
    }

    private static void sendFancyChatMessage(Player player, String errorId) {
        player.sendSystemMessage(Component.literal(""));
        player.sendSystemMessage(
                Component.literal("  ℹ Hello operator! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                        .append(Component.literal("(" + HackersAndSlashers.MODID + ")").withStyle(ChatFormatting.GRAY))
        );
        player.sendSystemMessage(Component.literal(""));
        player.sendSystemMessage(
                Component.literal("  I found an issue with the ID below: ").withStyle(ChatFormatting.GRAY)
        );
        player.sendSystemMessage(
                Component.literal("  Error ID: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(errorId).withStyle(ChatFormatting.RED, ChatFormatting.UNDERLINE))
        );
        player.sendSystemMessage(Component.literal(""));
        player.sendSystemMessage(
                Component.literal("  If possible, you can report us this error ❤ ").withStyle(ChatFormatting.DARK_GRAY)
        );
        player.sendSystemMessage(Component.literal(""));
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("testerror")
                        .requires(source -> source.hasPermission(2))
                        .executes(FancyLogger::run)
        );
    }

    private static int run(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();

        try {
            throw new NullPointerException("Error command test!");
        } catch (Exception e) {
            FancyLogger.log(e, player);
        }

        return Command.SINGLE_SUCCESS;
    }


}