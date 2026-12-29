package dev.aqua.gametest.sections;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Every {@link Section}, in the order the full suite runs them. */
public final class Sections {
    public static final Map<String, Supplier<Section>> ALL = new LinkedHashMap<>();

    static {
        ALL.put("menu", MenuSection::new);
        ALL.put("title", TitleSection::new);
        ALL.put("phone", PhoneSection::new);
        ALL.put("browser", BrowserSection::new);
        ALL.put("social", SocialSection::new);
        ALL.put("spatial", SpatialSection::new);
        ALL.put("donut", DonutSection::new);
        ALL.put("trapping", TrappingSection::new);
        ALL.put("models", ModelsSection::new);
        ALL.put("wearables", WearablesSection::new);
        ALL.put("glow", GlowSection::new);
        ALL.put("garage", GarageSection::new);
        ALL.put("hotbar", HotbarSection::new);
        ALL.put("hud", HudSection::new);
        ALL.put("world_fx", WorldFxSection::new);
        ALL.put("sparring", SparringSection::new);
        ALL.put("containers", ContainerSection::new);
        ALL.put("effects", EffectsSection::new);
        ALL.put("giveaway", GiveawaySection::new);
        ALL.put("season", SeasonSection::new);
        ALL.put("sky_lyrics_world", SkyLyricsWorldSection::new);
        ALL.put("materials", MaterialsSection::new);
        ALL.put("audit", AuditSection::new);
        ALL.put("region_map", RegionMapSection::new);
        ALL.put("auto_elytra", AutoElytraSection::new);
        ALL.put("smooth", SmoothSection::new);
        ALL.put("money", MoneySection::new);
        ALL.put("memory", MemorySection::new);
    }

    private Sections() {}
}
