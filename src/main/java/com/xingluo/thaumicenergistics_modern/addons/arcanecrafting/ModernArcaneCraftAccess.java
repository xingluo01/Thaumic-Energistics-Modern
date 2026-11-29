package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import org.jspecify.annotations.Nullable;

/**
 * 由结果槽的 mixin 实现：取当前网格匹配到的配方 id。
 *
 * <p>Mixin 不能往目标类加非 private 的静态方法，所以用接口暴露实例方法。</p>
 */
public interface ModernArcaneCraftAccess {

    /** 网格为空或没有匹配配方时返回 null。 */
    @Nullable String modern$currentRecipeId();
}
