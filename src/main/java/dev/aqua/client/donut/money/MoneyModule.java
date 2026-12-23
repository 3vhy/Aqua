package dev.aqua.client.donut.money;

import dev.aqua.client.donut.money.ui.MoneyScreen;
import dev.aqua.client.gui.Menus;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.KeySetting;

/** A Donut SMP money module with its own page: switching it on yourself opens the page. */
public abstract class MoneyModule extends Module {
    static final java.util.List<MoneyModule> ALL = new java.util.ArrayList<>();
    private final MoneyScreen.Tab tab;
    private final KeySetting openKey;
    /** Modules that are only a window switch themselves off again when it closes. */
    private final boolean windowOnly;
    private boolean opened;

    protected MoneyModule(String id, String name, String description, MoneyScreen.Tab tab, boolean windowOnly, String... keywords) {
        super(id, name, description, Category.DONUT, false, keywords);
        this.tab = tab;
        this.windowOnly = windowOnly;
        add(new ActionSetting("open", tab.title, "Open", this::open).describe("Opens this page"));
        openKey = windowOnly ? null : add(new KeySetting("open_key", "Open key")).describe("Opens the page in game");
        ALL.add(this);
        if (windowOnly) {
            hideFromModuleList();
        }
    }

    public final void open() {
        opened = true;
        // Next tick: the click that led here may still belong to the menu.
        mc.send(() -> {
            if (mc.world != null && !(mc.currentScreen instanceof MoneyScreen)) {
                mc.setScreen(new MoneyScreen(mc.currentScreen, tab));
            }
        });
    }

    @Override
    public void setEnabled(boolean on, boolean notify) {
        boolean before = isEnabled();
        super.setEnabled(on, notify);
        if (on && !before && isEnabled() && mc.world != null && MoneyScreen.byHand(notify, Menus.isMenu(mc.currentScreen))) {
            open();
        }
    }

    @Override
    public void onTick() {
        if (windowOnly && opened && !(mc.currentScreen instanceof MoneyScreen)) {
            opened = false;
            setEnabled(false, false);
        }
    }

    @Override
    public void onKeySetting(KeySetting key) {
        if (key == openKey) {
            open();
        }
    }
}
