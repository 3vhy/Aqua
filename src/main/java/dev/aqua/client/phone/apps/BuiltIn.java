package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.PhoneApps;

/** The apps that come with the phone. */
public final class BuiltIn {
    private BuiltIn() {}

    public static void register() {
        PhoneApps.register(new WeatherApp());
    }

    public static void tick() {
    }
}
