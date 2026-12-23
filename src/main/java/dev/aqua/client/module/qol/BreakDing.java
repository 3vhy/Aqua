package dev.aqua.client.module.qol;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.block.BlockState;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/** A ding for every block you break; breaking quickly climbs up a scale. Plays only for you. */
public final class BreakDing extends Module {
    public enum Sound implements EnumSetting.Displayable {
        DING("Ding"), ORB("Experience orb"), CHIME("Chime"), PLING("Pling"), AMETHYST("Amethyst");
        final String l;

        Sound(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }

        SoundEvent event() {
            return switch (this) {
                case DING -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
                case ORB -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
                case CHIME -> SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value();
                case PLING -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
                case AMETHYST -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            };
        }
    }

    public enum Which implements EnumSetting.Displayable {
        ALL("Every block"), PICKAXE("With a pickaxe"), ORES("Ores only");
        final String l;

        Which(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    /** Steps of a major pentatonic scale : any of them sound good after each other. */
    private static final int[] SCALE = {0, 2, 4, 7, 9, 12, 14, 16};

    private final EnumSetting<Sound> sound = add(new EnumSetting<>("sound", "Sound", Sound.DING));
    private final EnumSetting<Which> which = add(new EnumSetting<>("blocks", "Blocks", Which.ALL));
    private final NumberSetting volume = add(new NumberSetting("volume", "Volume", 0.6, 0.05, 1.0, 0.05));
    private final NumberSetting pitch = add(new NumberSetting("pitch", "Pitch", 1.0, 0.5, 1.5, 0.05).unit("x"));
    private final BoolSetting climb = add(new BoolSetting("climb", "Climb with quick breaks", true)
            .describe("Each block broken soon after the last one dings a little higher"));

    private int dings, step;
    private long lastAt;
    private float lastPitch = 1;

    public BreakDing() {
        super("break_ding", "Break Ding", "Plays a ding each time you break a block.", Category.UTILITY, false,
                "ding", "block break sound", "mining sound", "shard pickaxe", "pickaxe ding", "bell", "break sound");
        ClientPlayerBlockBreakEvents.AFTER.register((world, player, pos, state) -> broke(state));
    }

    private void broke(BlockState state) {
        if (!isEnabled() || mc.player == null) {
            return;
        }
        boolean ok = switch (which.get()) {
            case ALL -> true;
            case PICKAXE -> mc.player.getMainHandStack().isIn(ItemTags.PICKAXES);
            case ORES -> state.isIn(ConventionalBlockTags.ORES);
        };
        if (!ok) {
            return;
        }
        long now = System.currentTimeMillis();
        step = climb.on() && now - lastAt < 1600 ? Math.min(SCALE.length - 1, step + 1) : 0;
        lastAt = now;
        dings++;
        // The scale starts low enough that its top still fits the game's highest pitch.
        lastPitch = Math.max(0.5f, Math.min(2f, pitch.f() * (climb.on() ? 0.79f : 1f) * (float) Math.pow(2, SCALE[step] / 12.0)));
        mc.getSoundManager().play(PositionedSoundInstance.ui(sound.get().event(), lastPitch, volume.f()));
    }

    /** Dings played so far (used by the in-game tests). */
    public int dings() {
        return dings;
    }

    /** Pitch of the last ding (used by the in-game tests). */
    public float lastPitch() {
        return lastPitch;
    }
}
