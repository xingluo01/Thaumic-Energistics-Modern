package com.xingluo.thaumicenergistics_modern.integration.jei;

import mezz.jei.api.recipe.RecipeType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Thaumaturge 奥术工作台的 JEI 配方类型，借用而不另开分类：
 * 另起一个类型会让 JEI 显示的内容和玩家正在看的那一页不一致。
 *
 * <p>TECE 2.7.6 自带的 {@code ArcaneJeiRecipeType} 是包私有的（javap 核实：
 * {@code final class ... ArcaneJeiRecipeType} 且 {@code static arcane()} 非 public），
 * 无法从本模组引用，因此在这里按相同判据重建：
 *
 * <ul>
 *   <li>Thaumaturge 的 {@code ArcaneWorkbenchCategory.RECIPE_TYPE} 由
 *       {@code RecipeType.createFromVanilla(TTRecipeTypes.ARCANE.get())} 得到；</li>
 *   <li>{@code TTRecipeTypes.ARCANE} 注册名是 {@code thaumaturge:arcane_workbench}；</li>
 *   <li>{@code createFromVanilla} 取原版注册键作 UID，recipeClass 固定为
 *       {@code RecipeHolder.class}；</li>
 *   <li>JEI 19.57 的 {@code RecipeType.equals} 同时比较 recipeClass（同一对象）和 uid，
 *       {@code hashCode} 亦然。</li>
 * </ul>
 *
 * <p>所以这里用 {@code RecipeType.createRecipeHolderType(thaumaturge:arcane_workbench)}
 * 构造，和 Thaumaturge 的类型相等，JEI 才能把转移按钮挂到奥术配方上。
 * 本类只在 JEI 已安装时被触碰；用惰性持有类避免在类加载期解析 JEI 类型。
 */
final class ArcaneJeiRecipeType {

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath("thaumaturge", "arcane_workbench");

    private ArcaneJeiRecipeType() {}

    static RecipeType<RecipeHolder<?>> arcane() {
        return Holder.INSTANCE;
    }

    /** 惰性初始化：直到第一次调用 arcane() 才加载 JEI 的 RecipeType。 */
    private static final class Holder {
        @SuppressWarnings("unchecked")
        private static final RecipeType<RecipeHolder<?>> INSTANCE =
                (RecipeType<RecipeHolder<?>>) (RecipeType<?>) RecipeType.createRecipeHolderType(UID);
    }
}
