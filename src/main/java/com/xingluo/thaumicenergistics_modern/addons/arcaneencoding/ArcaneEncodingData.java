package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.datagen.ThaumicEnergisticsRecipeProvider;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.server.packs.PackType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/**
 * 跨命名空间的数据资源生成器。
 *
 * <p>Curios 的 {@code curios:curio} 标签与 Thaumaturge 的
 * {@code thaumaturge:item/base_aspects} 数据地图必须以各自前置的命名空间命名文件，
 * 放在本模组自己的 data 目录无效。这里用生成器在 runData 时写到正确位置，
 * 源码侧不直接创建前置命名空间下的文件。
 *
 * <p>配方生成器也在这里注册；它同时负责加载前置以数据包形式提供的源质注册表，
 * 否则配方保存时无法解析 {@code thaumaturge:aspect}。
 */
public final class ArcaneEncodingData {

    private ArcaneEncodingData() {}

    /** 由 {@link ArcaneEncodingAddon#register(IEventBus)} 调用。 */
    public static void register(IEventBus bus) {
        bus.addListener(ArcaneEncodingData::onGatherData);
    }

    private static void onGatherData(GatherDataEvent event) {
        if (event.includeServer()) {
            event.addProvider(new ThaumicEnergisticsRecipeProvider(
                    event.getGenerator().getPackOutput(), event.getLookupProvider(),
                    event.getResourceManager(PackType.SERVER_DATA)));
        }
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
        values.add("thaumicenergistics_modern:crystal_silverwood_leaves",
                aspects(entry("herba", 3), entry("vitreus", 2), entry("auram", 1)));
        values.add("thaumicenergistics_modern:fat_silverwood_log",
                aspects(entry("herba", 20), entry("auram", 10), entry("vitreus", 5)));
        values.add("thaumicenergistics_modern:silverwood_crystal_shard",
                aspects(entry("vitreus", 2), entry("auram", 1)));
        values.add("thaumicenergistics_modern:vis_circuit_board",
                aspects(entry("instrumentum", 5), entry("fabrico", 5), entry("vitreus", 5), entry("praecantatio", 3)));
        values.add("thaumicenergistics_modern:vis_processor",
                aspects(entry("instrumentum", 3), entry("fabrico", 3), entry("vitreus", 3),
                        entry("praecantatio", 6), entry("potentia", 3)));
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
