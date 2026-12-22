package dev.aqua.client.registry;

import dev.aqua.client.module.Module;
import dev.aqua.client.stream.StreamHub;
import dev.aqua.client.stream.hud.IslandCountdown;
import dev.aqua.client.stream.hud.JoinFeed;
import dev.aqua.client.stream.module.GiveawayModule;
import dev.aqua.client.stream.module.LiveChat;

import java.util.List;

/** Modules for streamer giveaways (YouTube, Twitch and TikTok chat). */
public final class GiveawayModules {
    private GiveawayModules() {}

    public static void add(List<Module> m) {
        m.add(new GiveawayModule());
        m.add(new LiveChat());
        m.add(new IslandCountdown());
        m.add(new JoinFeed());
        StreamHub.init();
    }
}
