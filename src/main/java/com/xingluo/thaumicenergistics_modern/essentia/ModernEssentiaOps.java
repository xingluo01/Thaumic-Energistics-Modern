package com.xingluo.thaumicenergistics_modern.essentia;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.menu.me.common.MEStorageMenu;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.beiwu.thaumicenergistics_ce.menu.slot.ContainerSlot;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaList;
import com.leclowndu93150.thaumaturge.content.item.LabelItem;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.mixin.MEStorageMenuAccessor;
import java.util.List;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 把源质手势的服务端动作从「源质终端家族」解耦出来，任何 {@link MEStorageMenu} 都能执行。
 *
 * <p>TECE 把这三个动作写在 {@code MenuEssentiaTerminalBase} 上，而它只被自家终端继承；
 * 普通 ME 终端、合成终端、样板终端既没有那张菜单表，也没有对应的载荷接收方。
 * 动作本身其实只依赖 {@code storage} / {@code energySource} / {@code actionSource}，
 * 这三样任何 ME 菜单都有，所以搬到这里复用 TECE 的 {@link EssentiaFillHelper} 即可，
 * 不重写填充/倒空/取瓶的判定与回滚逻辑。</p>
 *
 * <p>槽位编号沿用 TECE 的约定：{@code -1} 光标、{@code -2} 主手、{@code >= 0} 菜单槽位下标
 * （不是玩家背包下标——AE2 会把视图元件、升级槽排在玩家槽位前面）。</p>
 */
public final class ModernEssentiaOps {

    private ModernEssentiaOps() {}

    /** 把一份容器量的 {@code aspectId} 从网络抽进 {@code where} 处的容器。 */
    public static void fill(
            MEStorageMenu menu, Player player, int where, ResourceLocation aspectId, boolean wholeStack) {
        ItemStack container = containerAt(menu, player, where);
        if (container.isEmpty() || !EssentiaContainerCapacity.isSupported(container)) {
            return;
        }
        boolean moved = false;
        int turns = wholeStack ? container.getCount() : 1;
        for (int turn = 0;
                turn < turns && EssentiaContainerCapacity.canFill(container, aspectId, player.level());
                turn++) {
            if (!EssentiaContainerCapacity.fillFromNetwork(
                    player.level(), storage(menu), energy(menu), action(menu), player, container, aspectId)) {
                break;
            }
            moved = true;
        }
        if (moved) {
            menu.broadcastChanges();
        }
    }

    /** 光标空着时，从网络取一个空瓶灌满放到光标上；桶同款语义。 */
    public static void takePhial(MEStorageMenu menu, Player player, ResourceLocation aspectId) {
        ItemStack filled = EssentiaFillHelper.takeFilledPhial(
                player.level(), storage(menu), action(menu), player, aspectId);
        if (filled == null) {
            return;
        }
        if (menu.getCarried().isEmpty()) {
            menu.setCarried(filled);
        } else if (!player.getInventory().add(filled)) {
            player.drop(filled, false);
        }
        menu.broadcastChanges();
    }

    /** 把一个满容器倒进网络，空容器留在原位（或光标/主手）。 */
    public static void deposit(MEStorageMenu menu, Player player, int where) {
        if (where >= 0) {
            if (where >= menu.slots.size()) {
                return;
            }
            Slot slot = menu.slots.get(where);
            if (!menu.isPlayerSideSlot(slot)) {
                return;
            }
            ItemStack stack = slot.getItem();
            if (!EssentiaFillHelper.isSupportedContainer(stack)) {
                return;
            }
            // 标签的要素写在罐子的 aspect_filter 上；上游 detach 只交回裸标签，得先记下它。
            ResourceKey<IAspect> filter = stack.get(TTDataComponents.ASPECT_FILTER.get());
            EssentiaFillHelper.DepositResult result = EssentiaFillHelper.emptyIntoNetwork(
                    storage(menu), energy(menu), action(menu), player, stack);
            if (result == null) {
                return;
            }
            slot.set(settledEmptyJar(result.remaining(), labelsReturned(result)));
            settleOverflow(menu, player, result.overflow(), filter);
            menu.broadcastChanges();
            return;
        }

        ItemStack container = containerAt(menu, player, where);
        if (container.isEmpty() || !EssentiaFillHelper.isSupportedContainer(container)) {
            return;
        }
        ResourceKey<IAspect> filter = container.get(TTDataComponents.ASPECT_FILTER.get());
        EssentiaFillHelper.DepositResult result = EssentiaFillHelper.emptyIntoNetwork(
                storage(menu), energy(menu), action(menu), player, container);
        if (result == null) {
            return;
        }
        ItemStack left = settledEmptyJar(result.remaining(), labelsReturned(result));
        if (where == ContainerSlot.CURSOR) {
            menu.setCarried(left);
        } else {
            player.setItemInHand(InteractionHand.MAIN_HAND, left);
        }
        settleOverflow(menu, player, result.overflow(), filter);
        menu.broadcastChanges();
    }

