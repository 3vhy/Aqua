package dev.aqua.client.hud.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.hotbar.CustomHotbar;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.Setting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Undo and redo for the HUD editor. A step is the whole HUD as text (which elements are on, where
 * they are and how they are set), taken when a change has come to rest, so one drag, one scroll or
 * one preset is one step.
 */
final class HudHistory {
    private static final int MAX = 60;

    private final Deque<String> undo = new ArrayDeque<>();
    private final Deque<String> redo = new ArrayDeque<>();
    private String now = snapshot();

    private static List<Module> modules() {
        List<Module> out = new ArrayList<>(Aqua.hud().widgets());
        CustomHotbar hot = Aqua.modules().get(CustomHotbar.class);
        if (hot != null) {
            out.add(hot);
        }
        return out;
    }

    static String snapshot() {
        JsonArray all = new JsonArray();
        for (Module m : modules()) {
            JsonObject o = new JsonObject();
            o.addProperty("on", m.isEnabled());
            JsonObject s = new JsonObject();
            for (Setting<?> st : m.settings()) {
                s.add(st.id(), st.toJson());
            }
            o.add("set", s);
            if (m instanceof HudWidget w) {
                o.add("at", w.layoutJson());
            }
            all.add(o);
        }
        return all.toString();
    }

    private static void restore(String state) {
        JsonArray all = JsonParser.parseString(state).getAsJsonArray();
        List<Module> list = modules();
        for (int i = 0; i < Math.min(all.size(), list.size()); i++) {
            Module m = list.get(i);
            JsonObject o = all.get(i).getAsJsonObject();
            JsonObject s = o.getAsJsonObject("set");
            for (Setting<?> st : m.settings()) {
                if (s.has(st.id())) {
                    st.fromJson(s.get(st.id()));
                }
            }
            if (m instanceof HudWidget w && o.has("at")) {
                w.layoutFromJson(o.getAsJsonObject("at"));
            }
            if (m.isEnabled() != o.get("on").getAsBoolean()) {
                m.setEnabled(o.get("on").getAsBoolean(), false);
            }
        }
        Aqua.config().markDirty();
    }

    /** Records a step if anything changed since the last one. */
    void commit() {
        String s = snapshot();
        if (s.equals(now)) {
            return;
        }
        undo.push(now);
        while (undo.size() > MAX) {
            undo.removeLast();
        }
        redo.clear();
        now = s;
    }

    boolean undo() {
        commit();
        return step(undo, redo);
    }

    boolean redo() {
        commit();
        return step(redo, undo);
    }

    private boolean step(Deque<String> from, Deque<String> to) {
        if (from.isEmpty()) {
            return false;
        }
        to.push(now);
        now = from.pop();
        restore(now);
        return true;
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }
}
