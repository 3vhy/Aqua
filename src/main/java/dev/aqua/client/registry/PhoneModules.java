package dev.aqua.client.registry;

import dev.aqua.client.module.Module;

import java.util.List;

/** Modules for phone, apps and the browser. */
public final class PhoneModules {
    private PhoneModules() {}

    public static void add(List<Module> m) {
        m.add(new dev.aqua.client.phone.PhoneModule());
        dev.aqua.client.web.WebBrowserModule.addTo(m);
    }
}
