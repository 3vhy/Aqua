package dev.aqua.client.stream.module;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.ScreenOverlay;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.stream.chat.ChatMessage;
import dev.aqua.client.stream.chat.ChatText;
import dev.aqua.client.stream.giveaway.Entry;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.giveaway.GiveawayRules;
import dev.aqua.client.stream.hud.IslandCountdown;
import dev.aqua.client.stream.hud.JoinFeed;
import dev.aqua.client.stream.show.ShowMode;
import dev.aqua.client.stream.show.ShowPlace;
import dev.aqua.client.stream.show.ShowRunner;
import dev.aqua.client.stream.show.Synth;
import dev.aqua.client.stream.ui.DrawScreen;
import dev.aqua.client.stream.ui.ShowPaint;
import dev.aqua.client.stream.ui.StudioScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.VertexConsumerProvider;

import java.util.List;
import java.util.Locale;

/** Giveaways for streamers: viewers join from chat, the draw is fair, and the winner is shown with a show. */
public final class GiveawayModule extends Module implements GiveawayRules, ScreenOverlay, WorldEffect, Giveaway.Listener {
    /** Well-known chat helpers that should never win. */
    private static final List<String> HELPERS = List.of("nightbot", "streamelements", "streamlabs", "moobot", "fossabot", "wizebot", "sery_bot", "soundalerts", "tangiabot", "kofistreambot",
            "pokemoncommunitygame", "botrixoficial");

    public final KeySetting openKey = add(new KeySetting("open_key", "Open the giveaway window").withDefault("KEYSYM:92"));
    public final ActionSetting open = add(new ActionSetting("open", "Giveaway window", "Open", this::openStudio));
    public final ListSetting keywords = add(new ListSetting("keywords", "Words that join", List.of("!join", "!giveaway join"), 8, 32)
            .normalizer(s -> ChatText.clean(s, 32).toLowerCase(Locale.ROOT)).placeholder("!join"));
    public final NumberSetting duration = add(new NumberSetting("duration", "Time to join", 120, 0, 3600, 5).unit(" s").describe("0 leaves it open until you end it."));
    public final BoolSetting skipHost = add(new BoolSetting("skip_host", "Leave out the channel owner", true));
    public final BoolSetting skipMods = add(new BoolSetting("skip_mods", "Leave out moderators", false));
    public final BoolSetting skipWinners = add(new BoolSetting("skip_winners", "Leave out earlier winners", false).describe("Anyone who won a giveaway that is still in your history."));
    public final ListSetting blocked = add(new ListSetting("blocked", "Names that cannot join", HELPERS, 200, 32)
            .normalizer(s -> ChatText.clean(s, 32).toLowerCase(Locale.ROOT)).placeholder("name"));
    public final EnumSetting<ShowMode> mode = add(new EnumSetting<>("mode", "Draw animation", ShowMode.WHEEL));
    public final EnumSetting<ShowPlace> place = add(new EnumSetting<>("place", "Show it", ShowPlace.GLASS));
    public final NumberSetting pace = add(new NumberSetting("pace", "Animation pace", 1.0, 0.6, 2.0, 0.1).unit("x"));
    public final NumberSetting volume = add(new NumberSetting("volume", "Sound volume", 70, 0, 100, 5).unit("%"));
    public final BoolSetting autoDraw = add(new BoolSetting("auto_draw", "Draw when the time is up", false)
            .describe("Plays the draw over the game if no window is open."));
    public final BoolSetting island = add(new BoolSetting("island", "Countdown at the top", true));
    public final BoolSetting feed = add(new BoolSetting("feed", "List of people who joined", true));
    private boolean drawNext;

    public GiveawayModule() {
        super("giveaway", "Giveaway", "Run giveaways with your Twitch, YouTube, TikTok or Minecraft chat. Viewers type a word like !join; you draw the winner.",
                Category.STREAM, false, "stream", "raffle", "wheel", "twitch", "youtube", "tiktok", "chicken casserole", "winner");
        Giveaway.get().listen(this);
    }

