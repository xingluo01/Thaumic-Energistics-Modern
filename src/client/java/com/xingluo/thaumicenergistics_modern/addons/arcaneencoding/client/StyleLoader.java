package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.client;

import appeng.client.gui.style.ScreenStyle;
import appeng.core.AppEng;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import java.io.BufferedReader;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * 读取本模块命名空间下的 AE2 样式文档。
 *
 * <p>AE2 的 {@code StyleManager.loadStyleDoc} 把路径硬编码到 {@code ae2:} 命名空间，
 * 因此本模块自己的 {@code thaumicenergistics_modern:screens/*.json} 不能走它。
 * 这里复刻其 include 合并语义：本模块路径走自己的命名空间，未命中的 include 回落到 AE2。
 */
public final class StyleLoader {

    private static final Map<String, ScreenStyle> CACHE = new HashMap<>();

    /** 需要按子键合并的对象，语义与 AE2 的 combineLayers 一致。 */
    private static final List<String> MERGED_KEYS =
            List.of("slots", "text", "palette", "images", "terminalStyle", "widgets", "tooltips");

    private StyleLoader() {}

    /** 传入以 {@code /screens/} 开头的路径，返回本模块命名空间下的样式。 */
    public static ScreenStyle load(String path) {
        ScreenStyle cached = CACHE.get(path);
        if (cached != null) {
            return cached;
        }
        JsonObject tree = loadMerged(path, new HashSet<>());
        ScreenStyle style = ScreenStyle.GSON.fromJson(tree, ScreenStyle.class);
        style.validate();
        CACHE.put(path, style);
        return style;
    }

    private static JsonObject loadMerged(String path, Set<String> visited) {
        // AE2 的 StyleManager 在加载前对含 .. 的路径做 URI 规范化。本模块沿用同一语义：
        // 先继承后声明，include 的层级顺序不变，只把 ../ 消解成合法资源路径。
        if (path.contains("..")) {
            path = URI.create(path).normalize().toString();
        }
        if (!visited.add(path)) {
            throw new IllegalStateException("Circular style include: " + path);
        }
        JsonObject own = read(path);
        List<JsonObject> layers = new ArrayList<>();
        if (own.has("includes") && own.get("includes").isJsonArray()) {
            String base = path.substring(0, path.lastIndexOf('/') + 1);
            for (JsonElement element : own.getAsJsonArray("includes")) {
                layers.add(loadMerged(base + element.getAsString(), visited));
            }
        }
        layers.add(own);
        return combine(layers);
    }

    private static JsonObject read(String path) {
        var manager = Minecraft.getInstance().getResourceManager();
        String relative = path.startsWith("/screens/") ? path.substring("/screens/".length()) : path;
        ResourceLocation own = ThaumicEnergisticsModern.id("screens/" + relative);
        ResourceLocation fallback = AppEng.makeId("screens/" + relative);
        // 顶层样式取本模块自己的；include 的 AE2 基础样式和 AE2WTLib 文档回落到 ae2 命名空间。
        var holder = manager.getResource(own)
                .or(() -> manager.getResource(fallback))
                .orElseThrow(() -> new IllegalStateException("Missing screen style: " + own + " / " + fallback));
        var resource = holder;
        try (BufferedReader reader = resource.openAsReader()) {
            JsonObject parsed = ScreenStyle.GSON.fromJson(reader, JsonObject.class);
            if (parsed == null) {
                throw new IllegalStateException("Empty screen style: " + own);
            }
            return parsed;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read screen style: " + own, e);
        }
    }

    private static JsonObject combine(List<JsonObject> layers) {
        JsonObject result = new JsonObject();
        for (JsonObject layer : layers) {
            for (Map.Entry<String, JsonElement> entry : layer.entrySet()) {
                result.add(entry.getKey(), entry.getValue());
            }
        }
        // 与 AE2 的 mergeObjectKeys 一致：只有至少一层声明了该键才写入合并结果。
        // 无条件写空对象会让缺省键变成“存在但内容不全”，例如 terminalStyle 变成 {}，
        // ScreenStyle.validate() 随即报 header is missing，屏幕直接打不开。
        for (String key : MERGED_KEYS) {
            JsonObject merged = null;
            for (JsonObject layer : layers) {
                JsonElement element = layer.get(key);
                if (element == null) {
                    continue;
                }
                if (!element.isJsonObject()) {
                    throw new IllegalStateException("Style key '" + key + "' must be an object: " + element);
                }
                if (merged == null) {
                    merged = new JsonObject();
                }
                for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                    merged.add(entry.getKey(), entry.getValue());
                }
            }
            if (merged != null) {
                result.add(key, merged);
            }
        }
        return result;
    }
}
