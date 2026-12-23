package dev.aqua.client.stream.giveaway;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.aqua.client.stream.chat.ChatText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryOps;
import net.minecraft.util.Identifier;

/** What is being given away: words, an item copied from the inventory for show, or both. */
public final class Prize {
    public String text = "";
    /** A picture of the item. The real one stays where it is; handing it over is up to the player. */
    public ItemStack item = ItemStack.EMPTY;

    public Prize copy() {
        Prize p = new Prize();
        p.text = text;
        p.item = item.copy();
        return p;
    }

    /** "3× Netherite Ingot", the typed words, or "". */
    public String label() {
        if (!text.isBlank()) {
            return text;
        }
        return item.isEmpty() ? "" : (item.getCount() > 1 ? item.getCount() + "× " : "") + ChatText.clean(item.getName().getString(), 48);
    }

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("text", text);
        if (!item.isEmpty()) {
            o.addProperty("item", Registries.ITEM.getId(item.getItem()).toString());
            o.addProperty("count", item.getCount());
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world != null) {
                // Name, enchantments and the rest, so a special sword still looks special after a restart.
                ItemStack.CODEC.encodeStart(RegistryOps.of(JsonOps.INSTANCE, mc.world.getRegistryManager()), item).result()
                        .filter(e -> e.toString().length() < 20_000).ifPresent(e -> o.add("stack", e));
            }
        }
        return o;
    }

    static Prize fromJson(JsonElement e) {
        Prize p = new Prize();
        if (e == null || !e.isJsonObject()) {
            return p;
        }
        JsonObject o = e.getAsJsonObject();
        try {
            p.text = ChatText.clean(o.has("text") ? o.get("text").getAsString() : "", 48);
            MinecraftClient mc = MinecraftClient.getInstance();
            if (o.has("stack") && mc.world != null) {
                p.item = ItemStack.CODEC.parse(RegistryOps.of(JsonOps.INSTANCE, mc.world.getRegistryManager()), o.get("stack")).result().orElse(ItemStack.EMPTY);
            }
            if (p.item.isEmpty() && o.has("item")) {
                Identifier id = Identifier.tryParse(o.get("item").getAsString());
                if (id != null && Registries.ITEM.containsId(id)) {
                    p.item = new ItemStack(Registries.ITEM.get(id), Math.max(1, Math.min(99, o.get("count").getAsInt())));
                }
            }
        } catch (RuntimeException ignored) {
            // An item that no longer exists: the words are still there.
        }
        return p;
    }
}
