package dev.powerroulette;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.powerroulette.effect.Effect;
import dev.powerroulette.effect.Effects;
import dev.powerroulette.effect.Roulette;
import dev.powerroulette.effect.Tier;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/**
 * /roulette start                 - start rolling (a new power or curse every minute)
 * /roulette stop                  - stop (you lose what you have)
 * /roulette status                - what you have and how long until the next swap
 * /roulette list                  - every power and curse
 * /roulette interval &lt;seconds&gt;    - time between swaps (default 60)
 * /roulette chance &lt;percent&gt;      - chance of a super power instead of a curse (default 50)
 * /roulette blockdamage &lt;on&gt;      - meteors / explosions may break blocks
 * /roulette reroll                - (cheats) spin right now
 * /roulette force &lt;id&gt;            - (cheats) spin and land on a chosen power or curse
 */
public final class RouletteCommands {

    private RouletteCommands() {
    }

    private static List<String> ids() {
        List<String> out = new ArrayList<>();
        for (Effect e : Effects.all()) out.add(e.id);
        return out;
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("roulette")
                .then(CommandManager.literal("start").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    if (!Roulette.start(p)) {
                        ctx.getSource().sendError(Text.literal("The roulette is already running. Use /roulette stop to stop it."));
                        return 0;
                    }
                    return 1;
                }))
                .then(CommandManager.literal("stop").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    if (!Roulette.stop(p)) {
                        ctx.getSource().sendError(Text.literal("The roulette isn't running. Use /roulette start."));
                        return 0;
                    }
                    return 1;
                }))
                .then(CommandManager.literal("status").executes(ctx -> status(ctx.getSource().getPlayerOrThrow())))
                .then(CommandManager.literal("list").executes(ctx -> list(ctx.getSource().getPlayerOrThrow())))
                .then(CommandManager.literal("interval")
                        .then(CommandManager.argument("seconds", IntegerArgumentType.integer(10, 3600)).executes(ctx -> {
                            Config.get().intervalSeconds = IntegerArgumentType.getInteger(ctx, "seconds");
                            Config.save();
                            Roulette.onIntervalChanged(ctx.getSource().getServer());
                            ctx.getSource().sendFeedback(() -> Text.literal("Swaps now happen every " + Config.get().intervalSeconds + " seconds.")
                                    .formatted(Formatting.YELLOW), false);
                            return 1;
                        })))
                .then(CommandManager.literal("chance")
                        .then(CommandManager.argument("percent", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                            Config.get().goodChance = IntegerArgumentType.getInteger(ctx, "percent");
                            Config.save();
                            ctx.getSource().sendFeedback(() -> Text.literal(Config.get().goodChance + "% of rolls are super powers, "
                                    + (100 - Config.get().goodChance) + "% are curses.").formatted(Formatting.YELLOW), false);
                            return 1;
                        })))
                .then(CommandManager.literal("blockdamage")
                        .then(CommandManager.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                            boolean on = BoolArgumentType.getBool(ctx, "on");
                            Config.get().curseBlockDamage = on;
                            Config.get().powerBlockDamage = on;
                            Config.save();
                            ctx.getSource().sendFeedback(() -> Text.literal("Explosions from powers and curses " + (on ? "CAN" : "can NOT")
                                    + " break blocks.").formatted(Formatting.YELLOW), false);
                            return 1;
                        })))
                .then(CommandManager.literal("reroll")
                        .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            if (!Roulette.reroll(p, null)) {
                                ctx.getSource().sendError(Text.literal("Start the roulette first: /roulette start"));
                                return 0;
                            }
                            return 1;
                        }))
                .then(CommandManager.literal("force")
                        .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> CommandSource.suggestMatching(ids(), builder))
                                .executes(ctx -> force(ctx.getSource(), StringArgumentType.getString(ctx, "id"))))));
    }

    private static int force(ServerCommandSource source, String id) throws CommandSyntaxException {
        ServerPlayerEntity p = source.getPlayerOrThrow();
        Effect e = Effects.get(id);
        if (e == null) {
            source.sendError(Text.literal("Unknown power or curse: " + id + " (see /roulette list)"));
            return 0;
        }
        if (!Roulette.isActive(p)) Roulette.start(p);
        Roulette.reroll(p, e);
        return 1;
    }

    private static int status(ServerPlayerEntity p) {
        if (!Roulette.isActive(p)) {
            p.sendMessage(Text.literal("The roulette isn't running. Type /roulette start to begin.").formatted(Formatting.GRAY), false);
            return 0;
        }
        Effect e = Roulette.current(p);
        int secs = Math.max(0, Roulette.ticksLeft(p) - Roulette.SPIN) / 20;
        if (e == null) {
            p.sendMessage(Text.literal("The roulette is spinning...").formatted(Formatting.GOLD), false);
        } else {
            p.sendMessage(Text.literal(e.good() ? "Your super power: " : "Your curse: ").formatted(e.good() ? Formatting.GOLD : Formatting.DARK_RED)
                    .append(Text.literal(e.name).withColor(e.color))
                    .append(Text.literal(" [" + e.tier.label + "]").withColor(e.tier.color)), false);
            p.sendMessage(Text.literal("  " + e.description).formatted(Formatting.GRAY), false);
            p.sendMessage(Text.literal("  Next swap in " + secs + "s. Rolls so far: " + Roulette.rolls(p)).formatted(Formatting.GRAY), false);
        }
        return 1;
    }

    private static int list(ServerPlayerEntity p) {
        for (Tier t : Tier.values()) {
            List<Effect> list = Effects.of(t);
            if (list.isEmpty()) continue;
            p.sendMessage(Text.literal((t.good ? "\u2726 Super powers - " : "\u2620 Curses - ") + t.label + " (" + list.size() + ")")
                    .withColor(t.color).formatted(Formatting.BOLD), false);
            for (Effect e : list) {
                p.sendMessage(Text.literal("  " + e.name).withColor(e.color)
                        .append(Text.literal(" - " + e.description).formatted(Formatting.GRAY)), false);
            }
        }
        return 1;
    }
}
