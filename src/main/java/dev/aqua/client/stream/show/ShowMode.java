package dev.aqua.client.stream.show;

import dev.aqua.client.setting.EnumSetting;

import java.util.function.BiFunction;

/** The ways a winner can be shown. All of them end on the winner that was already drawn. */
public enum ShowMode implements EnumSetting.Displayable {
    WHEEL("Wheel", "A big prize wheel with a clicking pointer.", WheelScene::new),
    CARDS("Cards", "Names are shuffled, fanned out, and one card is turned.", CardsScene::new),
    CASSEROLE("Chicken Casserole", "Everyone goes in the pot. The chicken decides nothing, but takes the credit.", CasseroleScene::new);

    private final String label;
    public final String about;
    private final BiFunction<Scene.Cast, Long, Scene> make;

    ShowMode(String label, String about, BiFunction<Scene.Cast, Long, Scene> make) {
        this.label = label;
        this.about = about;
        this.make = make;
    }

    @Override
    public String displayName() {
        return label;
    }

    Scene scene(Scene.Cast cast, long seed) {
        return make.apply(cast, seed);
    }
}
