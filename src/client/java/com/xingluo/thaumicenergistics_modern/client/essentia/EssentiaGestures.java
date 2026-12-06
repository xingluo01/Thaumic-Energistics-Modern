package com.xingluo.thaumicenergistics_modern.client.essentia;

import appeng.helpers.InventoryAction;
import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.common.RepoSlot;
import appeng.menu.me.common.MEStorageMenu;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.beiwu.thaumicenergistics_ce.menu.slot.ContainerSlot;
import com.xingluo.thaumicenergistics_modern.essentia.EssentiaContainerCapacity;
import com.xingluo.thaumicenergistics_modern.mixin.MEStorageScreenCraftViewAccessor;
import com.xingluo.thaumicenergistics_modern.essentia.EssentiaGesturePolicy;
import com.xingluo.thaumicenergistics_modern.essentia.network.EssentiaDepositRequest;
import com.xingluo.thaumicenergistics_modern.essentia.network.EssentiaFillRequest;
import com.xingluo.thaumicenergistics_modern.essentia.network.EssentiaTakePhialRequest;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * 源质手势的唯一实现：任何 {@link MEStorageScreen} 都套这一套点击语义。
 *
 * <p>手势只依赖光标、主手、槽位与网格行，不依赖 {@code ScreenEssentiaTerminalBase} 的私有状态。
 * 源质终端家族（源质终端、奥术合成终端、奥术编码终端及其无线宿主）与普通、合成、样板、
 * AE2WTLib 无线通用终端都从这里取判据；服务端动作统一由 {@code ModernEssentiaOps} 执行。</p>
 *
 * <p>键位与 TECE 原手势一致（玩家不该在两个终端里学到两套操作）：</p>
 * <ul>
 *   <li>左键点源质行：光标空 → 取一整瓶；拿着空容器 → 灌进容器（shift 灌满整叠手持堆）；
 *       拿着满容器 → 提示右键倒空。</li>
 *   <li>右键：拿着满容器点网格行 → 倒进网络；shift+右键玩家槽位 → 在槽位处倒空。</li>
 *   <li>左键拿着装了源质的容器点非源质行、shift+滚轮：拦下并提示，避免把装满源质的安瓿
 *       当普通物品存进网络。空罐子与空安瓿按普通物品存取。</li>
 * </ul>
 */
public final class EssentiaGestures {

    private EssentiaGestures() {}

    /** @return true 表示这次点击已被手势吃掉，调用方不再交给原版/AE2。 */
    public static boolean mouseClicked(
            MEStorageScreen<?> screen,
            int leftPos,
            int topPos,
            double mouseX,
            double mouseY,
            int button) {
        MEStorageMenu menu = screen.getMenu();
        Slot hit = slotAt(menu, leftPos, topPos, mouseX, mouseY);
        if (button == 1 && modern$rightClick(menu, hit)) {
            return true;
        }
        return button == 0 && modern$leftClick(screen, hit);
    }

    /** shift+滚轮在 AE2 里是「往网络里塞一个」，对装着源质的容器不是想要的语义；空容器不拦。 */
    public static boolean mouseScrolled(
            MEStorageScreen<?> screen, int leftPos, int topPos, double mouseX, double mouseY) {
        MEStorageMenu menu = screen.getMenu();
        if (!Screen.hasShiftDown() || !modern$isHoldingContainer(menu)) {
            return false;
        }
        if (!(slotAt(menu, leftPos, topPos, mouseX, mouseY) instanceof RepoSlot)) {
            return false;
        }
        modern$tell(menu, "thaumicenergistics_ce.gui.essentia.store_with_right_click");
        return true;
    }

