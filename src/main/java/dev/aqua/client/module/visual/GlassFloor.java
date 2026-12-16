package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.util.math.BlockPos;

/**
 * Glass Floor: flat ground reflects the world like wet glass, always or only while it rains (drawn by
 * {@link dev.aqua.client.render.WorldFx} with screen-space reflections, so only things already on
 * screen can be reflected).
 */
public final class GlassFloor extends Module {
    public enum When implements EnumSetting.Displayable {
        ALWAYS("Always"), RAIN("When it rains");
        private final String label;

        When(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private final EnumSetting<When> when = add(new EnumSetting<>("when", "When", When.ALWAYS));
    private final NumberSetting strength = add(new NumberSetting("strength", "Reflection", 0.8, 0.1, 1, 0.05));
    private final NumberSetting clarity = add(new NumberSetting("clarity", "Clarity", 0.7, 0, 1, 0.05)
            .describe("1 is a clear mirror; lower is softer, like wet stone"));
    private final NumberSetting distance = add(new NumberSetting("distance", "Distance", 48, 12, 128, 4).unit(" blocks"));
    private final BoolSetting ripples = add(new BoolSetting("ripples", "Rain ripples", true)
            .describe("Small rings where rain lands, while it rains"));

    private float wet;

    public GlassFloor() {
        super("glass_floor", "Glass Floor", "Rain like glass: the ground reflects the world around you.", Category.RENDER, false,
                "reflection", "reflective", "mirror", "puddles", "wet", "rain", "glass ground", "ssr");
    }

    @Override
    public void onTick() {
        float target = 0f;
        if (mc.world != null && mc.player != null) {
            boolean raining = mc.world.getRainGradient(1f) > 0.2f && mc.world.isSkyVisible(BlockPos.ofFloored(mc.player.getEyePos()));
            target = when.is(When.ALWAYS) || raining ? 1f : 0f;
        }
        wet += (target - wet) * 0.08f;
    }

    public float amount() {
        return strength.f() * wet;
    }

    public float clarity() {
        return clarity.f();
    }

    public float distance() {
        return distance.f();
    }

    public float ripples() {
        if (!ripples.on() || mc.world == null) {
            return 0f;
        }
        return mc.world.getRainGradient(1f);
    }
}
