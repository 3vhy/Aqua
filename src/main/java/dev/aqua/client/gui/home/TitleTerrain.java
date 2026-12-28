package dev.aqua.client.gui.home;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.render.model.BlockModelPart;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The small world behind the title screen: a lake, hills, trees and flowers made of Minecraft's own
 * block models (so resource packs change it too), turned into one still mesh. The viewer stands at the
 * origin, on the ground, looking towards -z. Runs off the render thread and only reads block models.
 */
final class TitleTerrain {
    static final int STRIDE = 32;
    /** What the shader does with a face (see title_world.vsh). */
    private static final int SOLID = 0, SWAY = 1, LEAF = 2, WATER = 3, GLOW = 4, DRIFT = 5, ICE = 6, FLY = 7;

    private static final int W = 184, D = 150, H = 72, CX = W / 2, CZ = 128, BASE = 20;
    private static final int LAKE = BASE - 1;

    private final TitleWorld.Place place;
    private final Vector3f light;
    private final int[] cells = new int[W * D * H];
    private final int[] ground = new int[W * D];
    private final List<BlockState> palette = new ArrayList<>();
    private final Map<BlockState, Integer> index = new HashMap<>();
    private final List<float[]> lamps = new ArrayList<>();
    private boolean[] opaque, leaves;
    private ByteBuffer out = ByteBuffer.allocateDirect(6 << 20).order(ByteOrder.nativeOrder());
    private int quads;

    record Built(ByteBuffer data, int quads) {}

    private TitleTerrain(TitleWorld.Place place, Vector3f light) {
        this.place = place;
        this.light = light;
        palette.add(Blocks.AIR.getDefaultState());
    }

    static Built build(TitleWorld.Place place, Vector3f light) {
        TitleTerrain t = new TitleTerrain(place, light);
        t.land();
        t.trees();
        t.plants();
        t.extras();
        t.mesh();
        t.drift();
        t.out.flip();
        return new Built(t.out, t.quads);
    }

    // ------------------------------------------------------------------ the blocks

    private static int at(int x, int y, int z) {
        return (y * D + z) * W + x;
    }

    private static boolean inside(int x, int y, int z) {
        return x >= 0 && x < W && z >= 0 && z < D && y >= 0 && y < H;
    }

    private int id(BlockState s) {
        return index.computeIfAbsent(s, k -> {
            palette.add(k);
            return palette.size() - 1;
        });
    }

    private void set(int x, int y, int z, BlockState s) {
        if (inside(x, y, z)) {
            cells[at(x, y, z)] = id(s);
        }
    }

    private void soft(int x, int y, int z, BlockState s) {
        if (inside(x, y, z) && cells[at(x, y, z)] == 0) {
            cells[at(x, y, z)] = id(s);
        }
    }

    private static float rnd(int x, int z, int salt) {
        int h = x * 374761393 + z * 668265263 + salt * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (float) 0x1000000;
    }

