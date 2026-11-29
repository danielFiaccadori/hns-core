package net.dndats.hnscript.utils;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.network.S2C_PacketFancyLoggerToast;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Centralized logging utility for HnScript and host mods.
 * Provides formatted console visual boxes for exceptions and datapack diagnostics,
 * rate-limiting duplicate errors, and delivering in-game notifications to operators.
 */
public class FancyLogger {

    public static final String DEFAULT_BRAND = "HNSCRIPT";
    public static final String DEFAULT_CHAT_TAG = "HnScript";

    /**
     * Severity level for datapack issues.
     */
    public enum IssueSeverity {
        ERROR,
        WARN,
        INFO
    }

    /**
     * Represents a single detected issue during datapack loading or validation.
     *
     * @param severity The severity of the issue (ERROR, WARN, INFO).
     * @param category The functional category (e.g. PRESET, MOVE, FIGHT_STYLE, TRAIL).
     * @param fileId The ResourceLocation or file identifier where the issue occurred.
     * @param message Detailed description of the error or inconsistency.
     * @param suggestion Actionable recommendation for fixing the issue.
     */
    public record DatapackIssue(
            IssueSeverity severity,
            String category,
            String fileId,
            String message,
            @Nullable String suggestion
    ) {}

    private static final List<DatapackIssue> pendingDatapackIssues = new CopyOnWriteArrayList<>();
    private static volatile List<DatapackIssue> lastReportedIssues = List.of();

    private static final Map<Integer, Long> errorLogTimes = new ConcurrentHashMap<>();
    private static final long LOG_INTERVAL_MS = 60000;

