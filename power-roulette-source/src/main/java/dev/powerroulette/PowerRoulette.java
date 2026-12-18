package dev.powerroulette;

import dev.powerroulette.effect.Effects;
import dev.powerroulette.effect.Hooks;
import dev.powerroulette.effect.Roulette;
import dev.powerroulette.effect.RouletteData;
import dev.powerroulette.fx.FxItems;
import dev.powerroulette.fx.Vfx;
import dev.powerroulette.net.Net;
import dev.powerroulette.util.Scheduler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PowerRoulette implements ModInitializer {

    public static final String MOD_ID = "powerroulette";
    public static final Logger LOG = LoggerFactory.getLogger("Power Roulette");

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Config.load();
        RouletteData.init();
        FxItems.init();
        Net.initCommon();
        Net.initServerReceivers();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                RouletteCommands.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Scheduler.tick();
            Vfx.tick();
            Roulette.tick(server);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Roulette.onJoin(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> Roulette.onLeave(handler.getPlayer()));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Roulette.onRespawn(newPlayer));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(Hooks::allowDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) ->
                Hooks.afterDamage(entity, source, damage));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> Hooks.allowDeath(entity));

        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            Vfx.onEntityLoad(entity);
            Hooks.onEntityLoad(entity);
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Roulette.onServerStopping(server);
            Scheduler.clear();
            Vfx.clearAll();
        });

        LOG.info("Power Roulette loaded with {} powers and curses.", Effects.count());
    }
}
