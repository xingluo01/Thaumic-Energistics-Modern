package com.xingluo.thaumicenergistics_modern.integration.jei;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.compat.jei.ingredient.AspectIngredientType;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import tamaized.ae2jeiintegration.api.integrations.jei.IngredientConverter;
import tamaized.ae2jeiintegration.api.integrations.jei.IngredientConverters;

/**
 * 把源质转换器塞进 AE2 JEI 整合的注册表。
 *
 * <p>单独一个类是有意的：{@code ae2jeiintegration} 是可选运行期 mod，在本模组的常规类里
 * 直接引用它的类型，没装整合时会在加载阶段抛 {@code NoClassDefFoundError}。调用点先用
 * loaded-mod 检查挡住，JVM 就不会解析到这个类。
 *
 * <p>注册按配料类型去重：若上游 TECE 之后把自带的转换器补回发布线，这里会检测到同类型
 * 已存在并跳过，不会重复注册也不会抛错。
 */
final class Ae2JeiEssentiaBridge {

    static final String AE2JEI_MOD_ID = "ae2jeiintegration";

    private Ae2JeiEssentiaBridge() {}

    static void registerIfAbsent() {
        IngredientConverter<AspectInstance> existing =
                IngredientConverters.getConverter(AspectIngredientType.INSTANCE);
        if (existing != null) {
            ThaumicEnergisticsModern.LOGGER.debug("AE2 JEI 整合已有源质转换器，跳过兜底注册。");
            return;
        }
        if (IngredientConverters.register(EssentiaKeyJeiConverter.INSTANCE)) {
            ThaumicEnergisticsModern.LOGGER.info("已注册源质 key 到 JEI 要素配料的转换器。");
        } else {
            ThaumicEnergisticsModern.LOGGER.debug("源质转换器已存在（并发注册），本次跳过。");
        }
    }
}
