package dev.powerroulette.client.test;

import dev.powerroulette.effect.Effect;
import dev.powerroulette.effect.Effects;
import dev.powerroulette.effect.Roulette;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * Automated visual check, only run by the GitHub "visual test" job (never in normal play).
 * Starts the roulette in a real game, forces some powers and curses and takes screenshots.
 */
public class RouletteGameTest implements FabricClientGameTest {

    private static ServerPlayerEntity player(MinecraftServer server) {
        return server.getPlayerManager().getPlayerList().get(0);
    }

    private static void place(TestSingleplayerContext sp, int x, float yaw, float pitch) {
        sp.getServer().runOnServer(server -> {
            ServerPlayerEntity p = player(server);
            ServerWorld w = (ServerWorld) p.getEntityWorld();
            w.getChunk(x >> 4, 0);
            int y = w.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, 0);
            p.teleport(w, x + 0.5, y, 0.5, java.util.Set.of(), yaw, pitch, false);
        });
    }

    private static void view(ClientGameTestContext ctx, Perspective perspective) {
        ctx.runOnClient(mc -> mc.options.setPerspective(perspective));
    }

    private static void husks(TestSingleplayerContext sp, int count, double dist) {
        sp.getServer().runOnServer(server -> {
            ServerPlayerEntity p = player(server);
            for (int i = 0; i < count; i++) {
                double a = (i - (count - 1) / 2.0) * 0.35;
                server.getCommandManager().parseAndExecute(server.getCommandSource(),
                        String.format("summon husk %.1f %.1f %.1f {PersistenceRequired:1b}", p.getX() + Math.sin(a) * dist, p.getY(), p.getZ() + Math.cos(a) * dist));
            }
        });
    }

    /** Force a power/curse: screenshot the reel half way, the reveal, and the effect a bit later. */
    private static void roll(ClientGameTestContext ctx, TestSingleplayerContext sp, int x, String id, Perspective view, int husks,
                             boolean useAbility, String name) {
        sp.getServer().runOnServer(server -> {
            dev.powerroulette.util.Scheduler.clear();
            dev.powerroulette.fx.Vfx.clearAll();
        });
        place(sp, x, 0, 8);
        sp.getClientWorld().waitForChunksRender();
        if (husks > 0) husks(sp, husks, 12);
        view(ctx, view);
        ctx.waitTicks(4);
        sp.getServer().runOnServer(server -> Roulette.reroll(player(server), Effects.get(id)));
        ctx.waitTicks(25);
        ctx.takeScreenshot(name + "_a_reel");
        ctx.waitTicks(Roulette.SPIN - 25 + 8);
        ctx.takeScreenshot(name + "_b_reveal");
        if (useAbility) {
            sp.getServer().runOnServer(server -> Roulette.useAbility(player(server)));
            ctx.waitTicks(30);
            ctx.takeScreenshot(name + "_c_ability");
        } else {
            ctx.waitTicks(40);
            ctx.takeScreenshot(name + "_c_after");
        }
        sp.getServer().runCommand("kill @e[type=husk]");
        view(ctx, Perspective.FIRST_PERSON);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.runOnClient(mc -> {
            mc.options.getViewDistance().setValue(5);
            mc.options.getSimulationDistance().setValue(5);
        });
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getClientWorld().waitForChunksRender();
            sp.getServer().runCommand("time set noon");
            sp.getServer().runCommand("weather clear");
            sp.getServer().runCommand("gamemode creative @a");
            place(sp, 0, 0, 8);
            ctx.waitTicks(10);
            ctx.setScreen(() -> null);

            System.out.println("ROULETTE_TEST effects=" + Effects.count());
            for (Effect e : Effects.all()) System.out.println("ROULETTE_TEST effect " + e.id + " " + e.tier);

            // the start: charge-up, countdown, reel, first reveal
            sp.getServer().runOnServer(server -> Roulette.start(player(server)));
            ctx.waitTicks(20);
            ctx.takeScreenshot("00_start");
            ctx.waitTicks(Roulette.CHARGE - 10);
            ctx.takeScreenshot("01_countdown");
            ctx.waitTicks(30);
            ctx.takeScreenshot("02_reel");
            ctx.waitTicks(40);
            ctx.takeScreenshot("03_first_reveal");
            ctx.waitTicks(80);
            ctx.takeScreenshot("04_hud");

            int x = 200;
            roll(ctx, sp, x += 160, "god_mode", Perspective.THIRD_PERSON_BACK, 0, false, "10_god_mode");
            roll(ctx, sp, x += 160, "black_hole", Perspective.FIRST_PERSON, 6, true, "11_black_hole");
            roll(ctx, sp, x += 160, "meteor_storm", Perspective.FIRST_PERSON, 5, true, "12_meteor_storm");
            roll(ctx, sp, x += 160, "storm_caller", Perspective.FIRST_PERSON, 5, true, "13_storm_caller");
            roll(ctx, sp, x += 160, "giant", Perspective.THIRD_PERSON_BACK, 0, false, "14_giant");
            roll(ctx, sp, x += 160, "time_stop", Perspective.THIRD_PERSON_BACK, 6, false, "15_time_stop");
            roll(ctx, sp, x += 160, "swift_feet", Perspective.THIRD_PERSON_BACK, 0, false, "16_swift_feet");
            roll(ctx, sp, x += 160, "one_heart", Perspective.THIRD_PERSON_BACK, 0, false, "20_one_heart");
            roll(ctx, sp, x += 160, "tiny", Perspective.THIRD_PERSON_BACK, 0, false, "21_tiny");
            roll(ctx, sp, x += 160, "lightning_magnet", Perspective.THIRD_PERSON_BACK, 0, false, "22_lightning_magnet");
            roll(ctx, sp, x += 160, "hiccups", Perspective.THIRD_PERSON_BACK, 0, false, "23_hiccups");

            // the swap animation from a curse to the next roll, the countdown in the HUD
            sp.getServer().runOnServer(server -> System.out.println("ROULETTE_TEST current=" + (Roulette.current(player(server)) == null ? "none" : Roulette.current(player(server)).id)));
            sp.getServer().runCommand("roulette interval 10");
            ctx.waitTicks(10);
            ctx.takeScreenshot("30_interval_hud");
            sp.getServer().runOnServer(server -> System.out.println("ROULETTE_TEST ticksLeft=" + Roulette.ticksLeft(player(server))));
            ctx.waitTicks(215);
            ctx.takeScreenshot("31_after_auto_swap");
            sp.getServer().runOnServer(server -> {
                Effect e = Roulette.current(player(server));
                System.out.println("ROULETTE_TEST auto_swap current=" + (e == null ? "spinning" : e.id) + " rolls=" + Roulette.rolls(player(server)));
            });
            sp.getServer().runOnServer(server -> Roulette.stop(player(server)));
            ctx.waitTicks(10);
            ctx.takeScreenshot("32_stopped");
        }
    }
}
