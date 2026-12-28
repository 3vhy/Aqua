package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Emotes;
import dev.aqua.client.gui.EmoteWheelScreen;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.option.Perspective;

/**
 * Emote wheel (R4 1:13 "Emotes", adapted): original emotes played on your own model. They are not sent
 * to the server, so only you see them.
 */
public final class EmotesModule extends Module {
    private final BoolSetting thirdPerson = add(new BoolSetting("third_person", "Switch to third person while emoting", true));
    private final BoolSetting songs = add(new BoolSetting("songs", "Songs", true).describe("Every emote has a song of its own (only you hear it)"));
    private final dev.aqua.client.setting.NumberSetting volume = add(new dev.aqua.client.setting.NumberSetting("volume", "Song volume", 0.5, 0.05, 1.0, 0.05).visibleWhen(songs::on));
    private final BoolSetting loop = add(new BoolSetting("loop", "Dance until I move", true).describe("Dance and Floss go on instead of ending after a few seconds"));
    private Perspective restore;

    public EmotesModule() {
        super("emotes", "Emotes", "Play emotes on your own player from a wheel (you only).", Category.PLAYER, true,
                "emote", "dance", "wave", "wheel");
        hideFromModuleList();
    }

    @Override
    public void onTick() {
        Emotes.loopDances = loop.on();
        Emotes.songs = songs.on() ? volume.f() : 0f;
        while (Aqua.keybinds().emoteWheel.wasPressed()) {
            if (mc.currentScreen == null && mc.player != null) {
                mc.setScreen(new EmoteWheelScreen());
            }
        }
        Emotes.Emote e = Emotes.current();
        if (e != null && thirdPerson.on() && restore == null && mc.options.getPerspective().isFirstPerson()) {
            restore = mc.options.getPerspective();
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        }
        if (e == null) {
            back();
        }
        if (e != null && mc.player != null && (mc.player.handSwinging || mc.player.isUsingItem() || mc.player.isDead()
                || e.held() && Emotes.time() > 0.3f && moving())) {
            Emotes.stop();
        }
    }

    private boolean moving() {
        var in = mc.player.input.playerInput;
        return in.forward() || in.backward() || in.left() || in.right() || in.jump() || in.sneak() || mc.player.hasVehicle();
    }

    /** Back to the view you had, unless you pressed F5 meanwhile: then yours stays. */
    private void back() {
        if (restore != null && mc.options.getPerspective() == Perspective.THIRD_PERSON_FRONT) {
            mc.options.setPerspective(restore);
        }
        restore = null;
    }

    @Override
    public void onWorldChange() {
        Emotes.clear();
        back();
    }

    @Override
    protected void onDisable() {
        Emotes.stop();
        back();
    }
}
