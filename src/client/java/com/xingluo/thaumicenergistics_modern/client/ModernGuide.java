package com.xingluo.thaumicenergistics_modern.client;

import appeng.client.gui.style.ScreenStyle;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 界面样式文档里 {@code helpTopic} 到指南页的桥。
 *
 * <p>AE2 的 {@code AEBaseScreen} 拿 {@code helpTopic} 时一律按 {@code ae2:} 命名空间拼（
 * {@code AppEng.makeId}），所以原生字段只能指向 AE2 自己那本指南；本模组的页面写在 TECE 那本
 * （{@code <ns>:guide}）里，需要自己解析。</p>
 *
 * <p>约定的取值是完整页 id，可带锚点：{@code <namespace>:<page>.md[#anchor]}，例如
 * {@code thaumicenergistics_ce:arcane-encoding.md}。指南 id 由同一命名空间推出（{@code <ns>:guide}），
 * 页面归属只写在 json 里，代码不再持有任何页名。</p>
 *
 * <p>不含冒号的取值（AE2 自己的写法，如 {@code wireless_terminals}）原样放行，交给 AE2 的默认逻辑。</p>
 */
public final class ModernGuide {

    /** 页 id 与指南 id 的命名空间，属于 AE2 自己的指南，不走本桥。 */
    private static final String AE2_NAMESPACE = "ae2";

    private static final String GUIDE_PATH = "guide";

    private ModernGuide() {}

    /** 一条已解析的指南指向。 */
    public record Topic(ResourceLocation guide, PageAnchor anchor) {}

    /** 从界面样式读 {@code helpTopic}；没有声明或属于 AE2 自己的指南时返回 {@code null}。 */
    public static @Nullable Topic fromStyle(ScreenStyle style) {
        return style == null ? null : parse(style.getHelpTopic());
    }

    public static @Nullable Topic parse(@Nullable String helpTopic) {
        if (helpTopic == null || helpTopic.isBlank()) {
            return null;
        }
        String page = helpTopic;
        String fragment = null;
        int sep = page.indexOf('#');
        if (sep != -1) {
            fragment = page.substring(sep + 1);
            page = page.substring(0, sep);
        }
        if (page.indexOf(':') == -1) {
            return null;
        }
        ResourceLocation pageId = ResourceLocation.tryParse(page);
        if (pageId == null || AE2_NAMESPACE.equals(pageId.getNamespace())) {
            return null;
        }
        PageAnchor anchor = fragment == null || fragment.isBlank()
                ? PageAnchor.page(pageId)
                : new PageAnchor(pageId, fragment);
        return new Topic(ResourceLocation.fromNamespaceAndPath(pageId.getNamespace(), GUIDE_PATH), anchor);
    }

    public static void open(@Nullable Player player, Topic topic) {
        if (player == null || topic == null) {
            return;
        }
        GuidesCommon.openGuide(player, topic.guide(), topic.anchor());
    }
}
