package dev.powerroulette.client;

import dev.powerroulette.PowerRoulette;
import dev.powerroulette.effect.Effect;
import dev.powerroulette.net.DoubleJumpC2S;
import dev.powerroulette.net.ShakeS2C;
import dev.powerroulette.net.SpinS2C;
import dev.powerroulette.net.StateS2C;
import dev.powerroulette.net.UsePowerC2S;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public final class PowerRouletteClient implements ClientModInitializer {

    private static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(PowerRoulette.id("roulette"));

    public static KeyBinding abilityKey;

    private static boolean jumpWasDown;
    private static boolean usedDoubleJump;
    private static int airTicks;

    @Override
    public void onInitializeClient() {
        abilityKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.powerroulette.ability", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));

        ClientPlayNetworking.registerGlobalReceiver(StateS2C.ID, (payload, context) -> ClientRoulette.apply(payload));
        ClientPlayNetworking.registerGlobalReceiver(SpinS2C.ID, (payload, context) ->
                ClientRoulette.startSpin(payload.resultId(), payload.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(ShakeS2C.ID, (payload, context) -> CameraShake.start(payload.strength(), payload.ticks()));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientRoulette.reset());

        ClientTickEvents.END_CLIENT_TICK.register(PowerRouletteClient::onTick);

        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, PowerRoulette.id("roulette_hud"), RouletteHud::render);
    }

    private static void onTick(MinecraftClient client) {
        ClientRoulette.tick();
        CameraShake.tick();
        ClientPlayerEntity player = client.player;
        if (player == null) return;

        while (abilityKey.wasPressed()) {
            Effect e = ClientRoulette.current;
            if (client.currentScreen == null && e != null && e.ability != null) {
                ClientPlayNetworking.send(UsePowerC2S.INSTANCE);
            }
        }

        // ---- Double Jump power
        Effect e = ClientRoulette.current;
        boolean jumpDown = client.options.jumpKey.isPressed() && client.currentScreen == null;
        if (player.isOnGround() || player.isClimbing() || player.isTouchingWater()) {
            usedDoubleJump = false;
            airTicks = 0;
        } else {
            airTicks++;
        }
        if (jumpDown && !jumpWasDown && !player.isOnGround() && !usedDoubleJump && airTicks > 2
                && !player.getAbilities().flying && e != null && e.flags.contains(Effect.Flag.DOUBLE_JUMP)) {
            usedDoubleJump = true;
            Vec3d v = player.getVelocity();
            Vec3d look = player.getRotationVector();
            Vec3d flat = new Vec3d(look.x, 0, look.z);
            if (flat.lengthSquared() > 1e-4) flat = flat.normalize();
            player.setVelocity(v.x * 0.6 + flat.x * 0.35, 0.62, v.z * 0.6 + flat.z * 0.35);
            player.fallDistance = 0;
            ClientPlayNetworking.send(DoubleJumpC2S.INSTANCE);
        }
        jumpWasDown = jumpDown;
    }
}
