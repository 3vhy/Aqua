package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.web.BrowserApp;
import dev.aqua.client.phone.web.WebApps;

/** The apps that come with the phone. */
public final class BuiltIn {
    private BuiltIn() {}

    private static final ClockApp CLOCK = new ClockApp();

    public static void register() {
        PhoneApps.register(CLOCK);
        PhoneApps.register(new NotesApp());
        PhoneApps.register(new CalculatorApp());
        PhoneApps.register(new WeatherApp());
        PhoneApps.register(new BrowserApp());
        WebApps.register();
    }

    public static void tick() {
        CLOCK.run();
    }
}
