package net.dndats.hackersandslashers.client.effects.vfx;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.dndats.hackersandslashers.client.effects.vfx.impl.HitStopBlurVfx;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Client-side debug command for visual effects playback and game feel testing.
 * Command usage: /hns testvfx <motion_blur|speedlines|clear> [args...]
 */
@OnlyIn(Dist.CLIENT)
public class VisualEffectCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("hns")
                .then(Commands.literal("testvfx")
                    .then(Commands.literal("motion_blur")
                        .executes(ctx -> playMotionBlur(ctx, 10, 1.0f))
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 100))
                            .executes(ctx -> playMotionBlur(ctx, IntegerArgumentType.getInteger(ctx, "ticks"), 1.0f))
                            .then(Commands.argument("intensity", FloatArgumentType.floatArg(0.1f, 5.0f))
                                .executes(ctx -> playMotionBlur(ctx, IntegerArgumentType.getInteger(ctx, "ticks"), FloatArgumentType.getFloat(ctx, "intensity"))))))
                    .then(Commands.literal("speedlines")
                        .executes(ctx -> playSpeedLines(ctx, 20))
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 200))
                            .executes(ctx -> playSpeedLines(ctx, IntegerArgumentType.getInteger(ctx, "ticks")))))
                    .then(Commands.literal("clear")
                        .executes(VisualEffectCommand::clearVfx))
                )
        );
    }

    private static int playMotionBlur(CommandContext<CommandSourceStack> ctx, int ticks, float intensity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            VisualEffectsManager.clearById(HitStopBlurVfx.ID);
            VisualEffectsManager.spawn(new HitStopBlurVfx(mc.player, null, ticks, intensity));
            net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.info("[HnS VFX] Spawned motion_blur test: ticks={}, intensity={}", ticks, intensity);
            ctx.getSource().sendSuccess(() -> Component.literal("§a[HnS VFX]§r Triggered motion_blur (" + ticks + " ticks, " + intensity + "x intensity)"), false);
        }
        return 1;
    }

    private static int playSpeedLines(CommandContext<CommandSourceStack> ctx, int ticks) {
        VisualEffectsManager.triggerSpeedLines(ticks);
        ctx.getSource().sendSuccess(() -> Component.literal("§a[HnS VFX]§r Triggered speedlines (" + ticks + " ticks)"), false);
        return 1;
    }

    private static int clearVfx(CommandContext<CommandSourceStack> ctx) {
        VisualEffectsManager.clear();
        ctx.getSource().sendSuccess(() -> Component.literal("§e[HnS VFX]§r Cleared all active visual effects."), false);
        return 1;
    }
}

