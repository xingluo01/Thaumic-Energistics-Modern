package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.EssentiaCrystals;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.TerminalArcaneCraftingStore;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.recipe.IArcaneCraftingStore.Consumption;
import com.leclowndu93150.thaumaturge.api.transaction.TransactionContext;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneNetworkBridge;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneNetworkContext;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 无缝补货：在仓库核对完网格与晶体、写事务快照之前，把网络里的那一份先加到本地容器。
 * 原有 consume 照常扣本地，净效果就是「网格与晶体槽保持原样，成本记在 ME 网络」。
 * 只在本地恰好一份（或不足）时才动网络；本地有溢出份时保持上游的本地优先语义。
 */
@Mixin(value = TerminalArcaneCraftingStore.class, remap = false)
public abstract class TerminalArcaneCraftingStoreMixin {

    private static final int GRID_WIDTH = 3;
    private static final int CRYSTAL_SLOTS = 6;

    @Unique private @Nullable MEStorage modern$storage;
    @Unique private @Nullable IEnergySource modern$energy;
    @Unique private @Nullable IActionSource modern$action;

    /** 构造函数没有网络参数，从结果槽压入的本次点击上下文取值；其他调用方保持上游行为。 */
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void modern$captureNetwork(CallbackInfo ci) {
        ArcaneNetworkContext.Refs refs = ArcaneNetworkContext.current();
        if (refs == null) {
            return;
        }
        this.modern$storage = refs.storage();
        this.modern$energy = refs.energy();
        this.modern$action = refs.action();
    }

    @Inject(
            method = "hasCrystals",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private void modern$hasCrystals(AspectList needed, CallbackInfoReturnable<Boolean> cir) {
        if (needed == null || needed.isEmpty()) {
            cir.setReturnValue(true);
            return;
        }
        InternalInventory crystals = modern$crystals();
        for (Holder<IAspect> aspect : needed.aspects()) {
            int required = needed.amountOf(aspect);
            long found = 0;
            for (int slot = 0; slot < CRYSTAL_SLOTS; slot++) {
                Holder<IAspect> carried = EssentiaCrystals.aspectOf(crystals.getStackInSlot(slot));
                if (carried != null && carried.equals(aspect)) {
                    found += crystals.getStackInSlot(slot).getCount();
                }
            }
            if (found < required) {
                found += ArcaneNetworkBridge.available(modern$storage, modern$energy, modern$action, aspect);
            }
            // 用 long 比较：创造元件报 2.1G 时 int 相加会溢出成负数，误报材料变化。
            if (found < required) {
                cir.setReturnValue(false);
                return;
            }
        }
        cir.setReturnValue(true);
    }

    @Inject(
            method = "consume",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/recipe/arcane/TerminalArcaneCraftingStore$InventoryJournal;"
                            + "updateSnapshots(Lcom/leclowndu93150/thaumaturge/api/transaction/TransactionContext;)V",
                    shift = At.Shift.BEFORE,
                    remap = false),
            remap = false)
    private void modern$topUp(
            Consumption consumption, TransactionContext transaction, CallbackInfoReturnable<Boolean> cir) {
        if (modern$storage == null || modern$action == null || !ArcaneNetworkBridge.energized(modern$energy)) {
            return;
        }
        modern$topUpGrid();
        modern$topUpCrystals(consumption.crystals());
    }

    /** 网格优先吃本地溢出；恰好一格且网络有货时补一格，让原逻辑扣掉补货而保留玩家的摆盘。 */
    private void modern$topUpGrid() {
        InternalInventory grid = modern$grid();
        for (int y = 0; y < modern$height(); y++) {
            for (int x = 0; x < modern$width(); x++) {
                int slot = (modern$top() + y) * GRID_WIDTH + modern$left() + x;
                ItemStack current = grid.getStackInSlot(slot);
                if (current.isEmpty() || current.getCount() > 1 || current.getCount() >= current.getMaxStackSize()) {
                    continue;
                }
                AEItemKey key = AEItemKey.of(current);
                if (key == null) {
                    continue;
                }
                long got = ArcaneNetworkBridge.withdraw(modern$storage, modern$energy, modern$action, key, 1);
                if (got <= 0) {
                    continue;
                }
                ItemStack topped = current.copy();
                topped.grow(1);
                grid.setItemDirect(slot, topped);
            }
        }
    }

