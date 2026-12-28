package dev.aqua.client.render.font;

import dev.aqua.client.Aqua;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Aqua's menu in another language. The code speaks English; just before a text is measured or drawn, a whole text that
 * is in the list is exchanged. What is not in the list stays English.
 */
public final class Tr {
    public enum Language implements EnumSetting.Displayable {
        AUTO("As Minecraft"), ENGLISH("English"), RUSSIAN("Русский");
        private final String label;

        Language(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private static Map<String, String> russian;
    private static boolean on;
    private static long checked;

    private Tr() {}

    private static boolean wanted() {
        if (Aqua.ui() == null) {
            return false;
        }
        Language l = Aqua.ui().language.get();
        if (l == Language.AUTO) {
            var m = MinecraftClient.getInstance().getLanguageManager();
            return m != null && m.getLanguage().startsWith("ru");
        }
        return l == Language.RUSSIAN;
    }

    private static Map<String, String> load() {
        Map<String, String> m = new HashMap<>(1024);
        try (InputStream in = Tr.class.getResourceAsStream("/assets/aqua/lang/menu_ru.tsv");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
                int t = l.indexOf('\t');
                if (t > 0) {
                    m.put(l.substring(0, t), l.substring(t + 1));
                }
            }
        } catch (Exception e) {
            Problems.report("Russian texts", e);
        }
        return m;
    }

    public static String t(String text) {
        long now = System.currentTimeMillis();
        if (now - checked > 200) {
            checked = now;
            on = wanted();
            if (on && russian == null) {
                russian = load();
            }
        }
        if (!on || text == null || text.length() > 160) {
            return text;
        }
        String r = russian.get(text);
        return r == null ? text : r;
    }
}
