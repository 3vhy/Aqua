package dev.aqua.client.garage;

import dev.aqua.client.setting.EnumSetting;
import net.minecraft.util.Identifier;

import java.util.Locale;
import java.util.function.Supplier;

/** The nine rides of the garage. All are Aqua's own designs. */
public enum Ride implements EnumSetting.Displayable {
    LAGOON("Lagoon", "A round coupe with its engine in the back", Kind.CAR, CarSpec::lagoon, 0xFFE9EDF2, EngineSound.Voice.BOXER),
    RIPTIDE("Riptide", "A low wedge with a tall wing and doors that swing up", Kind.CAR, CarSpec::riptide, 0xFFF26A12, EngineSound.Voice.RACE),
    DUCHESS("Duchess", "A grand old tourer with chrome and a cloth roof", Kind.CAR, CarSpec::duchess, 0xFFEFE3C6, EngineSound.Voice.OLD),
    BREAKER("Breaker", "A broad muscle car with two white stripes", Kind.CAR, CarSpec::breaker, 0xFF1E56D8, EngineSound.Voice.MUSCLE),
    SUMMIT("Summit", "A square off-roader with a rack and a snorkel", Kind.CAR, CarSpec::summit, 0xFF5B7150, EngineSound.Voice.TRUCK),
    PEBBLE("Pebble", "A cheerful little city car", Kind.CAR, CarSpec::pebble, 0xFFF5C518, EngineSound.Voice.SMALL),
    KINGFISHER("Kingfisher", "A superbike that leans into every bend", Kind.BIKE, null, 0xFFD8202A, EngineSound.Voice.BIKE),
    BADGER("Badger", "A quad for mud, snow and hills", Kind.QUAD, null, 0xFF3C8A4A, EngineSound.Voice.QUAD),
    BREEZE("Breeze", "A bicycle with a basket of flowers", Kind.CYCLE, null, 0xFF7FD6C8, EngineSound.Voice.CYCLE);

    enum Kind { CAR, BIKE, QUAD, CYCLE }

    final String label, line;
    final Kind kind;
    final Supplier<CarSpec> spec;
    final int paint;
    final EngineSound.Voice voice;
    private RideModel model;

    Ride(String label, String line, Kind kind, Supplier<CarSpec> spec, int paint, EngineSound.Voice voice) {
        this.label = label;
        this.line = line;
        this.kind = kind;
        this.spec = spec;
        this.paint = paint;
        this.voice = voice;
    }

    @Override
    public String displayName() {
        return label;
    }

    public String line() {
        return line;
    }

    public Identifier picture() {
        return Identifier.of("aqua", "textures/garage/" + name().toLowerCase(Locale.ROOT) + ".png");
    }

    synchronized RideModel model() {
        if (model == null) {
            model = kind == Kind.CAR ? RideModel.car(spec.get()) : RideModel.cycle(kind);
        }
        return model;
    }
}
