package com.xingluo.thaumicenergistics_modern.addons.alchemicalfurnace;

import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 代理接口对外的单槽物品视图。
 *
 * <p>每次插入只收 1 个并立刻转给炉体的 {@code insertInput}，不生成掉落物、不经过碰撞箱。
 * 炉体一次只吃一件且会检查要素点数上限，这里先按同一口径预检，避免从 ME 拿出来的东西
 * 被炉体拒收后无处理解。</p>
 */
final class FurnaceInputHandler implements IItemHandler {

    private static final int MAX_POINTS = 250;

    private final BlockEntityAlchemicalFurnaceInterface entity;

    FurnaceInputHandler(BlockEntityAlchemicalFurnaceInterface entity) {
        this.entity = entity;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot != 0 || stack.isEmpty()) {
            return stack;
        }
        var furnace = AlchemicalFurnaceInterfaceAddon.furnaceOf(entity);
        if (furnace == null || !furnace.input().isEmpty()) {
            return stack;
        }
        int points = AspectIndexAccess.of(stack).totalAmount();
        if (points <= 0 || points > MAX_POINTS) {
            return stack;
        }
        if (!simulate && !furnace.insertInput(stack)) {
            return stack;
        }
        return stack.getCount() <= 1 ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - 1);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && !stack.isEmpty();
    }
}
