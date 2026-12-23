package dev.aqua.arcade;

import dev.aqua.client.phone.PhoneAddon;
import dev.aqua.client.phone.PhoneApps;

/** Entry point "aqua:phone": Aqua calls this once when the game has started. */
public final class Arcade implements PhoneAddon {
    @Override
    public void registerApps() {
        PhoneApps.register(new Bricks());
        PhoneApps.register(new Pong());
        PhoneApps.register(new Meteors());
    }
}