    private static float smooth(float a, float b, float v) {
        float t = Math.max(0f, Math.min(1f, (v - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }

    private static float noise(float x, float z, int salt) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        float u = smooth(0, 1, x - x0), v = smooth(0, 1, z - z0);
        float a = rnd(x0, z0, salt) * (1 - u) + rnd(x0 + 1, z0, salt) * u;
        float b = rnd(x0, z0 + 1, salt) * (1 - u) + rnd(x0 + 1, z0 + 1, salt) * u;
        return a * (1 - v) + b * v;
    }

    private boolean winter() {
        return place == TitleWorld.Place.WINTER;
    }

    /** Below 1 inside the lake. */
    private static float lake(int x, int z) {
        float dx = (x - CX + 11) / 17f, dz = (z - CZ + 25) / 10.5f;
        return (float) Math.sqrt(dx * dx + dz * dz) + (noise(x / 5f, z / 5f, 3) - 0.5f) * 0.42f;
    }

    private void land() {
        boolean snow = winter();
        BlockState grass = snow ? Blocks.GRASS_BLOCK.getDefaultState().with(Properties.SNOWY, true) : Blocks.GRASS_BLOCK.getDefaultState();
        BlockState dirt = Blocks.DIRT.getDefaultState(), stone = Blocks.STONE.getDefaultState();
        BlockState bed = place == TitleWorld.Place.PINES ? Blocks.GRAVEL.getDefaultState() : Blocks.SAND.getDefaultState();
        BlockState edge = place == TitleWorld.Place.CHERRY || snow ? Blocks.DIORITE.getDefaultState() : bed;
        for (int x = 0; x < W; x++) {
            for (int z = 0; z < D; z++) {
                float dx = x - CX, dz = z - CZ, dist = (float) Math.sqrt(dx * dx + dz * dz);
                float roll = (noise(x / 15f, z / 15f, 1) - 0.42f) * 7f + (noise(x / 6f, z / 6f, 2) - 0.5f) * 2.2f;
                float hills = smooth(38, 118, dist) * (6f + 10f * noise(x / 26f, z / 26f, 5));
                float h = BASE + roll * smooth(8, 26, dist) + hills;
                float l = lake(x, z);
                h = BASE + (h - BASE) * smooth(1.0f, 1.7f, l);
                int top = Math.round(h);
                boolean water = l < 1f;
                if (water) {
                    top = LAKE - 1 - Math.round((1f - l) * 3f);
                }
                ground[z * W + x] = water ? -1 : top;
                // Only what can be seen from above matters: a few layers are enough.
                for (int y = Math.max(0, top - 7); y <= top; y++) {
                    set(x, y, z, water ? bed : y == top ? l < 1.09f && rnd(x, z, 7) < 0.75f ? edge : grass : y > top - 4 ? dirt : stone);
                }
            }
        }
    }

    private int top(int x, int z) {
        return x < 0 || z < 0 || x >= W || z >= D ? -1 : ground[z * W + x];
    }

    private void trees() {
        int step = place == TitleWorld.Place.PINES || winter() ? 6 : 7;
        for (int gx = 0; gx < W / step; gx++) {
            for (int gz = 0; gz < D / step; gz++) {
                int x = gx * step + 1 + (int) (rnd(gx, gz, 11) * (step - 2)), z = gz * step + 1 + (int) (rnd(gx, gz, 12) * (step - 2));
                int g = top(x, z);
                float dx = x - CX, dz = z - CZ, dist = (float) Math.sqrt(dx * dx + dz * dz);
                if (g < 0 || dist < 13.5f || lake(x, z) < 1.2f || Math.abs(x - tree()[0]) + Math.abs(z - tree()[1]) < 9 && winter()) {
                    continue;
                }
                // A grove on the right, open grass in the middle, woods on the hills.
                float grove = smooth(6, 16, dx) * (1f - smooth(38, 60, dist));
                float woods = smooth(40, 62, dist);
                float p = 0.05f * smooth(16, 30, dist) + 0.66f * grove + (place == TitleWorld.Place.PINES || winter() ? 0.30f : 0.15f) * woods;
                if (rnd(gx, gz, 13) > p) {
                    continue;
                }
                float r = rnd(gx, gz, 14);
                switch (place) {
                    case CHERRY -> cherry(x, g + 1, z, r);
                    case PINES -> spruce(x, g + 1, z, 8 + (int) (r * 7), false);
                    case WINTER -> spruce(x, g + 1, z, 7 + (int) (r * 7), true);
                    default -> round(x, g + 1, z, r);
                }
            }
        }
    }

    private static BlockState leaf(Block b) {
        return b.getDefaultState().with(LeavesBlock.PERSISTENT, true);
    }

    private void blob(int cx, int cy, int cz, float rx, float ry, BlockState leaf, int salt) {
        int r = (int) Math.ceil(rx);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                for (int y = -(int) Math.ceil(ry); y <= Math.ceil(ry); y++) {
                    float d = (x * x + z * z) / (rx * rx) + (y < 0 ? y * y / (ry * ry * 0.5f) : y * y / (ry * ry));
                    if (d < 0.80f || d < 1.12f && rnd(cx + x * 31 + y * 7, cz + z * 17, salt) < 0.55f) {
                        soft(cx + x, cy + y, cz + z, leaf);
                    }
                }
            }
        }
    }

