package com.xingluo.thaumicenergistics_modern.addons.infusion;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;

/**
 * 注魔基座的单槽物品视图。
 *
 * <p>读写都落到基座自己的 {@code getItem/setItem} 上，基座那边已经带
 * {@code setChanged + syncToClient}，所以这里不再补账。模拟模式一律不落盘，
 * AE2 的存储总线与接口都会先模拟一次再决定要不要真放。</p>
 *
 * <p>槽容量固定 1 个：玩家右键放置时上游也只放 1 个（{@code BlockPedestal} 里
 * {@code setItem(source.copyWithCount(1))}），而注魔完成时祭坛是按整栈替换基座内容的，
 * 允许堆叠会把多出来的部分直接吞掉。</p>
 */
final class PedestalItemHandler implements IItemHandler {

    private final BlockEntityPedestal pedestal;

    PedestalItemHandler(BlockEntityPedestal pedestal) {
        this.pedestal = pedestal;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        // 上游 getItem() 返回的是活引用，直接交出去会被外部原地 shrink 绕过 setChanged/sync。
        return slot == 0 ? pedestal.getItem().copy() : ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot != 0 || stack.isEmpty()) {
            return stack;
        }
        ItemStack current = pedestal.getItem();
        int limit = Math.min(getSlotLimit(0), stack.getMaxStackSize());
        if (current.isEmpty()) {
            int moved = Math.min(limit, stack.getCount());
            if (!simulate) {
                pedestal.setItem(stack.copyWithCount(moved));
            }
            return remainder(stack, moved);
        }
        if (!ItemStack.isSameItemSameComponents(current, stack)) {
            return stack;
        }
        int space = limit - current.getCount();
        if (space <= 0) {
            return stack;
        }
        int moved = Math.min(space, stack.getCount());
        if (!simulate) {
            pedestal.setItem(current.copyWithCount(current.getCount() + moved));
        }
        return remainder(stack, moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != 0 || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack current = pedestal.getItem();
        if (current.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int moved = Math.min(amount, current.getCount());
        ItemStack result = current.copyWithCount(moved);
        if (!simulate) {
            pedestal.setItem(moved >= current.getCount()
                    ? ItemStack.EMPTY
                    : current.copyWithCount(current.getCount() - moved));
        }
        return result;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && !stack.isEmpty();
    }

    private static ItemStack remainder(ItemStack stack, int moved) {
        return moved >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }
}
