package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.integration.ae2wtlib;

import appeng.menu.SlotSemantic;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

/**
 * AE2WTLib 通用终端的纯门面入口。
 *
 * <p>外层只暴露常量与转发方法，自身的常量池不含
 * {@code ae2wtlib_api} 或 {@code ItemWT} 子类；所有可选依赖类型集中在私有静态类
 * {@link Impl} 中，缺 ae2wtlib 时不会被加载和验证。
 *
 * <p>{@code AddTerminalEvent} 是一次性回调列表，由 api 在 ITEM 的注册事件中触发，
 * 所以必须在模组构造阶段登记。
 */
public final class AE2WTIntegration {

    /** 编码终端的 WTDefinition 键，与 data 下的 universal_terminal 配方一致。 */
    public static final String ENCODING_TERMINAL_NAME = "thaumicenergistics_arcane_encoding";

    /** 通用终端切换按钮覆盖层的图集，两格各 16x16。 */
    private static final ResourceLocation STATES_SHEET =
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "textures/gui/states.png");

    private AE2WTIntegration() {}

    /** 编码终端物品工厂。 */
    public static Item createEncodingTerminal() {
        return Impl.createEncodingTerminal();
    }

    /** 给通用终端补登源质访问卡与 Vis 连接卡。 */
    public static void registerUniversalTerminalUpgrades() {
        Impl.registerUniversalTerminalUpgrades();
    }

    /** 把编码终端登记进通用终端体系。 */
    public static void registerTerminals() {
        Impl.registerTerminals();
    }

    /**
     * 直接读取 AE2WTLib 的奇点槽语义以触发其类初始化；缺依赖时返回 null。
     * 不能用 {@code SlotSemantics.get} 软查：该语义在 AE2WTLib 首次打开自身界面时才注册。
     */
    public static @Nullable SlotSemantic singularitySlotSemantic() {
        return Impl.singularitySlotSemantic();
    }

    /** 只在 ae2wtlib 在场后才加载的实现类。 */
    private static final class Impl {

        /** WTDefinition 按物品引用相等匹配，注册器与终端工厂必须共用同一个实例。 */
        private static Item encodingTerminal;

        private Impl() {}

        static SlotSemantic singularitySlotSemantic() {
            return de.mari_023.ae2wtlib.api.gui.AE2wtlibSlotSemantics.SINGULARITY;
        }

        static synchronized Item createEncodingTerminal() {
            if (encodingTerminal == null) {
                encodingTerminal = new AE2WTArcaneEncodingTerminalItem();
            }
            return encodingTerminal;
        }

        static void registerUniversalTerminalUpgrades() {
            var universalTerminal = de.mari_023.ae2wtlib.api.AE2wtlibAPI.getWUT();
            if (universalTerminal == net.minecraft.world.item.Items.AIR) {
                return;
            }
            appeng.api.upgrades.Upgrades.add(
                    com.beiwu.thaumicenergistics_ce.registry.TECEItems.ESSENTIA_ACCESS_CARD.get(),
                    universalTerminal,
                    1);
            appeng.api.upgrades.Upgrades.add(
                    com.beiwu.thaumicenergistics_ce.registry.TECEItems.VIS_CONNECTION_CARD.get(),
                    universalTerminal,
                    1);
        }

        static void registerTerminals() {
            de.mari_023.ae2wtlib.api.registration.AddTerminalEvent.register(event -> {
                var states = new de.mari_023.ae2wtlib.api.gui.Icon.Texture(STATES_SHEET, 256, 256);
                // 菜单类型传预先建好的实例：此刻 MENU 注册表还没轮到，DeferredHolder 尚未绑定。
                event.builder(ENCODING_TERMINAL_NAME,
                                AE2WTArcaneEncodingTerminalMenuHost::new,
                                ArcaneEncodingAddon.WIRELESS_MENU_TYPE,
                                (AE2WTArcaneEncodingTerminalItem) createEncodingTerminal(),
                                new de.mari_023.ae2wtlib.api.gui.Icon(16, 16, 16, 16, states))
                        .upgradeCount(2)
                        .hotkeyName("thaumicenergistics_modern.wireless_arcane_encoding_terminal")
                        .addTerminal();
            });
        }
    }
}
