package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.api.inventories.InternalInventory;
import com.beiwu.thaumicenergistics_ce.item.WirelessArcaneCraftingTerminalMenuHost;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.AspectFilteredCrystalInventory;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ModernAddonComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 独立无线终端：偏好存在终端物品的数据组件里，换终端不串模式；晶体槽按槽位要素收紧插入规则。 */
@Mixin(value = WirelessArcaneCraftingTerminalMenuHost.class, remap = false)
public abstract class WirelessArcaneCraftingTerminalMenuHostMixin implements ArcanePaymentPreference {

    @Unique private AspectFilteredCrystalInventory modern$crystalFilter;

    /**
     * 无线宿主的晶体子容器本来没有过滤器，AE2 的容器转移能把任意晶体塞进去。
     * 包装一层按槽位要素校验；底层 {@code SupplierInternalInventory} 的对象不变，
     * 所以包装器可以一直复用。
     */
    @Inject(method = "crystalInventory", at = @At("RETURN"), cancellable = true, remap = false)
    private void modern$filterCrystals(CallbackInfoReturnable<InternalInventory> cir) {
        InternalInventory original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        if (modern$crystalFilter == null) {
            modern$crystalFilter = new AspectFilteredCrystalInventory(original);
        }
        cir.setReturnValue(modern$crystalFilter);
    }

    @Override
    public boolean crystalFirst() {
        return modern$stack()
                .getOrDefault(ModernAddonComponents.WIRELESS_ARCANE_CRYSTAL_FIRST.get(), false);
    }

    @Override
    public void setCrystalFirst(boolean value) {
        modern$stack().set(ModernAddonComponents.WIRELESS_ARCANE_CRYSTAL_FIRST.get(), value);
    }

    private ItemStack modern$stack() {
        return ((ItemMenuHost<?>) (Object) this).getItemStack();
    }
}
