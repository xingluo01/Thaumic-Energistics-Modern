package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import appeng.api.inventories.InternalInventory;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.EssentiaCrystals;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;

/**
 * 六个晶体槽的插入闸门：槽位绑死的元质必须与晶体携带的要素一致。
 *
 * <p>TECE 的部件容器只按物品判断（{@code EssentiaCrystals.isCrystal}），无线宿主那两套甚至
 * 没有过滤器。AE2 的物品转移走的是容器 {@code isItemValid}，不走 {@code CrystalSlot.mayPlace}，
 * 因此「通用晶体」（无要素组件）或别的要素能塞进任意槽位，之后 {@code hasCrystals} 找不到
 * 需要的要素，合成就会被判成材料变化。这里把同一条规则补到容器层。</p>
 */
public final class AspectFilteredCrystalInventory implements InternalInventory {

    private final InternalInventory delegate;

    public AspectFilteredCrystalInventory(InternalInventory delegate) {
        this.delegate = delegate;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        Holder<IAspect> aspect = EssentiaCrystals.aspectOf(stack);
        return aspect != null && aspect.is(MenuArcaneCraftingTerminal.aspectOf(slot));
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
