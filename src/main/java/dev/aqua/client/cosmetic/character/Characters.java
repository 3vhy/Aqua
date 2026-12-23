package dev.aqua.client.cosmetic.character;

import java.util.function.Supplier;

/** The 3D characters. Names of constants are saved in configs: never rename or remove one. */
public enum Characters {
    DROPLET("Aqua Droplet", "Mascot", "The Aqua mascot: a cheerful water drop.", Creatures::droplet),
    ROBO("Robo", "Characters", "A friendly service robot with a glowing visor.", Folk::robo),
    PENGUIN("Penguin", "Animals", "A round little penguin with a warm scarf.", Creatures::penguin),
    SEA_DRAGON("Sea Dragon", "Creatures", "A teal dragon with horns, wings and a tail.", Creatures::seaDragon),
    GHOST("Ghost", "Creatures", "A floating sheet ghost.", Creatures::ghost),
    KNIGHT("Knight", "Characters", "Plate armour with a plumed helmet.", Folk::knight),
    SHARK("Shark", "Animals", "A shark costume, fin and all.", Creatures::shark),
    SNOWMAN("Snowman", "Characters", "Three snowballs, a carrot and a top hat.", Creatures::snowman),
    BLOB("Blob", "Creatures", "A squishy, glossy little slime with big shiny eyes.", Creatures::blob),
    ASTRAL("Astral", "Characters", "Midnight hood, gold piping and glowing eyes.", Folk::astral),
    SAKURA("Sakura", "Characters", "Cherry hair and striped sleeves.", Folk::sakura),
    SHADE("Shade", "Characters", "Dark wraps and a violet headband.", Folk::shade);

    public final String label;
    public final String group;
    public final String description;
    private final Supplier<Rig> maker;
    private Rig rig;

    Characters(String label, String group, String description, Supplier<Rig> maker) {
        this.label = label;
        this.group = group;
        this.description = description;
        this.maker = maker;
    }

    /** The figure, put together the first time it is needed (render thread). */
    public Rig rig() {
        if (rig == null) {
            rig = maker.get();
        }
        return rig;
    }

    static Rig make(Characters c) {
        return c.maker.get();
    }
}
