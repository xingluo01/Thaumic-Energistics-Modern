package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.implementations.menuobjects.ItemMenuHost;
import appeng.api.inventories.InternalInventory;
import com.beiwu.thaumicenergistics_ce.integration.ae2wtlib.AE2WTArcaneCraftingTerminalMenuHost;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.AspectFilteredCrystalInventory;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ModernAddonComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** AE2WTLib 无线终端：与独立无线终端共用同一数据组件；晶体槽按槽位要素收紧插入规则。 */
@Mixin(value = AE2WTArcaneCraftingTerminalMenuHost.class, remap = false)
public abstract class AE2WTArcaneCraftingTerminalMenuHostMixin implements ArcanePaymentPreference {

    @Unique private AspectFilteredCrystalInventory modern$crystalFilter;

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
