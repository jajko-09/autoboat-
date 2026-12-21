package pl.autoboat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

public class AutoBoatClient implements ClientModInitializer {
    private static KeyBinding toggleKey;
    private static boolean enabled = false;

    private static final double LOOK_AHEAD = 4.5;
    private static final float TURN_STEP = 3.5F;
    private static final float SIDE_ANGLE = 32.0F;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.autoboat.toggle",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_B,
                "category.autoboat"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(AutoBoatClient::tick);
    }

    private static void tick(MinecraftClient client) {
        while (toggleKey.wasPressed()) {
            enabled = !enabled;
            if (client.player != null) {
                client.player.sendMessage(
                        Text.literal("AutoBoat: " + (enabled ? "WŁĄCZONY" : "WYŁĄCZONY")),
                        true
                );
            }
        }

        if (!enabled || client.player == null || client.world == null) {
            return;
        }

        if (!(client.player.getVehicle() instanceof AbstractBoatEntity boat)) {
            return;
        }

        float yaw = boat.getYaw();

        // Sprawdź drogę przed łódką. Gdy jest wolna, płyń prosto.
        if (isPathClear(client, boat, yaw, LOOK_AHEAD)) {
            boat.setInputs(false, false, true, false);
            return;
        }

        // Przeszkoda przed łódką: sprawdź lewą i prawą stronę.
        boolean leftClear = isPathClear(client, boat, yaw + SIDE_ANGLE, LOOK_AHEAD);
        boolean rightClear = isPathClear(client, boat, yaw - SIDE_ANGLE, LOOK_AHEAD);

        if (leftClear && !rightClear) {
            boat.setYaw(yaw + TURN_STEP);
        } else if (rightClear && !leftClear) {
            boat.setYaw(yaw - TURN_STEP);
        } else if (leftClear) {
            // Obie strony są wolne: wybierz lewą.
            boat.setYaw(yaw + TURN_STEP);
        } else if (rightClear) {
            boat.setYaw(yaw - TURN_STEP);
        } else {
            // Wąski zakręt: powoli obracaj w lewo i kontynuuj napęd.
            boat.setYaw(yaw + TURN_STEP);
        }

        boat.setInputs(false, false, true, false);
    }

    private static boolean isPathClear(MinecraftClient client, AbstractBoatEntity boat,
                                       float yaw, double distance) {
        double radians = Math.toRadians(yaw);
        double dx = -Math.sin(radians);
        double dz = Math.cos(radians);

        Vec3d start = boat.getPos().add(0.0, 0.45, 0.0);
        Vec3d end = start.add(dx * distance, 0.0, dz * distance);

        BlockHitResult hit = client.world.raycast(new RaycastContext(
                start,
                end,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                boat
        ));

        return hit.getType() == HitResult.Type.MISS;
    }
}
