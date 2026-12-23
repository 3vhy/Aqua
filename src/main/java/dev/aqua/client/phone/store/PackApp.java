package dev.aqua.client.phone.store;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.web.WebApp;
import dev.aqua.client.phone.web.WebPane;
import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;

/** An installed web app: its own files in a page that cannot reach the internet. */
public final class PackApp extends WebApp {
    final Pack pack;
    final Path zip;
    @Nullable private PackServer server;
    private boolean starting, wanted;
    private String problem = "";

    PackApp(Pack pack, Path zip) {
        super(Pack.appId(pack.id), pack.name, pack.top, pack.bottom, pack.dark);
        this.pack = pack;
        this.zip = zip;
    }

    @Override
    protected boolean site() {
        return false;
    }

    @Override
    public void drawIcon(DrawContext ctx, float x, float y, float size, float alpha) {
        PackIcon.draw(ctx, pack.id, pack.top, pack.bottom, x, y, size, alpha);
    }

    @Override
    public void onOpen() {
        wanted = true;
        if (server != null || starting) {
            return;
        }
        starting = true;
        problem = "";
        Store.WORK.execute(() -> {
            PackServer s = null;
            String why = "";
            try {
                s = new PackServer(Pack.read(zip));
            } catch (IOException e) {
                why = e.getMessage() == null ? "Its file cannot be read" : e.getMessage();
            }
            PackServer made = s;
            String text = why;
            net.minecraft.client.MinecraftClient.getInstance().execute(() -> {
                starting = false;
                problem = text;
                if (made != null && wanted && PhoneApps.byId(id()) == this) {
                    server = made;
                    url = made.url();
                    pane.navigate(url);
                } else if (made != null) {
                    made.close();
                }
            });
        });
    }

    @Override
    protected void draw(Ui u) {
        if (server == null) {
            u.fill(u.bg);
            if (problem.isEmpty()) {
                WebPane.spinner(u, u.w / 2, u.h / 2, 15, u.text2);
                if (!starting) {
                    onOpen();
                }
            } else {
                u.empty(Icon.BOX, "This app cannot be opened", problem, u.h / 2);
            }
            return;
        }
        super.draw(u);
        // The page may only show its own files. Should it lead anywhere else, start it again.
        if (pane.live() && !pane.url().startsWith(server.origin())) {
            pane.close();
            pane.navigate(url);
            u.toast("This app may not open other pages");
        }
    }

    @Override
    public boolean back() {
        if (menu) {
            menu = false;
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        wanted = false;
        super.onClose();
        if (server != null) {
            server.close();
            server = null;
        }
    }
}
