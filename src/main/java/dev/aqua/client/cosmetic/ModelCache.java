package dev.aqua.client.cosmetic;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Still models by what they look like (a key of names and colours). Keeps the most recently used ones
 * on the graphics card and frees the rest. Render thread only.
 */
public final class ModelCache {
    private record Key(Object what, float detail) {}

    private final int limit;
    private final Map<Key, GpuMesh> map = new LinkedHashMap<>(32, 0.75f, true);

    public ModelCache(int limit) {
        this.limit = limit;
    }

    /** The model for this key, building it (in the background) the first time it is asked for. */
    public GpuMesh get(Object what, float detail, Consumer<Mesh> builder) {
        Key k = new Key(what, detail);
        GpuMesh g = map.get(k);
        if (g == null) {
            g = GpuMesh.of(detail, builder).prepare();
            map.put(k, g);
            if (map.size() > limit) {
                var it = map.entrySet().iterator();
                it.next().getValue().close();
                it.remove();
            }
        }
        return g;
    }

    public int size() {
        return map.size();
    }
}