    /**
     * 安置倒空后脱离罐体的部件。
     *
     * <p>标签先补回罐子原来的要素（上游 {@code TcRegistry.detachJarLabels} 交回的是裸标签，
     * {@code aspect_filter} 在这里就丢了，玩家再拿它去贴罐子贴不上），然后优先退回 ME 网络；
     * 网络收不下才落到背包，背包也满了掉脚边。其余部件（部分倒空留下的残罐）照旧交回玩家。</p>
     */
    private static void settleOverflow(MEStorageMenu menu, Player player, List<ItemStack> overflow,
            @Nullable ResourceKey<IAspect> filter) {
        for (ItemStack extra : overflow) {
            if (extra.isEmpty()) {
                continue;
            }
            ItemStack rest = isLabel(extra) ? intoNetwork(menu, markedLabel(extra, filter)) : extra;
            if (rest.isEmpty()) {
                continue;
            }
            if (!player.getInventory().add(rest)) {
                player.drop(rest, false);
            }
        }
    }

    /** 把裸标签换回带 {@code aspect_filter} 的标签；罐子本来没贴标签时什么都不会脱离，原样返回。 */
    private static ItemStack markedLabel(ItemStack labels, @Nullable ResourceKey<IAspect> filter) {
        if (filter == null) {
            return labels;
        }
        ItemStack marked = LabelItem.withAspect(filter);
        marked.setCount(labels.getCount());
        return marked;
    }

    /**
     * 让倒空后的罐子成为「与全新空罐完全一致的栈」。
     *
     * <p>上游 {@code emptyIntoNetwork} 交回的是 {@code stack.copy()} 上删过组件的副本。删除本身是干净的：
     * 两个源质键都不在物品原型里时，{@code PatchedDataComponentMap.remove} 直接抹掉补丁条目、不留墓碑。
     * 但只要某个键进了原型，同一次 remove 就会被改写成 {@code Optional.empty()} 墓碑，补丁图与全新栈
     * 不再相等，两口空罐便堆不到一起。这里按可见组件重建一个新栈——墓碑没有留存的位置，语义仍是空罐；
     * 多留的 {@code aspect_filter} 在上游已经把标签摘下交回时一并清掉。残罐（还留着源质）原样交回。</p>
     *
     * @param labelsReturned 上游是否已经把标签从罐子上摘下并交回
     */
    private static ItemStack settledEmptyJar(ItemStack jar, boolean labelsReturned) {
        if (jar.isEmpty()) {
            return jar;
        }
        EssentiaList contents = jar.get(TTDataComponents.ESSENTIA_CONTENTS.get());
        if (contents != null && !contents.isEmpty()) {
            return jar;
        }
        ItemStack clean = new ItemStack(jar.getItem(), jar.getCount());
        for (TypedDataComponent<?> component : jar.getComponents()) {
            apply(clean, component);
        }
        clean.remove(TTDataComponents.ESSENTIA_CONTENTS.get());
        if (labelsReturned) {
            clean.remove(TTDataComponents.ASPECT_FILTER.get());
        }
        if (ItemStack.isSameItemSameComponents(clean, jar)) {
            return jar;
        }
        ThaumicEnergisticsModern.LOGGER.info(
                "倒空后的罐子与全新空罐数据组件不等，已按可见组件重建：before={} after={}",
                jar.getComponentsPatch(),
                clean.getComponentsPatch());
        return clean;
    }

    /** 上游倒空成功时会把标签从罐子上摘下放进 overflow；用它判断罐子上的 {@code aspect_filter} 是否已处理。 */
    private static boolean labelsReturned(EssentiaFillHelper.DepositResult result) {
        return result.overflow().stream().anyMatch(ModernEssentiaOps::isLabel);
    }

    private static <T> void apply(ItemStack target, TypedDataComponent<T> component) {
        target.set(component.type(), component.value());
    }

    /** 标签优先退回网络；没能量或网络满时把收不下的部分交回调用方。 */
    private static ItemStack intoNetwork(MEStorageMenu menu, ItemStack stack) {
        AEItemKey key = AEItemKey.of(stack);
        if (key == null) {
            return stack;
        }
        long inserted = StorageHelper.poweredInsert(
                energy(menu), storage(menu), key, stack.getCount(), action(menu));
        if (inserted <= 0) {
            return stack;
        }
        return inserted >= stack.getCount()
                ? ItemStack.EMPTY
                : stack.copyWithCount((int) (stack.getCount() - inserted));
    }

    private static boolean isLabel(ItemStack stack) {
        return stack.getItem() == TTItems.LABEL.get();
    }

    /** 与 TECE 的 {@code containerAt} 一致：只认光标与主手，槽位填充不走这条。 */
    private static ItemStack containerAt(MEStorageMenu menu, Player player, int where) {
        if (where == ContainerSlot.CURSOR) {
            return menu.getCarried();
        }
        if (where == ContainerSlot.MAIN_HAND) {
            return player.getMainHandItem();
        }
        return ItemStack.EMPTY;
    }

    private static MEStorage storage(MEStorageMenu menu) {
        return ((MEStorageMenuAccessor) menu).modern$storage();
    }

    private static IEnergySource energy(MEStorageMenu menu) {
        return ((MEStorageMenuAccessor) menu).modern$energySource();
    }

    private static IActionSource action(MEStorageMenu menu) {
        return menu.getActionSource();
    }
}
