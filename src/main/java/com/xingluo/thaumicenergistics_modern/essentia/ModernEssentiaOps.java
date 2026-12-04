package com.xingluo.thaumicenergistics_modern.essentia;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import appeng.menu.me.common.MEStorageMenu;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.beiwu.thaumicenergistics_ce.menu.slot.ContainerSlot;
import com.xingluo.thaumicenergistics_modern.mixin.MEStorageMenuAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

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
            ItemStack left = EssentiaFillHelper.emptyIntoNetwork(
                    storage(menu), energy(menu), action(menu), player, stack);
            if (left != null) {
                slot.set(left);
                menu.broadcastChanges();
            }
            return;
        }

        ItemStack container = containerAt(menu, player, where);
        if (container.isEmpty() || !EssentiaFillHelper.isSupportedContainer(container)) {
            return;
        }
        ItemStack left = EssentiaFillHelper.emptyIntoNetwork(
                storage(menu), energy(menu), action(menu), player, container);
        if (left == null) {
            return;
        }
        if (where == ContainerSlot.CURSOR) {
            menu.setCarried(left);
        } else {
            player.setItemInHand(InteractionHand.MAIN_HAND, left);
        }
        menu.broadcastChanges();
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
