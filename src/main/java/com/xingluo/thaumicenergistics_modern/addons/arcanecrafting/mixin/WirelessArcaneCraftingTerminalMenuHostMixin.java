package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.implementations.menuobjects.ItemMenuHost;
import com.beiwu.thaumicenergistics_ce.item.WirelessArcaneCraftingTerminalMenuHost;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ModernAddonComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** 独立无线终端：偏好存在终端物品的数据组件里，换终端不串模式。 */
@Mixin(value = WirelessArcaneCraftingTerminalMenuHost.class, remap = false)
public abstract class WirelessArcaneCraftingTerminalMenuHostMixin implements ArcanePaymentPreference {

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