    /** 晶体本地多于一份时不动；不足或恰好一份时先从网络补齐，原逻辑扣完后本地回到原值。 */
    private void modern$topUpCrystals(@Nullable AspectList needed) {
        if (needed == null || needed.isEmpty()) {
            return;
        }
        InternalInventory crystals = modern$crystals();
        for (Holder<IAspect> aspect : needed.aspects()) {
            int want = needed.amountOf(aspect);
            long local = 0;
            for (int slot = 0; slot < CRYSTAL_SLOTS; slot++) {
                Holder<IAspect> carried = EssentiaCrystals.aspectOf(crystals.getStackInSlot(slot));
                if (carried != null && carried.equals(aspect)) {
                    local += crystals.getStackInSlot(slot).getCount();
                }
            }
            if (local > want) {
                continue;
            }
            AEItemKey key = AEItemKey.of(EssentiaCrystals.create(aspect, 1));
            if (key == null) {
                continue;
            }
            long got = ArcaneNetworkBridge.withdraw(modern$storage, modern$energy, modern$action, key, want);
            int remaining = ArcaneNetworkBridge.clampToInt(got);
            int dedicated = modern$dedicatedSlot(aspect);
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int slot = 0; slot < CRYSTAL_SLOTS && remaining > 0; slot++) {
                    ItemStack stack = crystals.getStackInSlot(slot);
                    if (stack.isEmpty()) {
                        // 只有该要素对应的槽位可以放新晶体；别的槽位由菜单锁定。
                        if (slot != dedicated) {
                            continue;
                        }
                        ItemStack added = EssentiaCrystals.create(
                                aspect, Math.min(remaining, EssentiaCrystals.create(aspect, 1).getMaxStackSize()));
                        crystals.setItemDirect(slot, added);
                        remaining -= added.getCount();
                        continue;
                    }
                    Holder<IAspect> carried = EssentiaCrystals.aspectOf(stack);
                    if (carried == null || !carried.equals(aspect)) {
                        continue;
                    }
                    int room = Math.max(0, stack.getMaxStackSize() - stack.getCount());
                    int put = Math.min(room, remaining);
                    if (put <= 0) {
                        continue;
                    }
                    ItemStack grown = stack.copy();
                    grown.grow(put);
                    crystals.setItemDirect(slot, grown);
                    remaining -= put;
                }
            }
            // 塞不进槽位的那部分必须退回网络，不能凭空吞掉。
            if (remaining > 0) {
                ArcaneNetworkBridge.giveBack(
                        modern$storage,
                        modern$energy,
                        modern$action,
                        AEItemKey.of(EssentiaCrystals.create(aspect, remaining)),
                        remaining);
            }
        }
    }

    /** 六个晶体槽按 menu 的 aspectOf 顺序锁定；找不到就只往已有同要素的槽里加。 */
    private int modern$dedicatedSlot(Holder<IAspect> aspect) {
        var key = aspect.unwrapKey().orElse(null);
        for (int slot = 0; slot < CRYSTAL_SLOTS; slot++) {
            if (MenuArcaneCraftingTerminal.aspectOf(slot).equals(key)) {
                return slot;
            }
        }
        return -1;
    }

    @org.spongepowered.asm.mixin.gen.Accessor("grid")
    abstract InternalInventory modern$grid();

    @org.spongepowered.asm.mixin.gen.Accessor("crystals")
    abstract InternalInventory modern$crystals();

    @org.spongepowered.asm.mixin.gen.Accessor("left")
    abstract int modern$left();

    @org.spongepowered.asm.mixin.gen.Accessor("top")
    abstract int modern$top();

    @org.spongepowered.asm.mixin.gen.Accessor("width")
    abstract int modern$width();

    @org.spongepowered.asm.mixin.gen.Accessor("height")
    abstract int modern$height();
}
