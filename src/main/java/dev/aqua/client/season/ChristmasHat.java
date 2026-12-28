package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;

/** A hat for the season: Santa's, an elf's with bells, a crown of frost, reindeer antlers or a knitted hat. */
public final class ChristmasHat extends Module {
    public enum Style implements EnumSetting.Displayable {
        SANTA("Santa", 0xFFC8141F), ELF("Elf", 0xFF1E8A3C), FROST("Frost", 0xFF9FDCFF), REINDEER("Reindeer", 0xFFB3242B), BEANIE("Beanie", 0xFFC2283A);
        final String label;
        final int colour;

        Style(String l, int c) {
            label = l;
            colour = c;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private static final float TAU = (float) (Math.PI * 2);
    private static final int FUR = 0xFFF6F3EE, SHADE = 0xFFDCE0E8, GOLD = 0xFFF2C14E;
    private static final Material METAL = new Material(1f, 0.9f, 0f, 0.4f), CRYSTAL = new Material(0f, 0.95f, 0.35f, 0.9f);

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Hat", Style.SANTA));
    private final BoolSetting own = add(new BoolSetting("own_colour", "Own colour", false));
    private final ColorSetting colour = add(new ColorSetting("colour", "Colour", 0xFF8B5CF6).visibleWhen(own::on));
    private final BoolSetting nose = add(new BoolSetting("nose", "Red nose", true).visibleWhen(() -> style.is(Style.REINDEER)));
    private final BoolSetting always = add(new BoolSetting("always", "All year round", false).describe("Otherwise from 1 December to 7 January"));

    private BakedMesh mesh, swinging;
    private Style made;
    private int madeOf;

    public ChristmasHat() {
        super("christmas_hat", "Christmas Hat", "Santa, elf, frost, reindeer or a knitted hat, on your own player.", Category.CHRISTMAS, false,
                "christmas", "santa", "elf", "reindeer", "beanie", "frost", "winter", "hat");
    }

    static boolean worn() {
        ChristmasHat m = Aqua.modules().get(ChristmasHat.class);
        return m != null && m.isEnabled() && (m.always.on() || Seasons.christmasTime());
    }

    void draw(Mesh m, float t) {
        int c = own.on() ? colour.get() | 0xFF000000 : style.get().colour;
        if (mesh == null || made != style.get() || madeOf != c) {
            made = style.get();
            madeOf = c;
            swinging = null;
            build(c);
        }
        mesh.draw(m);
        float sway = (float) Math.sin(t * 2.1f);
        switch (made) {
            case SANTA -> swinging.draw(m.moved(6.8f, -12.0f, 1.8f).rotatedZ(sway * 7f, 0f, 0f));
            case ELF -> swinging.draw(m.moved(4.9f, -15.2f, 1.1f).rotatedZ(sway * 9f, 0f, 0f));
            case REINDEER -> {
                if (nose.on()) {
                    swinging.draw(m);
                }
            }
            default -> {
            }
        }
    }

    private static int fur(float u, float v, int a, int b) {
        return Decor.rnd((int) (u * a) * 31 + (int) (v * b), 3) > 0.55f ? FUR : SHADE;
    }

    /** A ring of fur or knit around the head at height {@code y}. */
    private static void brim(Mesh m, float y, float thick, float high, Mesh.Paint paint, float tuft) {
        m.surface(60, 14, paint, (u, v, out) -> {
            double a = TAU * u, b = TAU * v;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float k = 1f + tuft * (float) (Math.sin(a * 17 + b * 2) * Math.sin(b * 3 + a * 5)) + tuft * 0.6f * (float) Math.sin(a * 41 + b);
            float r = 4.85f * SantaHat.box(c, s) + (float) Math.cos(b) * thick * k;
            out.set(c * r, y - (float) Math.sin(b) * high * k, s * r);
        });
    }

    private static void ball(Mesh m, float x, float y, float z, float r) {
        m.surface(22, 14, (u, v) -> fur(u, v, 22, 14), (u, v, out) -> {
            double a = TAU * u, b = Math.PI * v;
            float k = r * (1f + 0.08f * (float) (Math.sin(a * 7 + b * 5) * Math.sin(b * 9)));
            out.set(x + (float) (Math.cos(a) * Math.sin(b)) * k, y + (float) Math.cos(b) * k, z + (float) (Math.sin(a) * Math.sin(b)) * k);
        });
    }

    private void build(int c) {
        int dark = Colors.darken(c, 0.35f), light = Colors.brighten(c, 0.22f);
        switch (made) {
            case SANTA -> {
                mesh = BakedMesh.of(m -> {
                    m.mat(Material.CLOTH).loft(SantaHat.cloth(SantaHat.BONE), (u, v) -> c);
                    brim(m.mat(Material.CLOTH.withRim(0.5f)), -7.7f, 1.15f, 1.45f, (u, v) -> fur(u, v, 56, 14), 0.10f);
                });
                swinging = BakedMesh.of(m -> ball(m.mat(Material.CLOTH.withRim(0.5f)), 0, 1.2f, 0, 1.75f));
            }
            case ELF -> {
                float[][] bone = {{0f, -7.2f, 0f, 4.9f}, {0f, -9.0f, 0f, 4.5f}, {0.1f, -11.3f, 0.2f, 3.6f}, {0.5f, -13.8f, 0.4f, 2.6f}, {1.5f, -15.9f, 0.7f, 1.75f}, {3.1f, -16.7f, 1f, 1.05f}, {4.9f, -15.6f, 1.1f, 0.45f}};
                mesh = BakedMesh.of(m -> {
                    m.mat(Material.CLOTH).loft(SantaHat.cloth(bone), (u, v) -> c);
                    // A collar of eight points that turn up and out, each with a small bell.
                    int trim = 0xFFC8202B;
                    m.mat(Material.CLOTH).surface(96, 8, (u, v) -> v > 0.8f ? Colors.brighten(trim, 0.12f) : trim, (u, v, out) -> {
                        double a = TAU * u;
                        float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
                        float tip = 1f - Math.abs((u * 8f % 1f) - 0.5f) * 2f;
                        float up = v * (0.9f + 3.0f * tip);
                        float r = 4.95f * SantaHat.box(cs, sn) + 0.25f + 0.9f * v * v * (0.4f + tip);
                        out.set(cs * r, -6.4f - up, sn * r);
                    });
                    brim(m, -6.4f, 0.45f, 0.45f, (u, v) -> GOLD, 0f);
                    for (int i = 0; i < 8; i++) {
                        double a = TAU * (i + 0.5f) / 8f;
                        float cs = (float) Math.cos(a), sn = (float) Math.sin(a), r = 4.95f * SantaHat.box(cs, sn) + 1.75f;
                        m.mat(METAL).ellipsoid(cs * r, -10.2f, sn * r, 0.55f, 0.55f, 0.55f, 12, GOLD);
                    }
                });
                swinging = BakedMesh.of(m -> {
                    m.mat(METAL).ellipsoid(0, 0.9f, 0, 0.95f, 0.9f, 0.95f, 18, GOLD);
                    m.ellipsoid(0, 0.95f, 0, 1.02f, 0.14f, 1.02f, 18, Colors.darken(GOLD, 0.25f));
                    m.ellipsoid(0, 1.7f, 0, 0.28f, 0.2f, 0.28f, 8, 0xFF3A2A12);
                });
            }
            case FROST -> mesh = BakedMesh.of(m -> {
                brim(m.mat(new Material(0.6f, 0.85f, 0.1f, 0.6f)), -7.3f, 0.45f, 0.75f, (u, v) -> Colors.lerp(c, 0xFFFFFFFF, 0.45f), 0f);
                for (int i = 0; i < 16; i++) {
                    double a = TAU * (i + 0.5) / 16;
                    float cs = (float) Math.cos(a), sn = (float) Math.sin(a), r = 4.9f * SantaHat.box(cs, sn);
                    boolean front = sn < -0.5f;
                    float tall = (i % 2 == 0 ? 5.6f : 3.2f) * (front ? 1.25f : 1f) * (0.85f + 0.3f * Decor.rnd(i, 2)), wide = i % 2 == 0 ? 0.95f : 0.7f;
                    crystal(m, cs * r, -7.4f, sn * r, cs * 0.16f, sn * 0.16f, tall, wide, Colors.lerp(c, 0xFFFFFFFF, 0.15f + 0.5f * Decor.rnd(i, 5)));
                }
                m.mat(new Material(0.2f, 1f, 0.5f, 1f)).ellipsoid(0, -8.0f, -5.35f, 0.85f, 1.05f, 0.45f, 14, light);
            });
            case REINDEER -> {
                mesh = BakedMesh.of(m -> {
                    int bark = 0xFF8A6243, tip = 0xFFEBD9B4;
                    Mesh.Paint wood = (u, v) -> Colors.lerp(Colors.darken(bark, 0.16f * (float) Math.max(0, Math.sin(u * TAU * 5 + v * 3))), tip, v * v * 0.85f);
                    brim(m.mat(Material.CLOTH), -7.6f, 0.42f, 0.62f, (u, v) -> c, 0f);
                    for (int s : new int[]{-1, 1}) {
                        m.mat(new Material(0, 0.25f, 0, 0.35f));
                        m.tube(new float[][]{{s * 2.6f, -7.8f, 0, 0.8f}, {s * 3.5f, -10.2f, 0.4f, 0.7f}, {s * 5.4f, -12.2f, 0.8f, 0.6f}, {s * 6.6f, -14.8f, 0.4f, 0.45f}, {s * 6.2f, -17.6f, -0.4f, 0.07f}}, 26, 10, wood);
                        m.tube(new float[][]{{s * 3.2f, -9.6f, 0.3f, 0.52f}, {s * 3.1f, -11.2f, -1.4f, 0.4f}, {s * 3.0f, -13.4f, -2.0f, 0.06f}}, 14, 8, wood);
                        m.tube(new float[][]{{s * 5.3f, -12.1f, 0.8f, 0.5f}, {s * 7.2f, -12.9f, 0.9f, 0.36f}, {s * 8.8f, -14.6f, 0.6f, 0.06f}}, 14, 8, wood);
                        // Ears, felt outside and pink inside.
                        m.mat(Material.CLOTH);
                        for (int in = 0; in < 2; in++) {
                            float k = in == 0 ? 1f : 0.62f, fwd = in == 0 ? 0f : -0.22f;
                            m.surface(20, 12, in == 0 ? 0xFF8F6846 : 0xFFE9A9A4, (u, v, out) -> {
                                double a = TAU * u, b = Math.PI * v;
                                float along = 0.5f - 0.5f * (float) Math.cos(b), w = (float) Math.sin(b) * k * (1.15f - 0.35f * along);
                                out.set(s * (4.3f + 3.9f * k * along), -8.3f - 1.0f * along + (float) Math.cos(a) * w, 0.3f + fwd + (float) Math.sin(a) * 0.32f * (float) Math.sin(b));
                            });
                        }
                        m.mat(METAL).ellipsoid(s * 2.6f, -7.6f, -5.3f, 0.5f, 0.5f, 0.5f, 12, GOLD);
                    }
                });
                swinging = BakedMesh.of(m -> m.mat(new Material(0f, 0.8f, 0.7f, 0.5f)).ellipsoid(0, -3.0f, -4.6f, 1.0f, 0.95f, 0.9f, 18, 0xFFFF2B2B));
            }
            case BEANIE -> mesh = BakedMesh.of(m -> {
                m.mat(Material.CLOTH);
                float[][] bone = {{0f, -6.8f, 0f, 4.9f}, {0f, -8.8f, 0f, 4.85f}, {0f, -10.6f, 0f, 4.4f}, {0f, -12.0f, 0f, 3.3f}, {0f, -12.8f, 0f, 1.8f}, {0f, -13.0f, 0f, 0.2f}};
                // Rows of knitting, with a band of white zigzags.
                m.loft(SantaHat.cloth(bone), (u, v) -> {
                    float zig = Math.abs(u * 18f % 1f - 0.5f) * 0.22f;
                    int k = v > 0.30f + zig && v < 0.36f + zig || v > 0.48f && v < 0.52f ? FUR : c;
                    return Colors.darken(k, 0.10f * (float) Math.pow(Math.abs(Math.sin(u * TAU * 24 + Math.sin(v * 90) * 0.8f)), 2));
                });
                brim(m, -6.9f, 0.85f, 1.35f, (u, v) -> Colors.darken(FUR, 0.13f * (float) Math.pow(Math.abs(Math.sin(u * TAU * 26)), 2)), 0.03f);
                ball(m.mat(Material.CLOTH.withRim(0.5f)), 0, -14.2f, 0, 1.9f);
            });
        }
    }

    /** A six-sided needle of ice with a sharp end, leaning by (lx, lz) for each unit of height. */
    private static void crystal(Mesh m, float x, float y, float z, float lx, float lz, float tall, float wide, int c) {
        m.mat(CRYSTAL).surface(6, 3, (u, v) -> Colors.lerp(Colors.darken(c, 0.12f), 0xFFFFFFFF, v * v * 0.7f), (u, v, out) -> {
            double a = TAU * u;
            float h = v < 0.34f ? 0f : v < 0.67f ? 0.62f : 1f, r = v < 0.34f ? wide * 0.8f : v < 0.67f ? wide : 0.01f;
            out.set(x + lx * h * tall + (float) Math.cos(a) * r * 0.7f, y - h * tall, z + lz * h * tall + (float) Math.sin(a) * r * 0.7f);
        });
    }
}
