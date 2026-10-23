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

import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class FancyLogger {

    private static final Map<Integer, Long> errorLogTimes = new ConcurrentHashMap<>();
    private static final long LOG_INTERVAL_MS = 60000;

    private static final String[] WITTY_COMMENTS = new String[] {
            "Did you try parrying that NullPointerException?",
            "Critical hit on the JVM!",
            "Hi, I'm Hackers 'n Slashers, and I'm a combo-breaker.",
            "Rolling a saving throw... Nat 1.",
            "You cannot dodge-roll through an unhandled exception.",
            "Stun locked by the JVM.",
            "Not even Hal would fix this strange animation...",
            "Maybe you should ask Aurelia?",
            "Out of energy to execute this method.",
            "Who canceled my attack window?",
            "I took an arrow to the knee, but this exception hurts more."
    };

    public static boolean isDevEnvironment() {
        try {
            return !FMLLoader.isProduction();
        } catch (Throwable t) {
            return true;
        }
    }

    public static String getRandomWittyComment() {
        return WITTY_COMMENTS[ThreadLocalRandom.current().nextInt(WITTY_COMMENTS.length)];
    }

    public static void log(Exception e, @Nullable Player player) {
        if (e == null)
            return;

        if (isDevEnvironment()) {
            logDevelopment(e, player);
            return;
        }

        int errorSignature = createErrorSignature(e);
        long currentTime = System.currentTimeMillis();
        long lastLogTime = errorLogTimes.getOrDefault(errorSignature, 0L);

        if (currentTime - lastLogTime > LOG_INTERVAL_MS) {
            errorLogTimes.put(errorSignature, currentTime);

            String errorId = UUID.randomUUID().toString().substring(0, 8);
            StackTraceElement trace = findRelevantStackTrace(e);
            String consoleBox = formatConsoleBox(e, player, trace, errorId);

            HackersAndSlashers.LOGGER.error("{}\n[FancyLogger] Suppressing duplicate errors for {}s.",
                    consoleBox, LOG_INTERVAL_MS / 1000, e);

            if (player instanceof ServerPlayer sp && player.hasPermissions(2)) {
                sendFancyChatMessage(sp, errorId, null);
            }
        }
    }

    public static void log(Exception e) {
        log(e, null);
    }

    private static void logDevelopment(Exception e, @Nullable Player player) {
        StackTraceElement trace = findRelevantStackTrace(e);
        String consoleBox = formatConsoleBox(e, player, trace, "DEV_MODE");
        HackersAndSlashers.LOGGER.error("{}\nStack trace:", consoleBox, e);

        if (player instanceof ServerPlayer sp && player.hasPermissions(2)) {
            sendFancyChatMessage(sp, "DEV_MODE", trace);
        }
    }

    public static String formatConsoleBox(Exception e, @Nullable Player player, @Nullable StackTraceElement trace,
            @Nullable String errorId) {
        String playerName = (player != null) ? player.getName().getString() : null;
        return formatConsoleBox(e, playerName, trace, errorId);
    }

    public static String formatConsoleBox(Exception e, @Nullable String playerName, @Nullable StackTraceElement trace,
            @Nullable String errorId) {
        String comment = getRandomWittyComment();
        String context = trace != null
                ? getSimpleClassName(trace.getClassName()) + " -> " + trace.getMethodName()
                : "Unknown";
        String location = trace != null
                ? trace.getFileName() + ":" + trace.getLineNumber()
                : "Unknown";
        String errorName = e.getClass().getSimpleName();
        String errorMsg = e.getMessage() != null ? ": " + e.getMessage() : "";
        String fullError = errorName + errorMsg;

        StringBuilder sb = new StringBuilder("\n");
        sb.append("+================================================================================+\n");
        sb.append("|  [!] HACKERS 'N SLASHERS - EXCEPTION                                           |\n");
        sb.append("+================================================================================+\n");
        sb.append("|  // \"").append(comment).append("\"\n");
        sb.append("|\n");
        sb.append("|  * Context  : ").append(context).append("\n");
        sb.append("|  * Error    : ").append(fullError).append("\n");
        sb.append("|  * Location : ").append(location).append("\n");
        if (playerName != null) {
            sb.append("|  * Player   : ").append(playerName).append("\n");
        }
        if (errorId != null) {
            sb.append("|  * Error ID : ").append(errorId).append("\n");
        }
        sb.append("+================================================================================+");
        return sb.toString();
    }

    private static String getSimpleClassName(String fullClassName) {
        int lastDot = fullClassName.lastIndexOf('.');
        return lastDot >= 0 ? fullClassName.substring(lastDot + 1) : fullClassName;
    }

    private static void sendFancyChatMessage(ServerPlayer player, String errorId, @Nullable StackTraceElement trace) {
        player.sendSystemMessage(Component.literal(""));
        player.sendSystemMessage(
                Component.literal("  ℹ Hello operator! ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                        .append(Component.literal("(" + HackersAndSlashers.MODID + ")")
                                .withStyle(ChatFormatting.GRAY)));
        player.sendSystemMessage(Component.literal(""));

        if (isDevEnvironment() && trace != null) {
            player.sendSystemMessage(Component.literal("  An error was detected in your DEV environment.")
                    .withStyle(ChatFormatting.GRAY));

            Component copyComponent = Component.literal("[CLICK TO COPY LOCATION]")
                    .withStyle(Style.EMPTY
                            .withColor(ChatFormatting.AQUA)
                            .withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD,
                                    trace.getFileName() + ":" + trace.getLineNumber()))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                                    Component.literal("Copy " + trace.getFileName() + ":" + trace.getLineNumber()))));

            player.sendSystemMessage(
                    Component.literal("  Location: ").withStyle(ChatFormatting.GRAY).append(copyComponent));

        } else {
            player.sendSystemMessage(
                    Component.literal("  I found an issue with the ID below: ").withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(
                    Component.literal("  Error ID: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(errorId).withStyle(ChatFormatting.RED,
                                    ChatFormatting.UNDERLINE)));
            player.sendSystemMessage(Component.literal(""));
            player.sendSystemMessage(Component.literal("  If possible, you can report us this error ❤ ")
                    .withStyle(ChatFormatting.DARK_GRAY));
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

    public static StackTraceElement findRelevantStackTrace(Exception e) {
        if (e == null || e.getStackTrace() == null)
            return null;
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
                        .executes(FancyLogger::run));
    }

    public static void executeOnDevEnv(Runnable runnable) {
        if (isDevEnvironment()) {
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