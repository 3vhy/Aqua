package dev.aqua.client.registry;

import dev.aqua.client.module.Module;

import java.util.List;

/** Modules for the phone network (calls, messages, friends). */
public final class SocialModules {
    private SocialModules() {}

    public static void add(List<Module> m) {
        dev.aqua.client.social.SocialClient.init();
        m.add(new dev.aqua.client.social.CallsModule());
        m.add(new dev.aqua.client.social.CallWidget());
    }
}
