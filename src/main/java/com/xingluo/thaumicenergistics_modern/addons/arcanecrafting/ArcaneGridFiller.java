package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.helpers.ICraftingGridMenu;
import appeng.util.inv.PlayerInternalInventory;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.mixin.MEStorageMenuAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 按客户端传来的候选表把奥术合成终端的九宫格写满。
 *
 * <p>语义对齐 AE2 的 {@code FillCraftingGridFromRecipePacket.handleOnServer}：先把与新配方无关的
 * 旧料退回网络/背包，再逐格从网络取 1 个、取不到就从玩家背包拿。区别只在选料一步——
 * AE2 把模板包成 {@code Ingredient} 再按存量挑，而 {@code Ingredient.ItemValue} 的匹配只认物品、
 * 不认组件，成组的水晶变体会被抹平成同一种；这里直接按候选栈的物品+组件比对。</p>
 *
 * <p>候选表按「网络存量 + 背包携带量」降序取用，与上游客户端 {@code pickSuppliable} 的口径一致：
 * 标签配方（如 {@code #vis_crystals}）里挑一种玩家真拿得出的，固定格（带组件钉死）只有一个候选。</p>
 */
public final class ArcaneGridFiller {

    private ArcaneGridFiller() {}

    /**
     * @param craftMissing Ctrl 语义：填完仍空着、但配方确实要东西的格子，按 AE2 的
     *                     {@code FillCraftingGridFromRecipePacket} 同款做法向合成服务下单
     */
    public static void fill(
            MenuArcaneCraftingTerminal menu, Player player, List<List<ItemStack>> cells, boolean craftMissing) {
        InternalInventory grid = menu.getCraftingMatrix();
        if (grid == null) {
            return;
        }
        MEStorage storage = ((MEStorageMenuAccessor) menu).modern$storage();
        IEnergySource energy = ((MEStorageMenuAccessor) menu).modern$energySource();
        IActionSource action = menu.getActionSource();
        PlayerInternalInventory playerInv = new PlayerInternalInventory(menu.getPlayerInventory());
        IGridNode node = menu.getGridNode();
        KeyCounter cached = node == null ? null : node.getGrid().getStorageService().getCachedInventory();
        boolean touchedStorage = false;

        for (int cell = 0; cell < grid.size(); cell++) {
            List<ItemStack> candidates = cell < cells.size() ? cells.get(cell) : List.of();
            ItemStack current = grid.getStackInSlot(cell);
            if (!current.isEmpty()) {
                if (modern$matches(candidates, current)) {
                    continue;
                }
                // 旧料先退网络再退背包；两边都塞不下就留在格子里，不为了腾位置把玩家的东西吞掉。
                ItemStack leftover = modern$pushOut(current, energy, storage, action, playerInv);
                touchedStorage |= leftover.getCount() != current.getCount();
                if (!leftover.isEmpty()) {
                    grid.setItemDirect(cell, leftover);
                    continue;
                }
                grid.setItemDirect(cell, ItemStack.EMPTY);
            }
            if (candidates.isEmpty()) {
                continue;
            }
            ItemStack placed = modern$takeOne(menu, player, candidates, cached, energy, storage, action);
            grid.setItemDirect(cell, placed);
            touchedStorage |= !placed.isEmpty();
        }

        // 与 AE2 一致：网格变了要让结果槽重算，网络被取过料要让存储缓存失效。
        menu.slotsChanged(grid.toContainer());
        if (touchedStorage && node != null) {
            node.getGrid().getStorageService().invalidateCache();
        }
        if (craftMissing) {
            modern$orderMissing(menu, grid, cells);
        }
        menu.broadcastChanges();
    }

    /**
     * 把缺的格子交给合成服务下单：每格一个 {@link ICraftingGridMenu.AutoCraftEntry}，
     * 用该格候选表里第一个能形成 {@link AEItemKey} 的栈（组件跟着走，不会把元始魔力订成一号水晶）。
     *
     * <p>面板没有节点（无线终端离线）时不打单，免得发一个注定失败的下单请求。</p>
     */
    private static void modern$orderMissing(
            MenuArcaneCraftingTerminal menu, InternalInventory grid, List<List<ItemStack>> cells) {
        if (menu.getGridNode() == null) {
            return;
        }
        List<ICraftingGridMenu.AutoCraftEntry> orders = new ArrayList<>();
        for (int cell = 0; cell < grid.size(); cell++) {
            if (!grid.getStackInSlot(cell).isEmpty()) {
                continue;
            }
            List<ItemStack> candidates = cell < cells.size() ? cells.get(cell) : List.of();
            for (ItemStack candidate : candidates) {
                AEItemKey key = candidate.isEmpty() ? null : AEItemKey.of(candidate);
                if (key != null) {
                    orders.add(new ICraftingGridMenu.AutoCraftEntry(key, List.of(cell)));
                    break;
                }
            }
        }
        if (!orders.isEmpty()) {
            menu.startAutoCrafting(orders);
        }
    }

    /** 格子里现有的东西是否已经在候选之内（物品与组件都要一致，数量不管）。 */
    private static boolean modern$matches(List<ItemStack> candidates, ItemStack stack) {
        for (ItemStack candidate : candidates) {
            if (!candidate.isEmpty() && ItemStack.isSameItemSameComponents(candidate, stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 从候选里取 1 个：先按存量排序逐个试网络，网络里都拿不到再按同一顺序翻玩家背包。
     * 全部落空返回空栈，该格留空——Ctrl 模式下缺料本就允许留空。
     */
    private static ItemStack modern$takeOne(
            MenuArcaneCraftingTerminal menu,
            Player player,
            List<ItemStack> candidates,
            KeyCounter cached,
            IEnergySource energy,
            MEStorage storage,
            IActionSource action) {
        List<ItemStack> ordered = new ArrayList<>(candidates.size());
        for (ItemStack candidate : candidates) {
            if (!candidate.isEmpty()) {
                ordered.add(candidate.copyWithCount(1));
            }
        }
        ordered.sort(Comparator.comparingLong(stack -> -modern$supply(stack, player, cached)));

        for (ItemStack candidate : ordered) {
            AEItemKey key = AEItemKey.of(candidate);
            if (key == null || storage == null) {
                continue;
            }
            long extracted = StorageHelper.poweredExtraction(energy, storage, key, 1L, action);
            if (extracted > 0L) {
                return candidate.copyWithCount((int) extracted);
            }
        }
        for (ItemStack candidate : ordered) {
            ItemStack taken = modern$takeFromPlayer(menu, player, candidate);
            if (!taken.isEmpty()) {
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }

    /** 网络存量 + 背包携带量；与上游客户端的 supplyOf 同口径，只是服务端看到的是真实数字。 */
    private static long modern$supply(ItemStack stack, Player player, KeyCounter cached) {
        AEItemKey key = AEItemKey.of(stack);
        long supply = key == null || cached == null ? 0L : cached.get(key);
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            ItemStack carried = inventory.items.get(slot);
            if (ItemStack.isSameItemSameComponents(carried, stack)) {
                supply += carried.getCount();
            }
        }
        return supply;
    }

    private static ItemStack modern$takeFromPlayer(
            MenuArcaneCraftingTerminal menu, Player player, ItemStack wanted) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            if (menu.isPlayerInventorySlotLocked(slot)) {
                continue;
            }
            ItemStack carried = inventory.items.get(slot);
            if (ItemStack.isSameItemSameComponents(carried, wanted)) {
                return carried.split(1);
            }
        }
        return ItemStack.EMPTY;
    }

    /** 先塞网络，剩下的交给玩家背包；返回仍放不下的部分。 */
    private static ItemStack modern$pushOut(
            ItemStack stack,
            IEnergySource energy,
            MEStorage storage,
            IActionSource action,
            PlayerInternalInventory playerInv) {
        ItemStack leftover = stack;
        AEItemKey key = AEItemKey.of(stack);
        if (key != null && storage != null) {
            long inserted = StorageHelper.poweredInsert(energy, storage, key, stack.getCount(), action);
            leftover = stack.copyWithCount(stack.getCount() - (int) inserted);
        }
        return leftover.isEmpty() ? leftover : playerInv.addItems(leftover);
    }
}
