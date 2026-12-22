package dev.aqua.client.phone;

import dev.aqua.client.util.Problems;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** The apps installed on the Aqua phone, in home-screen order. */
public final class PhoneApps {
    private static final Map<String, PhoneApp> APPS = new LinkedHashMap<>();

    private PhoneApps() {}

    public static void register(PhoneApp app) {
        APPS.put(app.id(), app);
    }

    public static void unregister(String id) {
        APPS.remove(id);
    }

    @Nullable
    public static PhoneApp byId(String id) {
        return APPS.get(id);
    }

    public static Collection<PhoneApp> all() {
        return Collections.unmodifiableCollection(APPS.values());
    }

    /** Loads the apps of other mods; one that fails is reported and skipped. */
    public static void loadAddons() {
        for (var c : FabricLoader.getInstance().getEntrypointContainers("aqua:phone", PhoneAddon.class)) {
            try {
                c.getEntrypoint().registerApps();
            } catch (Throwable t) {
                Problems.report("Phone apps of " + c.getProvider().getMetadata().getId() + " failed to load", t);
            }
        }
    }
}
