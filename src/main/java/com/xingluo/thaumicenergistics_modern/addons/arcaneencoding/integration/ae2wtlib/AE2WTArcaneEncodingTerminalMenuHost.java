package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.integration.ae2wtlib;

import appeng.api.inventories.InternalInventory;
import appeng.items.contents.StackDependentSupplier;
import appeng.menu.ISubMenu;
import appeng.menu.locator.ItemMenuHostLocator;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.InternalInventoryHost;
import appeng.util.inv.SupplierInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import com.beiwu.thaumicenergistics_ce.registry.TECEItems;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingDataComponents;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingMode;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.ArcaneEncodingItemStorage;
import de.mari_023.ae2wtlib.api.terminal.ItemWT;
import de.mari_023.ae2wtlib.api.terminal.WTMenuHost;
import java.util.function.BiConsumer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * 通用终端里奥术编码模式的宿主：九格网格与知识核心存在通用终端物品组件里。
 *
 * <p>组件与独立无线终端共用本模块的 {@link ArcaneEncodingDataComponents}；
 * 模式切换、升级卡与量子桥由 {@link WTMenuHost} 提供。
 */
public class AE2WTArcaneEncodingTerminalMenuHost extends WTMenuHost implements ArcaneEncodingItemStorage {

    private final InternalInventory grid;

    private final InternalInventory core;

    private final InternalInventory blanks;

    private final InternalInventory patternOutput;

    public AE2WTArcaneEncodingTerminalMenuHost(
            ItemWT item,
            Player player,
            ItemMenuHostLocator locator,
            BiConsumer<Player, ISubMenu> returnToMainMenu) {
        super(item, player, locator, returnToMainMenu);
        this.grid = container(ArcaneEncodingDataComponents.GRID.get(), 9, player, false);
        this.core = container(ArcaneEncodingDataComponents.CORE.get(), 1, player, true);
        this.blanks = container(ArcaneEncodingDataComponents.BLANKS.get(), 1, player, false);
        this.patternOutput = container(ArcaneEncodingDataComponents.OUTPUT.get(), 1, player, false);
    }

    /** 每个物品堆一份库存，写回时把整份倒进组件；每次从物品堆重建，换终端不会串。 */
    private InternalInventory container(
            DataComponentType<ItemContainerContents> type, int size, Player player, boolean coresOnly) {
        return new SupplierInternalInventory<>(new StackDependentSupplier<>(this::getItemStack, stack -> {
            var inventory = new AppEngInternalInventory(new InternalInventoryHost() {
                @Override
                public void saveChangedInventory(AppEngInternalInventory changed) {
                    stack.set(type, changed.toItemContainerContents());
                }

                @Override
                public boolean isClientSide() {
                    return player.level().isClientSide();
                }
            }, size);
            inventory.fromItemContainerContents(stack.getOrDefault(type, ItemContainerContents.EMPTY));
            if (coresOnly) {
                inventory.setFilter(new IAEItemFilter() {
                    @Override
                    public boolean allowInsert(InternalInventory inv, int slot, ItemStack candidate) {
                        return candidate.is(TECEItems.KNOWLEDGE_CORE.get());
                    }
                });
            }
            return inventory;
        }));
    }

    @Override
    public InternalInventory encodingGrid() {
        return grid;
    }

    @Override
    public InternalInventory encodingCore() {
        return core;
    }

    @Override
    public InternalInventory encodingBlankPatterns() {
        return blanks;
    }

    @Override
    public InternalInventory encodingPatternOutput() {
        return patternOutput;
    }

    @Override
    public int selectedEncodingPattern() {
        return getItemStack().getOrDefault(ArcaneEncodingDataComponents.SELECTED.get(), -1);
    }

    @Override
    public void setSelectedEncodingPattern(int index) {
        getItemStack().set(ArcaneEncodingDataComponents.SELECTED.get(), index);
    }






}
