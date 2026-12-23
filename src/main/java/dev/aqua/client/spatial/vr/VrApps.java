package dev.aqua.client.spatial.vr;

import dev.aqua.client.gui.Menus;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.render.Icon;
import dev.aqua.client.spatial.ScreenContent;
import dev.aqua.client.spatial.SpatialStore;
import dev.aqua.client.spatial.vr.app.FriendsContent;
import dev.aqua.client.spatial.vr.app.MusicContent;
import dev.aqua.client.spatial.vr.app.PhoneContent;
import dev.aqua.client.spatial.vr.app.PhotosContent;
import dev.aqua.client.spatial.vr.app.WebContent;
import dev.aqua.client.spatial.vr.app.WorldContent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.option.OptionsScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The apps the home offers. Only what can be opened is listed. */
public final class VrApps {
    /** Phone apps that the home has its own, larger version of. */
    private static final Set<String> OWN = Set.of("browser", "web", "music", "photos", "gallery", "friends", "clock", "settings");
    private static final List<VrApp> BASE = new ArrayList<>();

    static {
        BASE.add(new VrApp("web", "Browser", Icon.GLOBE, 0xFF3FA9FF, 0xFF0A5FE0, () -> new WebContent(WebContent.HOME, false), null));
        BASE.add(new VrApp("cinema", "Cinema", Icon.PLAY, 0xFFFF6A5E, 0xFFD92A3C, () -> new WebContent(WebContent.VIDEOS, true), null));
        BASE.add(new VrApp("menu", "Aqua Menu", Icon.DROP, 0xFF5FD4FF, 0xFF1B8FE6, () -> new ScreenContent(Menus.create(null), "menu"), null));
        BASE.add(new VrApp("music", "Music", Icon.NOTE, 0xFFFF7FA8, 0xFFE8336B, MusicContent::new, null));
        BASE.add(new VrApp("photos", "Photos", Icon.CAMERA, 0xFFFFC65C, 0xFFF08A24, PhotosContent::new, null));
        BASE.add(new VrApp("world", "World", Icon.CLOCK, 0xFF59D9A4, 0xFF159A6E, WorldContent::new, null));
        BASE.add(new VrApp("friends", "Friends", Icon.USER, 0xFF8FA6FF, 0xFF4B63E0, FriendsContent::new, null));
        BASE.add(new VrApp("options", "Options", Icon.GEAR, 0xFFA9B4C2, 0xFF66717F,
                () -> new ScreenContent(new OptionsScreen(null, MinecraftClient.getInstance().options), "options"), null));
    }

    private VrApps() {}

    static void init() {
        SpatialStore.maker("options", r -> new ScreenContent(new OptionsScreen(null, MinecraftClient.getInstance().options), "options"));
        SpatialStore.maker("web", r -> new WebContent(r, false));
        SpatialStore.maker("cinema", r -> new WebContent(r, true));
        SpatialStore.maker("music", r -> new MusicContent());
        SpatialStore.maker("photos", r -> new PhotosContent());
        SpatialStore.maker("world", r -> new WorldContent());
        SpatialStore.maker("friends", r -> new FriendsContent());
        SpatialStore.maker("phone", r -> {
            PhoneApp a = PhoneApps.byId(r);
            return a == null ? null : new PhoneContent(a);
        });
    }

    /** Lets another part of Aqua add an app to the home (before {@link #list}'s phone apps). */
    public static void register(VrApp app) {
        BASE.removeIf(a -> a.id().equals(app.id()));
        BASE.add(app);
    }

    public static List<VrApp> list() {
        List<VrApp> out = new ArrayList<>(BASE);
        for (PhoneApp p : PhoneApps.all()) {
            if (!OWN.contains(p.id())) {
                out.add(new VrApp("phone." + p.id(), p.name(), Icon.GRID, 0xFF66717F, 0xFF39414C, () -> new PhoneContent(p), p));
            }
        }
        return out;
    }

    public static VrApp byId(String id) {
        for (VrApp a : list()) {
            if (a.id().equals(id)) {
                return a;
            }
        }
        return null;
    }
}
