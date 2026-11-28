package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.implementations.menuobjects.ItemMenuHost;
import com.beiwu.thaumicenergistics_ce.integration.ae2wtlib.AE2WTArcaneCraftingTerminalMenuHost;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ModernAddonComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** AE2WTLib 无线终端：与独立无线终端共用同一数据组件，缺 AE2WTLib 时本类不加载。 */
@Mixin(value = AE2WTArcaneCraftingTerminalMenuHost.class, remap = false)
public abstract class AE2WTArcaneCraftingTerminalMenuHostMixin implements ArcanePaymentPreference {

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