    private static final String[] WITTY_COMMENTS = new String[] {
            "Did you try parrying that NullPointerException?",
            "Critical hit on the JVM!",
            "Hi, I'm HnScript, and I'm a combo-breaker.",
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

            HnScriptMod.LOGGER.error("{}\n[FancyLogger] Suppressing duplicate errors for {}s.",
                    consoleBox, LOG_INTERVAL_MS / 1000, e);

            if (player instanceof ServerPlayer sp && player.hasPermissions(2)) {
                sendExceptionToast(sp, e, errorId, trace);
            } else if (player == null) {
                broadcastExceptionToastToOperators(e, errorId, trace);
            }
        }
    }

    public static void log(Exception e) {
        log(e, null);
    }

    private static void logDevelopment(Exception e, @Nullable Player player) {
        StackTraceElement trace = findRelevantStackTrace(e);
        String consoleBox = formatConsoleBox(e, player, trace, "DEV_MODE");
        HnScriptMod.LOGGER.error("{}\nStack trace:", consoleBox, e);

        if (player instanceof ServerPlayer sp && player.hasPermissions(2)) {
            sendExceptionToast(sp, e, "DEV_MODE", trace);
        } else if (player == null) {
            broadcastExceptionToastToOperators(e, "DEV_MODE", trace);
        }
    }

    public static String formatConsoleBox(Exception e, @Nullable Player player, @Nullable StackTraceElement trace,
            @Nullable String errorId) {
        String playerName = (player != null) ? player.getName().getString() : null;
        return formatConsoleBox(e, playerName, trace, errorId);
    }

    public static String formatConsoleBox(Exception e, @Nullable String playerName, @Nullable StackTraceElement trace,
            @Nullable String errorId) {
        return formatConsoleBox(e, playerName, trace, errorId, DEFAULT_BRAND);
    }

    /**
     * Formats an exception into a decorated console box with a configurable header brand label.
     */
    public static String formatConsoleBox(Exception e, @Nullable String playerName, @Nullable StackTraceElement trace,
            @Nullable String errorId, @Nullable String brandTitle) {
        String resolvedBrand = (brandTitle != null && !brandTitle.isBlank()) ? brandTitle.trim() : DEFAULT_BRAND;
        String headerLine = "|  (!) " + resolvedBrand + " - EXCEPTION";
        String paddedHeader = headerLine.length() < 81
                ? headerLine + " ".repeat(81 - headerLine.length()) + "|\n"
                : headerLine + " |\n";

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
        sb.append(paddedHeader);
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

    private static S2C_PacketFancyLoggerToast buildExceptionToastPacket(
            Exception e,
            String errorId,
            @Nullable StackTraceElement trace
    ) {
        String comment = getRandomWittyComment();
        String context = trace != null
                ? getSimpleClassName(trace.getClassName()) + " -> " + trace.getMethodName()
                : "Unknown";
        String location = trace != null
                ? trace.getFileName() + ":" + trace.getLineNumber()
                : "Unknown";
        String errorName = e.getClass().getSimpleName();
        String errorMsg = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : "No message provided";
        String compactSummary = trace != null
                ? errorName + " @ " + location
                : errorName + " (" + errorId + ")";
        String signature = "EX|" + errorName + "|" + location + "|" + errorMsg;

        List<S2C_PacketFancyLoggerToast.ToastEntry> entries = new ArrayList<>();
        entries.add(new S2C_PacketFancyLoggerToast.ToastEntry(
                IssueSeverity.ERROR,
                "ERROR",
                errorName,
                errorMsg,
                null,
                errorName + ": " + errorMsg
        ));
        entries.add(new S2C_PacketFancyLoggerToast.ToastEntry(
                IssueSeverity.INFO,
                "CONTEXT",
                context,
                trace != null ? "Location: " + location : null,
                "Click to copy location to clipboard",
                trace != null ? location : errorId
        ));
        if (errorId != null && !errorId.isBlank()) {
            entries.add(new S2C_PacketFancyLoggerToast.ToastEntry(
                    IssueSeverity.WARN,
                    "ERROR ID",
                    errorId,
                    isDevEnvironment() ? "Development environment active" : "Report this ID if the issue persists",
                    null,
                    errorId
            ));
        }

        return new S2C_PacketFancyLoggerToast(
                S2C_PacketFancyLoggerToast.ToastKind.EXCEPTION,
                signature,
                IssueSeverity.ERROR,
                DEFAULT_BRAND + " EXCEPTION",
                comment,
                compactSummary,
                List.copyOf(entries)
        );
    }

    private static void sendExceptionToast(ServerPlayer player, Exception e, String errorId, @Nullable StackTraceElement trace) {
        S2C_PacketFancyLoggerToast packet = buildExceptionToastPacket(e, errorId, trace);
        PacketDistributor.sendToPlayer(player, packet);
    }

    private static void broadcastExceptionToastToOperators(Exception e, String errorId, @Nullable StackTraceElement trace) {
        S2C_PacketFancyLoggerToast packet = buildExceptionToastPacket(e, errorId, trace);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (sp.hasPermissions(2)) {
                    PacketDistributor.sendToPlayer(sp, packet);
                }
            }
        } else {
            S2C_PacketFancyLoggerToast.HnsClientToastBridge.applyOnClient(packet);
        }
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
            if (element.getClassName().startsWith("net.dndats.")) {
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
            HnScriptMod.LOGGER.warn("This method should only be used in development environments.");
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

    /**
     * Records a datapack loading or validation error.
     *
     * @param category The issue category (e.g., "PRESET", "MOVE").
     * @param fileId The affected file identifier or ResourceLocation string.
     * @param message Explanation of the failure.
     * @param suggestion Recommended resolution step.
     */
    public static void recordDatapackError(String category, String fileId, String message, @Nullable String suggestion) {
        recordDatapackIssue(new DatapackIssue(IssueSeverity.ERROR, category, fileId, message, suggestion));
    }

    /**
     * Records a datapack loading or validation warning.
     *
     * @param category The issue category (e.g., "PRESET", "MOVE").
     * @param fileId The affected file identifier or ResourceLocation string.
     * @param message Explanation of the warning.
     * @param suggestion Recommended resolution step.
     */
    public static void recordDatapackWarn(String category, String fileId, String message, @Nullable String suggestion) {
        recordDatapackIssue(new DatapackIssue(IssueSeverity.WARN, category, fileId, message, suggestion));
    }

    /**
     * Adds an issue to the pending diagnostics queue.
     *
     * @param issue The issue to record.
     */
    public static void recordDatapackIssue(DatapackIssue issue) {
        if (issue != null) {
            pendingDatapackIssues.add(issue);
        }
    }

    /**
     * Formats a collection of datapack diagnostic issues into a decorated ASCII box.
     *
     * @param issues The list of issues to display.
     * @return Formatted multi-line string representing the diagnostic report.
     */
    public static String formatDatapackReportBox(List<DatapackIssue> issues) {
        String comment = getRandomWittyComment();
        StringBuilder sb = new StringBuilder("\n");
        sb.append("+================================================================================+\n");
        sb.append("|  (!) HNSCRIPT - DATAPACK DIAGNOSTICS                                           |\n");
        sb.append("+================================================================================+\n");
        sb.append("|  // \"").append(comment).append("\"\n");
        sb.append("|\n");
        sb.append("|  Found ").append(issues.size()).append(" datapack issue(s) during validation:\n");
        sb.append("|\n");

        for (DatapackIssue issue : issues) {
            sb.append("|  [").append(issue.severity()).append("] [").append(issue.category()).append("] ").append(issue.fileId()).append("\n");
            sb.append("|    -> ").append(issue.message()).append("\n");
            if (issue.suggestion() != null && !issue.suggestion().isBlank()) {
                sb.append("|    -> Suggestion: ").append(issue.suggestion()).append("\n");
            }
            sb.append("|\n");
        }
        sb.append("+================================================================================+");
        return sb.toString();
    }

    /**
     * Returns whether any pending datapack validation issues have not yet been flushed.
     */
    public static boolean hasPendingDatapackIssues() {
        return !pendingDatapackIssues.isEmpty();
    }

    /**
     * Flushes all queued datapack validation issues, printing a consolidated diagnostic box
     * to the server console and notifying the triggering player if they are an operator.
     *
     * @param player Optional player who triggered the reload.
     */
    public static void flushDatapackDiagnostics(@Nullable Player player) {
        if (pendingDatapackIssues.isEmpty()) {
            lastReportedIssues = List.of();
            return;
        }

        List<DatapackIssue> issues = new ArrayList<>(pendingDatapackIssues);
        pendingDatapackIssues.clear();
        lastReportedIssues = Collections.unmodifiableList(issues);

        String reportBox = formatDatapackReportBox(issues);

        boolean hasErrors = issues.stream().anyMatch(i -> i.severity() == IssueSeverity.ERROR);
        if (hasErrors) {
            HnScriptMod.LOGGER.error(reportBox);
        } else {
            HnScriptMod.LOGGER.warn(reportBox);
        }

        if (player instanceof ServerPlayer sp && sp.hasPermissions(2)) {
            sendDatapackReportToast(sp, issues, hasErrors);
        } else if (player == null) {
            broadcastDatapackReportToastToOperators(issues, hasErrors);
        }
    }

    /**
     * Returns an unmodifiable snapshot of the issues reported in the last diagnostics flush.
     */
    public static List<DatapackIssue> getLastReportedIssues() {
        return lastReportedIssues;
    }

    /**
     * Notifies an operator upon connection or synchronization if issues were detected
     * during the last datapack reload.
     *
     * @param player The player to notify.
     */
    public static void notifyOperatorIfIssues(Player player) {
        if (!lastReportedIssues.isEmpty() && player instanceof ServerPlayer sp && sp.hasPermissions(2)) {
            boolean hasErrors = lastReportedIssues.stream().anyMatch(i -> i.severity() == IssueSeverity.ERROR);
            sendDatapackReportToast(sp, lastReportedIssues, hasErrors);
        }
    }

    private static S2C_PacketFancyLoggerToast buildDatapackReportToastPacket(List<DatapackIssue> issues, boolean hasErrors) {
        long errorCount = issues.stream().filter(i -> i.severity() == IssueSeverity.ERROR).count();
        long warnCount = issues.stream().filter(i -> i.severity() == IssueSeverity.WARN).count();

        StringBuilder summary = new StringBuilder();
        summary.append(issues.size()).append(issues.size() == 1 ? " issue (" : " issues (");
        if (errorCount > 0) {
            summary.append(errorCount).append(" ERR");
            if (warnCount > 0) {
                summary.append(", ");
            }
        }
        if (warnCount > 0) {
            summary.append(warnCount).append(" WARN");
        }
        if (errorCount == 0 && warnCount == 0) {
            summary.append("INFO");
        }
        summary.append(")");

        List<S2C_PacketFancyLoggerToast.ToastEntry> entries = new ArrayList<>(issues.size());
        for (DatapackIssue issue : issues) {
            String copyStr = "[" + issue.severity() + "] [" + issue.category() + "] " + issue.fileId() + " -> " + issue.message();
            entries.add(new S2C_PacketFancyLoggerToast.ToastEntry(
                    issue.severity(),
                    issue.category(),
                    issue.fileId(),
                    issue.message(),
                    issue.suggestion(),
                    copyStr
            ));
        }

        return new S2C_PacketFancyLoggerToast(
                S2C_PacketFancyLoggerToast.ToastKind.DATAPACK_REPORT,
                "DATAPACK_REPORT",
                hasErrors ? IssueSeverity.ERROR : IssueSeverity.WARN,
                DEFAULT_BRAND + " DIAGNOSTICS",
                getRandomWittyComment(),
                summary.toString(),
                List.copyOf(entries)
        );
    }

    private static void sendDatapackReportToast(ServerPlayer player, List<DatapackIssue> issues, boolean hasErrors) {
        PacketDistributor.sendToPlayer(player, buildDatapackReportToastPacket(issues, hasErrors));
    }

    private static void broadcastDatapackReportToastToOperators(List<DatapackIssue> issues, boolean hasErrors) {
        S2C_PacketFancyLoggerToast packet = buildDatapackReportToastPacket(issues, hasErrors);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (sp.hasPermissions(2)) {
                    PacketDistributor.sendToPlayer(sp, packet);
                }
            }
        } else {
            S2C_PacketFancyLoggerToast.HnsClientToastBridge.applyOnClient(packet);
        }
    }
}