    private static boolean modern$leftClick(MEStorageScreen<?> screen, @Nullable Slot hit) {
        MEStorageMenu menu = screen.getMenu();
        if (!(hit instanceof RepoSlot repoSlot)) {
            return false;
        }
        var entry = repoSlot.getEntry();
        boolean overEssentia = entry != null && entry.getWhat() instanceof AEssentiaKey;
        if (!overEssentia) {
            // 左键不是存放路径；光标上装了源质的容器交给 AE2，整叠安瓿会被当普通物品存掉。
            if (modern$isHoldingContainer(menu)) {
                modern$tell(menu, "thaumicenergistics_ce.gui.essentia.store_with_right_click");
                return true;
            }
            return false;
        }

        ItemStack container = modern$heldContainer(menu);
        var aspectId = ((AEssentiaKey) entry.getWhat()).getId();
        if (container.isEmpty()) {
            // 源质注册了容器策略后，AE2 会把空手点击当成装填（FILL_ITEM），走不到自己的
            // 合成判断；可合成但没有存量的行要在这里替它发单。
            // 「只显示可合成」视图模式下点任何一行都是下单（AE2 的 shouldCraftOnClick 第一条），
            // 否则玩家在这个视图里点一下会去抽瓶。
            if (((MEStorageScreenCraftViewAccessor) screen).modern$isViewOnlyCraftable()
                    || (entry.getStoredAmount() == 0L && entry.isCraftable())) {
                menu.handleInteraction(entry.getSerial(), InventoryAction.AUTO_CRAFT);
                return true;
            }
            // 桶同款：空手点源质行，取一个空瓶灌满。
            PacketDistributor.sendToServer(new EssentiaTakePhialRequest(menu.containerId, aspectId));
            return true;
        }
        if (EssentiaContainerCapacity.canFill(
                container, aspectId, menu.getPlayerInventory().player.level())) {
            PacketDistributor.sendToServer(new EssentiaFillRequest(
                    menu.containerId, aspectId, modern$whereHeld(menu), Screen.hasShiftDown()));
            return true;
        }
        // 满容器左键不倒：那会把刚取出的一瓶倒回网络。倒空只走右键。
        modern$tell(menu, "thaumicenergistics_ce.gui.essentia.empty_with_right_click");
        return true;
    }

    private static boolean modern$rightClick(MEStorageMenu menu, @Nullable Slot hit) {
        if (Screen.hasShiftDown() && hit != null && menu.isPlayerSideSlot(hit)) {
            ItemStack inSlot = hit.getItem();
            if (!EssentiaGesturePolicy.interceptsPlainItemClick(
                    EssentiaFillHelper.isSupportedContainer(inSlot),
                    !EssentiaFillHelper.isContainerEmpty(inSlot))) {
                return false;
            }
            int where = menu.slots.indexOf(hit);
            if (where < 0) {
                // -1 与服务端的「光标」撞车，会把光标上的东西倒了。
                return false;
            }
            PacketDistributor.sendToServer(new EssentiaDepositRequest(menu.containerId, where));
            return true;
        }

        ItemStack container = modern$heldContainer(menu);
        if (hit instanceof RepoSlot && !container.isEmpty() && !EssentiaFillHelper.isContainerEmpty(container)) {
            PacketDistributor.sendToServer(
                    new EssentiaDepositRequest(menu.containerId, modern$whereHeld(menu)));
            return true;
        }
        return false;
    }

    /** 只拦装了源质的容器：空罐子与空安瓿仍要能左键、shift+滚轮按普通物品存进网络。 */
    private static boolean modern$isHoldingContainer(MEStorageMenu menu) {
        ItemStack carried = menu.getCarried();
        return !carried.isEmpty()
                && EssentiaGesturePolicy.interceptsPlainItemClick(
                        EssentiaFillHelper.isSupportedContainer(carried),
                        !EssentiaFillHelper.isContainerEmpty(carried));
    }

    /** 光标优先，光标空时回退主手——AE2 自己的倒空也只看光标，主手那瓶否则永远倒不了。 */
    private static ItemStack modern$heldContainer(MEStorageMenu menu) {
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty()) {
            return EssentiaFillHelper.isSupportedContainer(carried) ? carried : ItemStack.EMPTY;
        }
        ItemStack mainHand = menu.getPlayerInventory().player.getMainHandItem();
        return EssentiaFillHelper.isSupportedContainer(mainHand) ? mainHand : ItemStack.EMPTY;
    }

    private static int modern$whereHeld(MEStorageMenu menu) {
        return menu.getCarried().isEmpty() ? ContainerSlot.MAIN_HAND : ContainerSlot.CURSOR;
    }

    private static void modern$tell(MEStorageMenu menu, String key) {
        menu.getPlayerInventory().player.displayClientMessage(Component.translatable(key), true);
    }

    /**
     * 按几何位置现算鼠标落在哪一格。不用 {@code hoveredSlot}：它由 mouseMoved 更新，
     * 按下的那一刻可能还没算，判据落空就会把整只安瓿交给 AE2。
     * 松弛 1px 与 {@code AbstractContainerScreen.isHovering} 一致，否则格子之间那条缝会成盲区。
     */
    private static @Nullable Slot slotAt(MEStorageMenu menu, int leftPos, int topPos, double mouseX, double mouseY) {
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) {
                continue;
            }
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            if (mouseX >= x - 1 && mouseX < x + 17 && mouseY >= y - 1 && mouseY < y + 17) {
                return slot;
            }
        }
        return null;
    }
}