    private void cherry(int x, int y, int z, float r) {
        BlockState log = Blocks.CHERRY_LOG.getDefaultState(), leaf = leaf(Blocks.CHERRY_LEAVES);
        int trunk = 5 + (int) (r * 3);
        for (int i = 0; i < trunk; i++) {
            set(x, y + i, z, log);
        }
        int dx = r < 0.25f ? 1 : r < 0.5f ? -1 : 0, dz = dx != 0 ? 0 : r < 0.75f ? 1 : -1;
        int arm = 3 + (int) (rnd(x, z, 21) * 2);
        BlockState side = log.with(Properties.AXIS, dx != 0 ? Direction.Axis.X : Direction.Axis.Z);
        for (int i = 1; i <= arm; i++) {
            set(x + dx * i, y + trunk - 2, z + dz * i, side);
        }
        set(x + dx * arm, y + trunk - 1, z + dz * arm, log);
        blob(x, y + trunk + 1, z, 4.2f, 2.5f, leaf, 22);
        blob(x + dx * arm, y + trunk + 1, z + dz * arm, 3.7f, 2.2f, leaf, 23);
        // Leaves hang down round the rim.
        for (int ax = -8; ax <= 8; ax++) {
            for (int az = -8; az <= 8; az++) {
                for (int k = y + trunk + 2; k > y + trunk - 3; k--) {
                    if (inside(x + ax, k, z + az) && cells[at(x + ax, k, z + az)] == id(leaf) && cells[at(x + ax, k - 1, z + az)] == 0) {
                        if (rnd(x + ax, z + az, 24) < 0.3f) {
                            set(x + ax, k - 1, z + az, leaf);
                            if (rnd(x + ax, z + az, 25) < 0.4f) {
                                soft(x + ax, k - 2, z + az, leaf);
                            }
                        }
                        break;
                    }
                }
            }
        }
    }

    private void spruce(int x, int y, int z, int tall, boolean snowy) {
        BlockState log = Blocks.SPRUCE_LOG.getDefaultState(), leaf = leaf(Blocks.SPRUCE_LEAVES);
        for (int i = 0; i < tall; i++) {
            set(x, y + i, z, log);
        }
        int low = 2, n = 0;
        for (int i = tall + 1; i >= low; i--, n++) {
            float r = n < 2 ? n * 0.9f : (n % 3 == 1 ? 1.4f : n % 3 == 2 ? 2.2f : 3.1f) * Math.min(1f, 0.5f + n / 12f);
            int c = (int) Math.ceil(r);
            for (int ax = -c; ax <= c; ax++) {
                for (int az = -c; az <= c; az++) {
                    if (ax * ax + az * az <= r * r + 0.3f) {
                        soft(x + ax, y + i, z + az, leaf);
                    }
                }
            }
        }
        if (snowy) {
            for (int ax = -4; ax <= 4; ax++) {
                for (int az = -4; az <= 4; az++) {
                    for (int k = y + tall + 2; k > y; k--) {
                        if (inside(x + ax, k, z + az) && cells[at(x + ax, k, z + az)] == id(leaf)) {
                            soft(x + ax, k + 1, z + az, Blocks.SNOW.getDefaultState());
                            break;
                        }
                    }
                }
            }
        }
    }

    private void round(int x, int y, int z, float r) {
        boolean birch = r < 0.6f;
        BlockState log = (birch ? Blocks.BIRCH_LOG : Blocks.OAK_LOG).getDefaultState(), leaf = leaf(birch ? Blocks.BIRCH_LEAVES : Blocks.OAK_LEAVES);
        int trunk = birch ? 6 + (int) (r * 4) : 5;
        for (int i = 0; i < trunk; i++) {
            set(x, y + i, z, log);
        }
        blob(x, y + trunk - 1, z, birch ? 2.4f : 3.1f, birch ? 2.8f : 2.4f, leaf, 26);
    }

