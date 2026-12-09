package com.xingluo.thaumicenergistics_modern.integration.jei;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/**
 * 真正的 JEI 插件类，只由 JEI 扫描 {@code @JeiPlugin} 发现并加载。
 *
 * <p>JEI 是可选前置：没装 JEI 时这个类根本不会被加载，所以带 JEI 类型的代码
 * 全部留在这里，而主模组侧只调用 JEI 类型无关的安全门
 * {@link ModernJeiPlugin#init()}。
 *
 * <p>这里只移植配方转移那一段；源插件里的催化剂注册、幽灵原料、坩埚/灌注处理
 * 样板等属于 TECE 本体，不在本次迁移范围内。
 */
@JeiPlugin
public final class ArcaneEncodingJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "jei");

    /** 构造时打一行日志，便于区分"没被加载"和"加载了但沉默"。 */
    public ArcaneEncodingJeiPlugin() {
        ThaumicEnergisticsModern.LOGGER.info("JEI 插件已构造 ({})", UID);
        // 源质 key 的 JEI 配料转换要登记到 AE2 JEI 整合的注册表里；整合缺席时整段跳过，
        // 否则解析到该整合的类型会抛 NoClassDefFoundError。AE2JEI_MOD_ID 是编译期常量，
        // 取它不会触发 Ae2JeiEssentiaBridge 的类加载。
        if (ModList.get().isLoaded(Ae2JeiEssentiaBridge.AE2JEI_MOD_ID)) {
            Ae2JeiEssentiaBridge.registerIfAbsent();
        }
    }

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        // 注册带自带配方类型的处理器，而不是只给 IRecipeTransferInfo。
        // info 会被 JEI 的 BasicRecipeTransferHandler 包起来：它假定槽位一一对应，
        // 12 对 9 时会拒绝转移。
        // JEI 按菜单实际类查处理器，编码终端的两个具体菜单要各注册一个实例；
        // 只写抽象基类的话，按钮在任何一个形态上都不会出现。
        var helper = registration.getTransferHelper();
        for (var container : MenuArcaneEncodingTerminal.CONCRETE_TYPES) {
            registration.addRecipeTransferHandler(
                    new ArcaneEncodingRecipeTransfer(helper, container), ArcaneJeiRecipeType.arcane());
        }

        // 世界盐是特殊合成配方（没有配料表），既不在奥术配方类型里，也走不了普通的配料转移。
        // 两个终端的九宫格都能摆它，所以按容器类各挂一个处理器；配方类型用 JEI 的原版合成。
        registration.addRecipeTransferHandler(
                new SalisMundusRecipeTransfer(
                        helper, com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal.class),
                mezz.jei.api.constants.RecipeTypes.CRAFTING);
        for (var container : MenuArcaneEncodingTerminal.CONCRETE_TYPES) {
            registration.addRecipeTransferHandler(
                    new SalisMundusRecipeTransfer(helper, container),
                    mezz.jei.api.constants.RecipeTypes.CRAFTING);
        }
    }
}