    public void openStudio() {
        mc.setScreen(new StudioScreen(mc.currentScreen));
    }

    @Override
    public void onKeySetting(KeySetting key) {
        // Saved settings from before 2.0.2 may still have the key the phone uses for the hotbar.
        if (key == openKey && mc.currentScreen == null && !dev.aqua.client.phone.PhoneModule.ownsKey(key)) {
            openStudio();
        }
    }

    @Override
    public void onTick() {
        Synth.volume(volume.f() / 100f);
        if (drawNext) {
            drawNext = false;
            if (Giveaway.get().state() == Giveaway.State.CLOSED && Giveaway.get().count() > 0) {
                boolean ours = mc.currentScreen instanceof StudioScreen;
                drawWinner(false, ours ? place.get() : place.is(ShowPlace.GLASS) ? ShowPlace.OVERLAY : place.get());
            }
        }
    }

    @Override
    protected void onDisable() {
        Giveaway.get().pause();
        if (ShowRunner.get().place() != ShowPlace.GLASS) {
            ShowRunner.get().stop();
        }
    }

    // ------------------------------------------------------------------ running it

    /** Opens the giveaway for entries with the current settings, switching on what it needs. */
    public void startGiveaway() {
        if (!isEnabled()) {
            setEnabled(true, false);
        }
        show(IslandCountdown.class, island.on());
        show(JoinFeed.class, feed.on());
        Giveaway.get().start(duration.i());
    }

    private static void show(Class<? extends HudWidget> type, boolean on) {
        HudWidget w = Aqua.module(type);
        if (w != null && w.isEnabled() != on) {
            w.setEnabled(on, false);
        }
    }

    /** Draws a winner and plays the animation. {@code replace} drops the last winner first. */
    public boolean drawWinner(boolean replace, ShowPlace where) {
        Giveaway g = Giveaway.get();
        List<Entry> pool = g.pool();
        Giveaway.Draw d = replace ? g.redraw() : g.draw();
        if (d == null) {
            Aqua.notifications().warn("Giveaway", "There is nobody left to draw");
            return false;
        }
        if (!isEnabled()) {
            setEnabled(true, false);
        }
        Synth.volume(volume.f() / 100f);
        ShowRunner.get().start(mode.get(), where, d, pool, pace.f());
        if (ShowRunner.get().place() == ShowPlace.GLASS) {
            Screen now = mc.currentScreen;
            if (!(now instanceof DrawScreen)) {
                mc.setScreen(new DrawScreen(now));
            }
        } else if (mc.currentScreen instanceof StudioScreen) {
            mc.setScreen(null);
        }
        return true;
    }

    @Override
    public void state(Giveaway.State now) {
        if (now == Giveaway.State.CLOSED && isEnabled()) {
            Synth.play(Synth.Sfx.DING, 1f, 0.7f);
            drawNext = autoDraw.on();
        }
    }

    // ------------------------------------------------------------------ rules

    @Override
    public List<String> keywords() {
        return keywords.get();
    }

    @Override
    public boolean allows(ChatMessage m, Giveaway g) {
        if (skipHost.on() && m.owner() || skipMods.on() && m.moderator()) {
            return false;
        }
        return !blocked.get().contains(m.name().toLowerCase(Locale.ROOT)) && !(skipWinners.on() && g.wonBefore(m.key()));
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderOverlay(DrawContext ctx, float tickDelta) {
        ShowRunner r = ShowRunner.get();
        if (!r.active() || r.place() != ShowPlace.OVERLAY || mc.options.hudHidden) {
            return;
        }
        float w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight(), u = ShowPaint.scale(w, h);
        r.show(ctx, 0, 0, w, h, r.fade());
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(u, u);
        // Above the hotbar, hearts and armour.
        ShowPaint.draw(ctx, w / u, h / u, (h - 64) / u, r.fade());
        ctx.getMatrices().popMatrix();
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        ShowRunner.get().world(fx);
    }
}
