package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.games.BlocksGame;
import dev.aqua.client.phone.games.HopperGame;
import dev.aqua.client.phone.games.MinesGame;
import dev.aqua.client.phone.games.SnakeGame;
import dev.aqua.client.phone.games.Tiles2048;
import dev.aqua.client.phone.store.Store;
import dev.aqua.client.phone.store.StoreApp;
import dev.aqua.client.phone.web.BrowserApp;
import dev.aqua.client.phone.web.WebApps;

/** The apps that come with the phone. */
public final class BuiltIn {
    private BuiltIn() {}

    private static final ClockApp CLOCK = new ClockApp();
    private static final CalendarApp CALENDAR = new CalendarApp();

    public static void register() {
        PhoneApps.register(CLOCK);
        PhoneApps.register(CALENDAR);
        PhoneApps.register(new MusicApp());
        PhoneApps.register(new CameraApp());
        PhoneApps.register(new PhotosApp());
        PhoneApps.register(new CompassApp());
        PhoneApps.register(new SettingsApp());
        PhoneApps.register(new StoreApp());
        PhoneApps.register(new Tiles2048());
        PhoneApps.register(new SnakeGame());
        PhoneApps.register(new BlocksGame());
        PhoneApps.register(new HopperGame());
        PhoneApps.register(new MinesGame());
        Store.start();
        PhoneApps.register(new NotesApp());
        PhoneApps.register(new CalculatorApp());
        PhoneApps.register(new WeatherApp());
        PhoneApps.register(new BrowserApp());
        WebApps.register();
    }

    public static void tick() {
        CLOCK.run();
        CALENDAR.run();
    }
}
