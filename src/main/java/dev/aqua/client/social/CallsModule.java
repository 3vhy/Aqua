package dev.aqua.client.social;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.social.audio.Tones;
import dev.aqua.client.social.audio.Voice;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.SocialCore;

/** Settings and keys for calls and messages. The relay and what friends see are set in the Friends app. */
public final class CallsModule extends Module {
    private final ActionSetting friends = add(new ActionSetting("open_friends", "Friends", "Open", () -> SocialClient.open("friends")));
    private final ActionSetting messages = add(new ActionSetting("open_messages", "Messages", "Open", () -> SocialClient.open("messages")));
    private final ActionSetting network = add(new ActionSetting("open_network", "Relay and privacy", "Open", Social::openSetup));
    private final KeySetting answer = add(new KeySetting("answer_key", "Answer, or open the call"));
    private final KeySetting hangUp = add(new KeySetting("hang_up_key", "Decline or hang up"));
    private final KeySetting mute = add(new KeySetting("mute_key", "Mute in a call"));
    private final EnumSetting<Tones.Ringtone> ringtone = add(new EnumSetting<>("ringtone", "Ringtone", Tones.Ringtone.DROPLETS));
    private final NumberSetting volume = add(new NumberSetting("ring_volume", "Ringtone volume", 0.7, 0, 1, 0.05));
    private final ActionSetting listen = add(new ActionSetting("ring_preview", "Hear the ringtone", "Play", () -> Voice.get().previewRingtone()));

    private boolean pausedByModule;

    public CallsModule() {
        super("calls", "Calls and Messages", "Aqua friends on any server: messages, voice and video. Uses the network only after you enter a relay address and connect.",
                Category.PHONE, true, "friends", "phone", "voice", "video", "chat", "relay", "message", "call", "facetime");
        answer.withDefault("KEYSYM:61");
        hangUp.withDefault("KEYSYM:45");
        mute.withDefault("KEYSYM:77");
        Voice.settings = () -> new Voice.Sound(ringtone.get(), volume.f(), speaker());
    }

    private static String speaker() {
        String s = mc.options == null ? "" : mc.options.getSoundDevice().getValue();
        return s == null ? "" : s;
    }

    public String answerKey() {
        return key(answer);
    }

    public String hangUpKey() {
        return key(hangUp);
    }

    public String muteKey() {
        return key(mute);
    }

    private static String key(KeySetting k) {
        return k.keybind().isBound() ? k.display() : "";
    }

    @Override
    public void onKeySetting(KeySetting k) {
        Call c = SocialClient.call();
        SocialCore core = SocialClient.core();
        if (c == null || core == null) {
            return;
        }
        if (k == answer) {
            if (c.phase() == Call.Phase.INCOMING) {
                core.calls().answer();
            } else {
                SocialClient.open(c.video() ? "facetime" : "phone");
            }
        } else if (k == hangUp) {
            core.calls().hangUp();
        } else if (k == mute && c.active()) {
            Voice.get().setMuted(!Voice.get().muted());
        }
    }

    @Override
    protected void onDisable() {
        SocialCore core = SocialClient.core();
        if (core != null && core.prefs().online) {
            pausedByModule = true;
            core.calls().hangUp();
            core.updatePrefs(p -> p.online = false);
        }
    }

    @Override
    protected void onEnable() {
        SocialCore core = SocialClient.core();
        if (core != null && pausedByModule) {
            pausedByModule = false;
            core.updatePrefs(p -> p.online = true);
        }
    }
}
