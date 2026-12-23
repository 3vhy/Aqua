package dev.aqua.client.donut.money.fx;

/** One effect being played (or waiting its turn). */
public final class Show {
    public final Tier tier;
    public final String player;
    public final long amount;
    public final boolean incoming;
    /** Started from a Preview button: labelled as such, and no money moved. */
    public final boolean preview;
    public final float seed = (float) (Math.random() * 0.9);
    /** Seconds since it started. */
    float t;
    ShowWorld world;
    boolean started;

    Show(Tier tier, String player, long amount, boolean incoming, boolean preview) {
        this.tier = tier;
        this.player = player;
        this.amount = amount;
        this.incoming = incoming;
        this.preview = preview;
    }

    public float time() {
        return t;
    }

    /** Overall strength: a soft start and a slow end, so nothing ever flashes. */
    float envelope() {
        return smooth(t / 0.45f) * smooth((tier.seconds - t) / 1.1f);
    }

    static float smooth(float x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }
}
