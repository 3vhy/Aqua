package dev.aqua.client.gui;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.gui.home.HomeKit;
import dev.aqua.client.gui.home.Letters;
import dev.aqua.client.gui.home.Night;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Aqua's title screen, in the monochrome night style: a black-and-white Minecraft landscape with a
 * square moon, big extruded AQUA letters standing in the grass and a tiny you running across them;
 * your face and a greeting top left, the clock and date top right, the menu as a plain list on the
 * left, and Language, Accessibility and the version in the corner. Nothing is a mock-up: every entry
 * opens the real screen. Moving the mouse tilts the scene a little (parallax).
 *
 * <p>It extends {@link TitleScreen}, so code that checks for the title screen keeps working.
 */
public final class AquaTitleScreen extends TitleScreen {
    /** One-shot request to show the vanilla title screen (consumed by the screen-swap mixin). */
    public static boolean vanillaRequested;

    private final HomeKit kit = new HomeKit();
    private final HomeKit.Accounts accounts = new HomeKit.Accounts();
    private final Letters letters = new Letters(true, 1f);
    private float parX, parY;
    private long lastFrame = System.nanoTime();
    private static final String[] LINKS = {"Language", "Accessibility", "Vanilla menu"};

    public AquaTitleScreen() {
        super(false, null);
    }

    /** The menu entries, in order (used by the in-game tests too). */
    public List<HomeKit.Item> items() {
        List<HomeKit.Item> l = new ArrayList<>();
        l.add(new HomeKit.Item("Singleplayer", Icon.PERSON, () -> client.setScreen(new SelectWorldScreen(this))));
        l.add(new HomeKit.Item("Multiplayer", Icon.GLOBE, () -> {
            if (!client.isMultiplayerEnabled()) {
                Aqua.notifications().warn("Multiplayer", "Multiplayer is disabled for this account");
                return;
            }
            client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
        }));
        l.add(new HomeKit.Item("Accounts", Icon.USER, () -> accounts.open = true));
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) {
            l.add(new HomeKit.Item("Mods", Icon.BOX, () -> client.setScreen(dev.aqua.client.compat.ModMenuIntegration.modsScreen(this))));
        }
        l.add(new HomeKit.Item("Options", Icon.GEAR, () -> client.setScreen(new OptionsScreen(this, client.options))));
        l.add(new HomeKit.Item("Quit", Icon.POWER, () -> client.scheduleStop()));
        return l;
    }

    private void link(int i) {
        switch (i) {
            case 0 -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager()));
            case 1 -> client.setScreen(new AccessibilityOptionsScreen(this, client.options));
            case 2 -> {
                vanillaRequested = true;
                client.setScreen(new TitleScreen(false, null));
            }
            default -> {
            }
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        // Aqua draws its own controls; vanilla title widgets are intentionally not added.
    }

    @Override
    public void tick() {
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        UiSettings.TitleBackground bg = Aqua.ui() != null ? Aqua.ui().titleBackground.get() : UiSettings.TitleBackground.NIGHT;
        switch (bg) {
            case FLAT -> ctx.fill(0, 0, width, height, 0xFF0B0B0D);
            case PANORAMA -> {
                renderPanoramaBackground(ctx, delta);
                ctx.fill(0, 0, width, height, 0x99000000);
            }
            default -> {
                float t = kit.since();
                Night.draw(ctx, width, height, parX, parY, t, 1f);
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // Mouse parallax, eased with a frame-rate independent half-life.
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        float tx = width > 0 ? (mouseX / (float) width - 0.5f) * 2f : 0f;
        float ty = height > 0 ? (mouseY / (float) height - 0.5f) * 2f : 0f;
        float ease = 1f - (float) Math.pow(0.5, dt / 0.25);
        parX += (tx - parX) * ease;
        parY += (ty - parY) * ease;

        // The game draws renderBackground() just before render().
        boolean night = Aqua.ui() == null || Aqua.ui().titleBackground.get() == UiSettings.TitleBackground.NIGHT;
        float t = kit.since();
        float w = width, h = height;
        if (night) {
            letters.draw(ctx, w, h, w * 0.64f, parX, parY, 1f);
            Night.dust(ctx, w, h, parX, parY, t, 1f);
            Night.vignette(ctx, w, h, 1f);
        } else {
            letters.draw(ctx, w, h, w * 0.64f, parX * 0.3f, parY * 0.3f, 1f);
        }
        boolean blocked = accounts.open;
        int mx = blocked ? -1000 : mouseX, my = blocked ? -1000 : mouseY;
        kit.header(ctx, w, h, mx, my, 1f);
        kit.nav(ctx, items(), h, mx, my, 1f);
        kit.links(ctx, LINKS, h, mx, my, 1f);
        String who = client.getSession().getUsername();
        kit.version(ctx, h, "Minecraft " + SharedConstants.getGameVersion().name() + "  ·  Aqua " + Aqua.VERSION
                + (who.isEmpty() ? "" : "  ·  " + who), 1f);
        if (letters.anyAway()) {
            HomeKit.pill(ctx, "Recall letters", w, h, mx, my, 1f);
        }
        kit.ripples(ctx, h);
        accounts.draw(ctx, kit, w, h, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        kit.ripple(mx, my);
        if (accounts.click(mx, my, width, height)) {
            return true;
        }
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return true;
        }
        List<HomeKit.Item> items = items();
        int i = kit.hit(items, mx, my, height);
        if (i >= 0) {
            kit.run(items.get(i));
            return true;
        }
        if (kit.gearHit(mx, my, width, height)) {
            UiSounds.click(1f);
            client.setScreen(Menus.create(this));
            return true;
        }
        int l = kit.linkHit(LINKS, mx, my, height);
        if (l >= 0) {
            UiSounds.click(1f);
            link(l);
            return true;
        }
        if (letters.anyAway()) {
            float k = HomeKit.k(height);
            float tw = AquaFont.width("Recall letters", 7.5f * k, Weight.MEDIUM);
            float pw = tw + 20 * k, ph = 16 * k;
            float x = width - 9 * k - pw, y = height - 13 * k - ph;
            if (mx >= x && mx <= x + pw && my >= y && my <= y + ph) {
                UiSounds.click(1.1f);
                letters.recallAll();
                return true;
            }
        }
        if (letters.click(mx, my, width, height)) {
            UiSounds.click(0.7f);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (accounts.open) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                accounts.open = false;
            }
            return true;
        }
        kit.key(items(), input.key());
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        return true;
    }
}