    private void plants() {
        boolean snow = winter();
        BlockState grass = Blocks.SHORT_GRASS.getDefaultState(), fern = Blocks.FERN.getDefaultState();
        Block[] flowers = switch (place) {
            case CHERRY -> new Block[]{Blocks.BLUE_ORCHID, Blocks.ALLIUM, Blocks.CORNFLOWER};
            case PINES -> new Block[]{Blocks.BROWN_MUSHROOM, Blocks.LILY_OF_THE_VALLEY, Blocks.FERN};
            default -> new Block[]{Blocks.OXEYE_DAISY, Blocks.POPPY, Blocks.DANDELION, Blocks.AZURE_BLUET};
        };
        for (int x = 1; x < W - 1; x++) {
            for (int z = 1; z < D - 1; z++) {
                float dx = x - CX, dz = z - CZ, dist = (float) Math.sqrt(dx * dx + dz * dz), r = rnd(x, z, 31);
                int g = top(x, z);
                if (g < 0) {
                    if (!snow && r < 0.035f && lake(x, z) > 0.45f) {
                        soft(x, LAKE + 1, z, Blocks.LILY_PAD.getDefaultState());
                    }
                    continue;
                }
                boolean soil = palette.get(cells[at(x, g, z)]).isOf(Blocks.GRASS_BLOCK);
                if (snow) {
                    if (palette.get(cells[at(x, g, z)]).isOpaque()) {
                        soft(x, g + 1, z, Blocks.SNOW.getDefaultState().with(Properties.LAYERS, r < 0.12f ? 2 : 1));
                    }
                    continue;
                }
                if (g == BASE && lake(x, z) < 1.12f && noise(x / 4f, z / 4f, 33) > 0.70f && r < 0.45f) {
                    int tall = 1 + (int) (r * 6.6f);
                    for (int k = 1; k <= tall; k++) {
                        soft(x, g + k, z, Blocks.SUGAR_CANE.getDefaultState());
                    }
                    continue;
                }
                if (!soil || dist > 74) {
                    continue;
                }
                float patch = noise(x / 5f, z / 5f, 32);
                if (place == TitleWorld.Place.CHERRY && noise(x / 7f, z / 7f, 34) > 0.60f && r < 0.6f) {
                    int amount = 1 + (int) (rnd(x, z, 35) * 4);
                    soft(x, g + 1, z, Blocks.PINK_PETALS.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.fromHorizontalQuarterTurns((int) (r * 40) & 3))
                            .with(Properties.FLOWER_AMOUNT, amount));
                } else if (r < 0.018f + 0.035f * patch) {
                    soft(x, g + 1, z, flowers[(int) (rnd(x, z, 36) * flowers.length)].getDefaultState());
                } else if (r < 0.12f + 0.36f * patch && dist > 5) {
                    soft(x, g + 1, z, place == TitleWorld.Place.PINES && r > 0.2f ? fern : grass);
                }
            }
        }
    }

    /** Where the decorated tree stands in winter. */
    private static int[] tree() {
        return new int[]{CX + 15, CZ - 24};
    }

    private void lamp(int x, int y, int z, float reach) {
        lamps.add(new float[]{x + 0.5f, y + 0.5f, z + 0.5f, reach});
    }

    private void extras() {
        if (winter()) {
            int[] t = tree();
            int g = top(t[0], t[1]);
            spruce(t[0], g + 1, t[1], 13, false);
            lamp(t[0], g + 4, t[1], 15);
            // The snowman by the lake.
            int sx = CX - 17, sz = CZ - 13, sg = top(sx, sz);
            if (sg > 0) {
                set(sx, sg + 1, sz, Blocks.SNOW_BLOCK.getDefaultState());
                set(sx, sg + 2, sz, Blocks.SNOW_BLOCK.getDefaultState());
                set(sx, sg + 3, sz, Blocks.CARVED_PUMPKIN.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.SOUTH));
            }
        }
        // A few lanterns on posts round the lake.
        int[][] posts = {{-29, -20}, {9, -31}, {-9, -38}};
        for (int[] p : posts) {
            int x = CX + p[0], z = CZ + p[1], g = top(x, z);
            if (g > 0 && !(winter() && p[0] == 9)) {
                set(x, g + 1, z, Blocks.SPRUCE_FENCE.getDefaultState());
                set(x, g + 2, z, Blocks.LANTERN.getDefaultState());
                lamp(x, g + 2, z, 9);
            }
        }
    }

    // ------------------------------------------------------------------ the mesh

    private boolean solid(int x, int y, int z) {
        return inside(x, y, z) && opaque[cells[at(x, y, z)]];
    }

    private void mesh() {
        int n = palette.size();
        opaque = new boolean[n];
        leaves = new boolean[n];
        BlockStateModel[] models = new BlockStateModel[n];
        var manager = MinecraftClient.getInstance().getBlockRenderManager();
        for (int i = 1; i < n; i++) {
            BlockState s = palette.get(i);
            leaves[i] = s.getBlock() instanceof LeavesBlock;
            opaque[i] = !leaves[i] && s.isOpaqueFullCube();
            models[i] = manager.getModel(s);
        }
        List<BlockModelPart> parts = new ArrayList<>();
        Random random = Random.create(1);
        for (int y = 0; y < H; y++) {
            for (int z = 0; z < D; z++) {
                for (int x = 0; x < W; x++) {
                    int c = cells[at(x, y, z)];
                    if (c == 0) {
                        continue;
                    }
                    parts.clear();
                    random.setSeed(x * 3129871L ^ z * 116129781L ^ y);
                    models[c].addParts(random, parts);
                    BlockState s = palette.get(c);
                    float ox = 0, oz = 0;
                    boolean plant = !opaque[c] && !leaves[c] && !s.isOf(Blocks.SPRUCE_FENCE) && !s.isOf(Blocks.LANTERN) && !s.isOf(Blocks.SNOW);
                    if (plant && !s.isOf(Blocks.PINK_PETALS) && !s.isOf(Blocks.LILY_PAD) && !s.isOf(Blocks.SUGAR_CANE)) {
                        ox = (rnd(x, z, 41) - 0.5f) * 0.5f;
                        oz = (rnd(x, z, 42) - 0.5f) * 0.5f;
                    }
                    int kind = leaves[c] ? LEAF : s.isOf(Blocks.LANTERN) ? GLOW : plant && !s.isOf(Blocks.LILY_PAD) ? SWAY : SOLID;
                    boolean far = (x - CX) * (x - CX) + (z - CZ) * (z - CZ) > 34 * 34;
                    for (Direction d : Direction.values()) {
                        int nx = x + d.getOffsetX(), ny = y + d.getOffsetY(), nz = z + d.getOffsetZ();
                        if (!inside(nx, ny, nz) || solid(nx, ny, nz)) {
                            continue;
                        }
                        int nc = cells[at(nx, ny, nz)];
                        // Between two leaves one face is enough; it is seen from both sides.
                        if (leaves[c] && leaves[nc] && (far || d.getDirection() == Direction.AxisDirection.NEGATIVE)) {
                            continue;
                        }
                        if (opaque[c] && nc != 0 && palette.get(nc).isOf(Blocks.SNOW) && d == Direction.UP) {
                            continue;
                        }
                        for (BlockModelPart p : parts) {
                            for (BakedQuad q : p.getQuads(d)) {
                                quad(q, s, x, y, z, ox, oz, kind, opaque[c] || leaves[c]);
                            }
                        }
                    }
                    for (BlockModelPart p : parts) {
                        for (BakedQuad q : p.getQuads(null)) {
                            quad(q, s, x, y, z, ox, oz, kind, false);
                        }
                    }
                }
            }
        }
        // The surface of the lake.
        int kind = winter() ? ICE : WATER;
        var sprite = MinecraftClient.getInstance().getBlockRenderManager().getModel(Blocks.ICE.getDefaultState()).particleSprite();
        for (int x = 0; x < W; x++) {
            for (int z = 0; z < D; z++) {
                if (ground[z * W + x] >= 0) {
                    continue;
                }
                room();
                float wy = LAKE + 0.88f;
                float[][] v = {{x, z}, {x, z + 1}, {x + 1, z + 1}, {x + 1, z}};
                for (float[] p : v) {
                    vertex(p[0] - CX, wy - BASE - 1, p[1] - CZ, 0xFFFFFFFF, sprite.getFrameU(p[0] - x), sprite.getFrameV(p[1] - z), kind, 0,
                            lit(p[0], wy, p[1]), shadow(p[0], wy + 0.05f, p[1]), 0, 1, 0);
                }
                quads++;
            }
        }
    }

    private int tint(BlockState s, int x, int z) {
        float n = noise(x / 9f, z / 9f, 51);
        if (s.isOf(Blocks.CHERRY_LEAVES)) {
            return 0xFFFFFFFF;
        }
        if (s.isOf(Blocks.LILY_PAD)) {
            return 0xFF2F8A3A;
        }
        if (s.isOf(Blocks.SPRUCE_LEAVES)) {
            return winter() ? 0xFF5E8F74 : 0xFF61996A;
        }
        if (s.isOf(Blocks.BIRCH_LEAVES)) {
            return 0xFF80A755;
        }
        if (s.isOf(Blocks.OAK_LEAVES)) {
            return 0xFF6FA83E;
        }
        int a = switch (place) {
            case CHERRY -> 0xFF8FC45A;
            case PINES -> 0xFF7FB074;
            case WINTER -> 0xFF80B497;
            default -> 0xFF86BD55;
        };
        float k = 0.88f + 0.2f * n;
        return 0xFF000000 | Math.min(255, (int) ((a >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((a >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((a & 255) * k));
    }

    private void quad(BakedQuad q, BlockState s, int x, int y, int z, float ox, float oz, int kind, boolean cube) {
        room();
        int color = q.hasTint() ? tint(s, x, z) : 0xFFFFFFFF;
        if (kind == LEAF) {
            // Trees differ a little from each other.
            float k = 0.90f + 0.18f * noise(x / 4f, z / 4f, 52);
            color = 0xFF000000 | Math.min(255, (int) ((color >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((color >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((color & 255) * k));
        }
        Direction f = q.face();
        for (int i = 0; i < 4; i++) {
            Vector3fc p = q.getPosition(i);
            long uv = q.getTexcoords(i);
            float ao = cube ? occlusion(x, y, z, f, p) : kind == SWAY ? 0.70f + 0.30f * Math.min(1f, p.y()) : 1f;
            float px = x + p.x() + ox, py = y + p.y(), pz = z + p.z() + oz;
            float nx = kind == SWAY ? 0 : f.getOffsetX(), ny = kind == SWAY ? 1 : f.getOffsetY(), nz = kind == SWAY ? 0 : f.getOffsetZ();
            float sh = kind == LEAF ? crown(px, py, pz) : shadow(px + nx * 0.06f + (x + 0.5f - px) * 0.08f, py + ny * 0.06f + (cube ? 0f : 0.3f), pz + nz * 0.06f + (z + 0.5f - pz) * 0.08f);
            int sway = kind == SWAY && p.y() > 0.3f && !s.isOf(Blocks.PINK_PETALS) ? 1 : 0;
            vertex(px - CX, py - BASE - 1, pz - CZ, color & 0xFFFFFF | Math.round(ao * 255) << 24, Float.intBitsToFloat((int) (uv >> 32)), Float.intBitsToFloat((int) uv),
                    kind, sway, lit(px, py, pz), sh, nx, ny, nz);
        }
        quads++;
    }

    private float occlusion(int x, int y, int z, Direction f, Vector3fc p) {
        int nx = x + f.getOffsetX(), ny = y + f.getOffsetY(), nz = z + f.getOffsetZ();
        int sx = p.x() > 0.5f ? 1 : -1, sy = p.y() > 0.5f ? 1 : -1, sz = p.z() > 0.5f ? 1 : -1;
        boolean a, b, c;
        switch (f.getAxis()) {
            case X -> {
                a = shade(nx, ny + sy, nz);
                b = shade(nx, ny, nz + sz);
                c = shade(nx, ny + sy, nz + sz);
            }
            case Y -> {
                a = shade(nx + sx, ny, nz);
                b = shade(nx, ny, nz + sz);
                c = shade(nx + sx, ny, nz + sz);
            }
            default -> {
                a = shade(nx + sx, ny, nz);
                b = shade(nx, ny + sy, nz);
                c = shade(nx + sx, ny + sy, nz);
            }
        }
        int n = a && b ? 3 : (a ? 1 : 0) + (b ? 1 : 0) + (c ? 1 : 0);
        return 1f - 0.17f * n;
    }

    private boolean shade(int x, int y, int z) {
        if (!inside(x, y, z)) {
            return false;
        }
        int c = cells[at(x, y, z)];
        return opaque[c] || leaves[c];
    }

    /** Whether moon or sun reach this point: 0 or 1. */
    private float shadow(float x, float y, float z) {
        for (float t = 0.05f; t < 26f; t += 0.55f) {
            float py = y + light.y * t;
            if (py >= H) {
                break;
            }
            if (shade((int) Math.floor(x + light.x * t), (int) Math.floor(py), (int) Math.floor(z + light.z * t))) {
                return 0f;
            }
        }
        return 1f;
    }

    /** Leaves shine through: only what lies deep in the crown is dark. */
    private float crown(float x, float y, float z) {
        int hits = 0;
        for (float t = 0.6f; t < 7f; t += 0.8f) {
            if (shade((int) Math.floor(x + light.x * t), (int) Math.floor(y + light.y * t), (int) Math.floor(z + light.z * t))) {
                hits++;
            }
        }
        return hits <= 3 ? 1f : 0f;
    }

    private float lit(float x, float y, float z) {
        float best = 0f;
        for (float[] l : lamps) {
            float dx = x - l[0], dy = y - l[1], dz = z - l[2];
            float k = 1f - (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / l[3];
            if (k > 0f) {
                best = Math.max(best, k * k);
            }
        }
        return best;
    }

    private void room() {
        if (out.remaining() < STRIDE * 4) {
            ByteBuffer b = ByteBuffer.allocateDirect(out.capacity() * 2).order(ByteOrder.nativeOrder());
            out.flip();
            out = b.put(out);
        }
    }

    private void vertex(float x, float y, float z, int argb, float u, float v, int kind, int extra, float light, float shadow, float nx, float ny, float nz) {
        out.putFloat(x).putFloat(y).putFloat(z);
        out.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
        out.putFloat(u).putFloat(v);
        out.putShort((short) (kind + extra * 16)).putShort((short) (Math.round(Math.min(1f, light) * 127f) + (shadow > 0.5f ? 128 : 0)));
        out.put((byte) Math.round(nx * 127)).put((byte) Math.round(ny * 127)).put((byte) Math.round(nz * 127)).put((byte) 0);
    }

    // ------------------------------------------------------------------ what floats in the air

    private void speck(float x, float y, float z, int argb, int kind, int size, float seed) {
        room();
        float[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (float[] k : c) {
            vertex(x, y, z, argb, k[0], k[1], kind, size, seed, 1f, 0, 1, 0);
        }
        quads++;
    }

    private void drift() {
        java.util.Random r = new java.util.Random(5);
        int[] petals = {0xFFF6B8DA, 0xFFFFD3E8, 0xFFE79AC8};
        if (place == TitleWorld.Place.CHERRY || winter()) {
            int n = winter() ? 900 : 260;
            for (int i = 0; i < n; i++) {
                // Falls through a box of 12 blocks over the ground in front of the viewer.
                speck(r.nextFloat() * 74 - 34, r.nextFloat() * 12, -9 - r.nextFloat() * 40, winter() ? 0xFFFFFFFF : petals[i % 3], DRIFT, winter() ? 1 : 2, r.nextFloat());
            }
        }
        if (!winter()) {
            for (int i = 0; i < 46; i++) {
                float x = r.nextFloat() * 60 - 32, z = -7 - r.nextFloat() * 36;
                int g = Math.max(BASE, top(Math.round(x) + CX, Math.round(z) + CZ));
                speck(x, g - BASE + 0.4f + r.nextFloat() * 2.2f, z, 0xFFD9FF7A, FLY, 1, r.nextFloat());
            }
            return;
        }
        // Lights on the tree and a star on top.
        int[] t = tree();
        int g = top(t[0], t[1]);
        int[] bulbs = {0xFFFF5148, 0xFFFFC94F, 0xFF5BE07F, 0xFF5CB0FF, 0xFFFF86D0};
        int k = 0;
        for (int y = g + 2; y < g + 17; y++) {
            for (int x = t[0] - 5; x <= t[0] + 5; x++) {
                for (int z = t[1] - 5; z <= t[1] + 5; z++) {
                    if (!inside(x, y, z) || !leaves[cells[at(x, y, z)]] || rnd(x * 5 + y, z * 3 + y, 61) > 0.42f) {
                        continue;
                    }
                    Direction[] sides = {Direction.SOUTH, Direction.EAST, Direction.WEST};
                    Direction d = sides[k % 3];
                    if (!shade(x + d.getOffsetX(), y, z + d.getOffsetZ())) {
                        speck(x + 0.5f + d.getOffsetX() * 0.58f - CX, y + 0.45f - BASE - 1, z + 0.5f + d.getOffsetZ() * 0.58f - CZ, bulbs[k % bulbs.length], GLOW, 3, r.nextFloat());
                    }
                    k++;
                }
            }
        }
        speck(t[0] + 0.5f - CX, g + 1 + 15.6f - BASE - 1, t[1] + 0.5f - CZ, 0xFFFFE27A, GLOW, 12, 0f);
    }
}
