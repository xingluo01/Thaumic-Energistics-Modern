package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * 跨命名空间的数据资源生成器。
 *
 * <p>Curios 的 {@code curios:curio} 标签与 Thaumaturge 的
 * {@code thaumaturge:item/base_aspects} 数据地图必须以各自前置的命名空间命名文件，
 * 放在本模组自己的 data 目录无效。这里用生成器在 runData 时写到正确位置，
 * 源码侧不直接创建前置命名空间下的文件。
 */
public final class ArcaneEncodingData {

    private ArcaneEncodingData() {}

    /** 由 {@link ArcaneEncodingAddon#register(IEventBus)} 调用。 */
    public static void register(IEventBus bus) {
        bus.addListener(ArcaneEncodingData::onGatherData);
    }

    private static void onGatherData(GatherDataEvent event) {
        event.addProvider(new DataProvider() {
            @Override
            public CompletableFuture<?> run(CachedOutput output) {
                Path root = event.getGenerator().getPackOutput().getOutputFolder();
                Path curio = root.resolve("data/curios/tags/item/curio.json");
                Path aspects = root.resolve("data/thaumaturge/data_maps/item/base_aspects.json");
                return CompletableFuture.allOf(
                        DataProvider.saveStable(output, curioTag(), curio),
                        DataProvider.saveStable(output, baseAspects(), aspects));
            }

            @Override
            public String getName() {
                return "Arcane Encoding Addon Data";
            }
        });
    }

    private static JsonObject curioTag() {
        JsonObject root = new JsonObject();
        root.addProperty("replace", false);
        JsonArray values = new JsonArray();
        values.add(ThaumicEnergisticsModern.MOD_ID + ":wireless_arcane_encoding_terminal");
        root.add("values", values);
        return root;
    }

    private static JsonObject baseAspects() {
        JsonObject root = new JsonObject();
        root.addProperty("_note", "Only entries owned by thaumicenergistics_modern; entries from TECE are merged from its own file.");
        JsonObject values = new JsonObject();
        values.add("thaumicenergistics_modern:arcane_encoding_terminal",
                aspects(entry("cognitio", 8), entry("fabrico", 6), entry("praecantatio", 4), entry("ordo", 4)));
        values.add("thaumicenergistics_modern:wireless_arcane_encoding_terminal",
                aspects(entry("fabrico", 6), entry("vinculum", 6), entry("cognitio", 4), entry("potentia", 4)));
        root.add("values", values);
        return root;
    }

    private static JsonArray aspects(JsonObject... entries) {
        JsonArray array = new JsonArray();
        for (JsonObject entry : entries) {
            array.add(entry);
        }
        return array;
    }

    private static JsonObject entry(String aspect, int amount) {
        JsonObject entry = new JsonObject();
        entry.addProperty("aspect", "thaumaturge:" + aspect);
        entry.addProperty("amount", amount);
        return entry;
    }
}
