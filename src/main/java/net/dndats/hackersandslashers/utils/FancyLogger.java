package net.dndats.hackersandslashers.utils;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLLoader;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class FancyLogger {

    private static final Map<Integer, Long> errorLogTimes = new ConcurrentHashMap<>();
    private static final long LOG_INTERVAL_MS = 60000;
    private static final boolean IS_DEV_ENV = !FMLLoader.isProduction();

    public static void log(Exception e, Player player) {
        if (e == null) return;

        if (IS_DEV_ENV) {
            logDevelopment(e, player);
            return;
        }

        int errorSignature = createErrorSignature(e);
        long currentTime = System.currentTimeMillis();
        long lastLogTime = errorLogTimes.getOrDefault(errorSignature, 0L);

        if (currentTime - lastLogTime > LOG_INTERVAL_MS) {
            errorLogTimes.put(errorSignature, currentTime);

            String errorId = UUID.randomUUID().toString().substring(0, 8);
            String playerName = (player != null) ? player.getName().getString() : "N/A";

            HackersAndSlashers.LOGGER.error(
                    "[FancyLogger] Error ID [{}]. Player: {}. Signature Hash: {}. Suppressing for {}s.",
                    errorId, playerName, errorSignature, LOG_INTERVAL_MS / 1000, e);

            if (player instanceof ServerPlayer sp && player.hasPermissions(2)) {
                sendFancyChatMessage(sp, errorId, null);
            }
        }
    }

    public static void log(Exception e) {
        log(e, null);
    }

    private static void logDevelopment(Exception e, Player player) {
        HackersAndSlashers.LOGGER.error("[FancyLogger DEV] An error occurred:", e);

        if (player instanceof ServerPlayer sp && player.hasPermissions(2)) {
            StackTraceElement trace = findRelevantStackTrace(e);
            sendFancyChatMessage(sp, "DEV_MODE", trace);
        }
    }

    private static void sendFancyChatMessage(ServerPlayer player, String errorId, StackTraceElement trace) {
        player.sendSystemMessage(Component.literal(""));
        player.sendSystemMessage(
                Component.literal("  ℹ Hello operator! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                        .append(Component.literal("(" + HackersAndSlashers.MODID + ")").withStyle(ChatFormatting.GRAY))
        );
        player.sendSystemMessage(Component.literal(""));

        if (IS_DEV_ENV && trace != null) {
            player.sendSystemMessage(Component.literal("  An error was detected in your DEV environment.").withStyle(ChatFormatting.GRAY));

            Component copyComponent = Component.literal("[CLICK TO COPY LOCATION]")
                    .withStyle(Style.EMPTY
                            .withColor(ChatFormatting.AQUA)
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, trace.getFileName() + ":" + trace.getLineNumber()))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Copy " + trace.getFileName() + ":" + trace.getLineNumber())))
                    );

            player.sendSystemMessage(Component.literal("  Location: ").withStyle(ChatFormatting.GRAY).append(copyComponent));

        } else {
            player.sendSystemMessage(Component.literal("  I found an issue with the ID below: ").withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(
                    Component.literal("  Error ID: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(errorId).withStyle(ChatFormatting.RED, ChatFormatting.UNDERLINE))
            );
            player.sendSystemMessage(Component.literal(""));
            player.sendSystemMessage(Component.literal("  If possible, you can report us this error ❤ ").withStyle(ChatFormatting.DARK_GRAY));
        }

        player.sendSystemMessage(Component.literal(""));
    }

    private static int createErrorSignature(Exception e) {
        StringBuilder sb = new StringBuilder();
        sb.append(e.getClass().getName());
        for (StackTraceElement element : e.getStackTrace()) {
            sb.append(element.toString());
        }
        return sb.toString().hashCode();
    }

    private static StackTraceElement findRelevantStackTrace(Exception e) {
        for (StackTraceElement element : e.getStackTrace()) {
            if (element.getClassName().startsWith("net.dndats.hackersandslashers")) {
                return element;
            }
        }
        return e.getStackTrace().length > 0 ? e.getStackTrace()[0] : null;
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("testerror")
                        .requires(source -> source.hasPermission(2))
                        .executes(FancyLogger::run)
        );
    }

    public static void executeOnDevEnv(Runnable runnable) {
        if (IS_DEV_ENV) {
            try {
                runnable.run();
            } catch (Exception e) {
                logDevelopment(e, null);
            }
        } else {
            HackersAndSlashers.LOGGER.warn("This method should only be used in development environments.");
        }
    }

    private static int run(CommandContext<CommandSourceStack> context) {
        try {
            throw new NullPointerException("Error command test!");
        } catch (Exception e) {
            FancyLogger.log(e, context.getSource().getPlayer());
        }
        return Command.SINGLE_SUCCESS;
    }
}