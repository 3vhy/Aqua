package dev.aqua.client.hud.widgets;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/**
 * The block under your crosshair: its name, the tool it needs (a tick when you hold it), how far a
 * crop has grown, and a line that fills as you mine it. Only the one block you look at, within reach.
 */
public final class BlockInfoWidget extends HudWidget {
    private final BoolSetting tool = add(new BoolSetting("tool", "Tool needed", true));
    private final BoolSetting growth = add(new BoolSetting("growth", "Crop growth", true));
    private final BoolSetting progress = add(new BoolSetting("progress", "Mining progress", true));

    private static final float H = 52f;
    private static final float ITEM = 30f;

    private final Anim shown = new Anim(0f, 160f);
    private final Anim mined = new Anim(0f, 90f);
    private BlockState state = Blocks.OAK_LOG.getDefaultState();
    private ItemStack icon = ItemStack.EMPTY;
    private String title = "";
    private String detail = "";
    private int detailTone;
    private boolean live;

    public BlockInfoWidget() {
        super("block_info", "Block Info", "Names the block you look at and the tool it needs.", Icon.BOX, false, Anchor.TOP_CENTER, 0, 74,
                "block", "tooltip", "looking at", "tool", "crop", "growth");
        hide(align);
    }

    @Override
    public void onTick() {
        live = false;
        if (mc.world == null || mc.player == null || !(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState s = mc.world.getBlockState(pos);
        if (s.isAir()) {
            return;
        }
        live = true;
        state = s;
        icon = new ItemStack(s.getBlock().asItem());
        read(s);
    }

    /** Fills in the two lines of text. */
    private void read(BlockState s) {
        title = s.getBlock().getName().getString();
        detail = "";
        detailTone = 0;
        if (growth.on()) {
            for (Property<?> p : s.getProperties()) {
                // "age" on things that grow; fire and kelp count age for other reasons.
                if (p instanceof IntProperty ip && p.getName().equals("age") && (s.isIn(BlockTags.CROPS) || s.isOf(Blocks.NETHER_WART)
                        || s.isOf(Blocks.SWEET_BERRY_BUSH) || s.isOf(Blocks.COCOA))) {
                    int max = ip.getValues().stream().mapToInt(Integer::intValue).max().orElse(1);
                    int pct = Math.round(s.get(ip) * 100f / max);
                    detail = pct >= 100 ? "Fully grown" : "Grown " + pct + "%";
                    detailTone = pct >= 100 ? 0xFF5BD98A : 0;
                    return;
                }
            }
            if (s.contains(Properties.HONEY_LEVEL)) {
                detail = "Honey " + s.get(Properties.HONEY_LEVEL) + " of 5";
                return;
            }
        }
        if (tool.on()) {
            String t = toolFor(s);
            if (s.getHardness(mc.world, BlockPos.ORIGIN) < 0) {
                detail = "Cannot be mined";
            } else if (t.isEmpty()) {
                detail = "Any tool";
            } else if (s.isToolRequired()) {
                boolean ok = mc.player.canHarvest(s);
                detail = (ok ? "" : "Needs ") + (ok ? Character.toUpperCase(t.charAt(0)) + t.substring(1) + " works" : article(t));
                detailTone = ok ? 0xFF5BD98A : 0xFFFFB547;
            } else {
                detail = "Fastest with " + article(t);
            }
        }
    }

    private static String article(String t) {
        return t.equals("shears") ? t : "aeiou".indexOf(t.charAt(0)) >= 0 ? "an " + t : "a " + t;
    }

    private static String toolFor(BlockState s) {
        if (s.isIn(BlockTags.PICKAXE_MINEABLE)) {
            return s.isIn(BlockTags.NEEDS_DIAMOND_TOOL) ? "diamond pickaxe" : s.isIn(BlockTags.NEEDS_IRON_TOOL) ? "iron pickaxe"
                    : s.isIn(BlockTags.NEEDS_STONE_TOOL) ? "stone pickaxe" : "pickaxe";
        }
        if (s.isIn(BlockTags.AXE_MINEABLE)) {
            return "axe";
        }
        if (s.isIn(BlockTags.SHOVEL_MINEABLE)) {
            return "shovel";
        }
        return s.isIn(BlockTags.HOE_MINEABLE) ? "hoe" : "";
    }

    /** The two lines shown now (for the tests). */
    public String[] text() {
        return new String[]{title, detail};
    }

    @Override
    public boolean hasContent() {
        return shown.target(live && mc.player != null).get() > 0.01f;
    }

    private void sample(boolean preview) {
        if (title.isEmpty() && preview) {
            title = "Diamond Ore";
            detail = "Needs an iron pickaxe";
            detailTone = 0xFFFFB547;
            icon = new ItemStack(Blocks.DIAMOND_ORE.asItem());
        }
    }

    @Override
    public float width(boolean preview) {
        sample(preview);
        float w = Math.max(HudKit.width(HudKit.fit(title, 240, 16f, Weight.SEMIBOLD), 16f, Weight.SEMIBOLD), HudKit.width(detail, HudKit.SMALL, Weight.MEDIUM));
        return 11 + ITEM + 11 + w + 16;
    }

    @Override
    public float height(boolean preview) {
        return H;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        float a = alpha * (preview && !live ? 1f : shown.get());
        float w = width(preview);
        HudKit.surface(ctx, this, 0, 0, w, H, HudKit.CARD_R, a);
        if (icon.isEmpty()) {
            HudKit.icon(ctx, this, Icon.BOX, 11 + 4, H / 2f - 11, 22, Colors.withAlpha(accentColor(), a));
        } else {
            HudKit.item(ctx, icon, 11, (H - ITEM) / 2f, ITEM);
        }
        float tx = 11 + ITEM + 11;
        boolean two = !detail.isEmpty();
        HudKit.text(ctx, this, HudKit.fit(title, 240, 16f, Weight.SEMIBOLD), tx, two ? H / 2f - 8.5f : H / 2f, 16f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
        if (two) {
            int c = detailTone != 0 ? Colors.lerp(detailTone, 0xFFFFFFFF, 0.2f) : HudKit.muted();
            HudKit.text(ctx, this, detail, tx, H / 2f + 10, HudKit.SMALL, Weight.MEDIUM, Colors.withAlpha(c, a));
        }
        int step = mc.interactionManager != null ? mc.interactionManager.getBlockBreakingProgress() : -1;
        float f = mined.target(progress.on() && live && step >= 0 ? (step + 1) / 10f : 0f).get();
        if (f > 0.01f) {
            Paint.fill(ctx, HudKit.CARD_R, H - 4.5f, (w - HudKit.CARD_R * 2) * f, 2.5f, 1.25f, Colors.withAlpha(accentColor(), a));
        }
    }
}
