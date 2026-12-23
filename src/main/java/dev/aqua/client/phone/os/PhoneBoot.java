package dev.aqua.client.phone.os;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.social.ui.SocialApp;
import dev.aqua.client.phone.apps.BuiltIn;
import dev.aqua.client.phone.hand.PhoneHandFeature;
import dev.aqua.client.render.surface.SurfaceQueue;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.render.entity.PlayerEntityRenderer;

/** Hooks the phone into the game. */
public final class PhoneBoot {
    private PhoneBoot() {}

    public static void start() {
        SurfaceQueue.beforeWorld("phone", PhoneOs.get()::frame);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerEntityRenderer<?> p) {
                helper.register(new PhoneHandFeature(p));
            }
        });
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            BuiltIn.register();
            PhoneApps.loadAddons();
            SocialApp.insets = () -> new float[]{PhoneOs.get().insetTop(), PhoneOs.get().insetBottom()};
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            BuiltIn.tick();
            PhoneOs.get().tick();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> PhoneOs.get().stop());
    }
}
