package dev.aqua.client.donut.market;

import dev.aqua.client.donut.kit.GlassScreen;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The Donut SMP window: one place for each part of the server's economy. */
public final class MarketScreen extends GlassScreen {
    private static final List<Place> PLACES = List.of(
            new Place("home", "Home", Icon.GRID),
            new Place("m", "Market", null),
            new Place("auction", "Auction House", Icon.BOX),
            new Place("watch", "Watch List", Icon.BELL),
            new Place("orders", "Orders", Icon.EDIT),
            new Place("shop", "Shop", Icon.HANGER),
            new Place("sell", "Sell", Icon.EXPORT),
            new Place("p", "Players", null),
            new Place("players", "Player Stats", Icon.PERSON),
            new Place("boards", "Leaderboards", Icon.STAR),
            new Place("baltop", "Baltop", Icon.GAUGE),
            new Place("y", "You", null),
            new Place("money", "Money", Icon.PULSE),
            new Place("pad", "Quick Commands", Icon.COMMAND),
            new Place("about", "How it works", Icon.INFO));

    private final Map<String, Page> pages = new LinkedHashMap<>();
    private String place;

    public MarketScreen(String place, @Nullable Screen parent) {
        super("Donut SMP", parent);
        this.place = place;
        pages.put("home", new HomePage(this));
        pages.put("auction", new AuctionPage(this));
        pages.put("watch", new WatchPage(this));
        pages.put("orders", new OrdersPage(this));
        pages.put("shop", new TilesPage(this, false));
        pages.put("sell", new SellPage(this));
        pages.put("players", new PlayersPage(this));
        pages.put("boards", new BoardsPage(this, false));
        pages.put("baltop", new BoardsPage(this, true));
        pages.put("money", new MoneyPage(this));
        pages.put("pad", new TilesPage(this, true));
        pages.put("about", new AboutPage(this));
    }

    public void show(String to) {
        if (pages.containsKey(to) && !to.equals(place)) {
            go(to);
            turned();
        }
    }

    void showAuctions(String search) {
        ((AuctionPage) pages.get("auction")).search(search);
        show("auction");
    }

    void showPlayer(String name) {
        ((PlayersPage) pages.get("players")).look(name);
        show("players");
    }

    @Override
    protected List<Place> places() {
        return PLACES;
    }

    @Override
    public String place() {
        return place;
    }

    @Override
    protected void go(String to) {
        place = to;
    }

    private Page page() {
        return pages.get(place);
    }

    @Override
    protected String heading() {
        return page().title;
    }

    @Override
    protected String tagline() {
        return page().tagline();
    }

    @Override
    protected float tools(Kit k, float right, float cy) {
        return page().tools(k, right, cy);
    }

    @Override
    protected void body(Kit k, float x, float y, float w, float h) {
        page().draw(k, x, y, w, h);
    }

    @Override
    protected void foot(Kit k, float x, float y, float w, float h) {
        boolean here = DonutLink.here();
        if (k.card("foot", x, y, w, h, 13, false)) {
            show("about");
        }
        dev.aqua.client.render.R2D.circle(k.ctx, x + 16, y + 18, 3.5f, k.fade(here ? Kit.GOOD : Kit.WARN));
        k.label(DonutLink.onDonut() ? "On Donut SMP" : here ? "Allowed here" : "Not on Donut SMP", x + 27, y + 18, 11.5f, Weight.MEDIUM, k.text(), w - 34);
        dev.aqua.client.render.R2D.circle(k.ctx, x + 16, y + 36, 3.5f, k.fade(Prices.size() > 0 ? Kit.GOOD : Kit.WARN));
        k.label(Prices.size() == 0 ? "No prices seen yet" : Amount.full(Prices.size()) + (Prices.size() == 1 ? " price seen" : " prices seen"), x + 27, y + 36, 11.5f, Weight.MEDIUM, k.text(), w - 34);
    }

    @Override
    protected boolean shortcut(KeyInput in) {
        return page().key(in);
    }

    @Override
    protected GlassScreen copy() {
        return new MarketScreen(place, null);
    }

    @Override
    public void removed() {
        Prices.save();
        Seen.save();
        super.removed();
    }
}
