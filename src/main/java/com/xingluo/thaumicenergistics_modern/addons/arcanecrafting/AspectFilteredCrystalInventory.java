package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import appeng.api.inventories.InternalInventory;
import net.minecraft.world.item.ItemStack;

/**
 * 六个晶体槽的容器层闸门：一律拒收插入。
 *
 * <p>水晶只能由 JEI 配方转移写入（{@code MenuArcaneCraftingTerminal.fillRecipeCrystals}
 * 直接 {@code setItemDirect}），玩家点击、Shift-click、漏斗与 AE2 网络导入都不应进入。
 * 槽位层面的 {@code mayPlace} 由 {@code CrystalSlotMixin} 拒绝；这里是给绕过槽位、
 * 直接对容器 {@code insert} 的转移路径兜底。</p>
 */
public final class AspectFilteredCrystalInventory implements InternalInventory {

    private final InternalInventory delegate;

    public AspectFilteredCrystalInventory(InternalInventory delegate) {
        this.delegate = delegate;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public int size() {
        return delegate.size();
    }

    @Override
    public ItemStack getStackInSlot(int slotIndex) {
        return delegate.getStackInSlot(slotIndex);
    }

    @Override
    public void setItemDirect(int slotIndex, ItemStack stack) {
        delegate.setItemDirect(slotIndex, stack);
    }

    @Override
    public int getSlotLimit(int slot) {
        return delegate.getSlotLimit(slot);
    }
}
