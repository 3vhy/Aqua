package dev.aqua.client.module.cosmetic;

import dev.aqua.client.cosmetic.wear.HatModels;
import dev.aqua.client.cosmetic.wear.WearCanvas;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.BoolSetting;

/**
 * Pharaoh Headdress (reference video): a striped royal headdress with a gold band, side flaps and a
 * snake emblem, drawn on your own player model. Only you see it.
 */
public final class PharaohHeaddress extends Module {
    private final ColorSetting stripe = add(new ColorSetting("stripe", "Stripe colour", 0xFF1F4FB8, false, false));
    private final ColorSetting gold = add(new ColorSetting("gold", "Gold colour", 0xFFE8B83A, false, false));
    private final BoolSetting emblem = add(new BoolSetting("emblem", "Snake emblem", true));
    private static long drawn;

    public PharaohHeaddress() {
        super("pharaoh_headdress", "Pharaoh Headdress", "Puts a pharaoh headdress on your player model.", Category.COSMETICS, false,
                "pharaoh", "headdress", "egypt", "hat", "nemes");
    }

    public static long drawn() {
        return drawn;
    }

    /** Head space, pixels (head spans x -4..4, y -8..0, z -4..4; front is -z). */
    public void draw(WearCanvas canvas, float t) {
        drawn++;
        HatModels.pharaoh(canvas, stripe.color(), gold.color(), emblem.on(), t);
    }
}
