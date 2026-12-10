package com.xingluo.thaumicenergistics_modern.mixin;

import com.leclowndu93150.thaumaturge.api.recipe.IArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.content.recipe.workbench.ArcaneCraftingRecipe;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisStorageAddon;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 奥术工作台的元件换档：把输入元件上的组件搬到产物上。
 *
 * <p>Thaumaturge 的 {@code assembleResult} 只给虚空罐和法杖做组件继承，其余配方一律产出干净的新物品。
 * 元件的源质内容、分区与升级卡都保存在组件里，直接换档会全部丢失。这里在产物生成之后补一次
 * {@link ItemStack#applyComponents}，条件是产物为本模组元件、且输入里存在档位更低的同族元件；
 * 只允许向上换档，所以复制过来的内容不会超过新容量。</p>
 *
 * <p>耦合点：注入点绑在 Thaumaturge 的静态方法 {@code assembleResult} 上，换了 Thaumaturge 版本
 * 或该方法改名、改变签名，这里会直接注入失败。</p>
 */
@Mixin(value = ArcaneCraftingRecipe.class, remap = false)
public abstract class ArcaneCellComponentCarryMixin {

    @Inject(method = "assembleResult", at = @At("RETURN"), cancellable = true, remap = false)
    private static void tem$carryCellComponents(ItemStack template, IArcaneCraftingInput input,
            CallbackInfoReturnable<ItemStack> cir) {
        ItemStack result = cir.getReturnValue();
        if (result == null || result.isEmpty()) {
            return;
        }
        int target = VisStorageAddon.cellTierIndex(result);
        if (target <= 0) {
            return;
        }
        for (ItemStack ingredient : input.items()) {
            int source = VisStorageAddon.cellTierIndex(ingredient);
            if (source >= 0 && source < target) {
                result.applyComponents(ingredient.getComponentsPatch());
                return;
            }
        }
    }
}
