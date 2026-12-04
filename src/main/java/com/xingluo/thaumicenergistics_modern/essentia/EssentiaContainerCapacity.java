package com.xingluo.thaumicenergistics_modern.essentia;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcRegistry;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKeyType;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaTransferFeedback;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaItemStorage;
import com.leclowndu93150.thaumaturge.api.essentia.ItemEssentiaTransferResult;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 源质容器的容量判据。所有终端共用，避免「安瓿按整瓶、其他容器按固定罐容量」两套规则。
 *
 * <p>安瓿的容量固定为 {@link EssentiaFillHelper#PHIAL_CAPACITY}，但整瓶装载由 Thaumaturge
 * 的 {@code ITEM_STORAGE} 能力表达（{@code wholeLoads}）。其余容器从
 * {@link IEssentiaItemStorage#capacity(Holder)} 读自己的上限，没注册该能力时退回
 * TECE 的键类型容量。判定只看堆栈里的一件：能力在堆叠数大于 1 时会拒绝转移。</p>
 */
public final class EssentiaContainerCapacity {

    private EssentiaContainerCapacity() {}

    /** 能否作为源质容器填充：内容能力或容量能力至少有一个。 */
    public static boolean isSupported(ItemStack stack) {
        return !stack.isEmpty()
                && (EssentiaFillHelper.isSupportedContainer(stack)
                        || singleItem(stack).getCapability(EssentiaCapabilities.ITEM_STORAGE) != null);
    }

    /** 容器是否还能装这味源质；空容器与半满容器都算可装。 */
    public static boolean canFill(ItemStack stack, ResourceLocation aspectId, Level level) {
        if (stack.isEmpty() || aspectId == null) {
            return false;
        }
        Holder<IAspect> aspect = AEssentiaKeyType.aspectOf(level, aspectId);
        if (aspect == null) {
            return false;
        }
        ItemStack single = singleItem(stack);
        if (single.getCapability(EssentiaCapabilities.ITEM_STORAGE) != null) {
            return canFill(single, aspect);
        }
        return EssentiaFillHelper.isSupportedContainer(single)
                && EssentiaFillHelper.isContainerEmpty(single);
    }

    /**
     * 按容器剩余容量计算这次能装多少，并交给容器能力生成结果堆。
     *
     * @return 装得下时的转移结果；容器满、要素不兼容或没有可转移能力时返回 {@code null}
     */
    public static @Nullable ItemEssentiaTransferResult insert(
            ItemStack stack, Holder<IAspect> aspect, int available) {
        if (available <= 0) {
            return null;
        }
        ItemStack single = singleItem(stack);
        IEssentiaItemStorage storage = single.getCapability(EssentiaCapabilities.ITEM_STORAGE);
        if (storage == null || !canFill(single, aspect)) {
            return null;
        }
        int want = Math.min(available, storage.capacity(aspect) - stored(single, aspect));
        ItemEssentiaTransferResult result = storage.insert(aspect, want);
        return result.amountMoved() > 0 ? result : null;
    }

    /**
     * 按容器自己的容量从网络灌装，替换 TECE 对非安瓿容器写死的 250 上限。
     *
     * <p>容量不足一整份时不动手；网络抽取失败就把已抽的部分退回。容器的
     * {@code insert} 返回结果堆，组件（标签等）由它自己保留。</p>
     *
     * @return 是否真的搬动了源质
     */
    public static boolean fillFromNetwork(
            Level level,
            MEStorage storage,
            IEnergySource energy,
            IActionSource source,
            Player player,
            ItemStack carried,
            ResourceLocation aspectId) {
        if (!isSupported(carried)) {
            return false;
        }
        // 安瓿整瓶装载由 TECE 的路径完成：它按 PHIAL_CAPACITY 造瓶，容量能力也按 10 整瓶收。
        if (!TcRegistry.isPhial(carried)) {
            Holder<IAspect> aspect = AEssentiaKeyType.aspectOf(level, aspectId);
            AEssentiaKey key = AEssentiaKey.of(aspectId);
            if (aspect == null || key == null) {
                return false;
            }
            long available = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, source);
            if (available <= 0) {
                tell(player, "thaumicenergistics_ce.gui.essentia.network_empty", key.getId());
                return false;
            }
            ItemEssentiaTransferResult result =
                    insert(carried, aspect, (int) Math.min(available, Integer.MAX_VALUE));
            if (result == null) {
                return false;
            }
            long taken = storage.extract(key, result.amountMoved(), Actionable.MODULATE, source);
            if (taken < result.amountMoved()) {
                if (taken > 0) {
                    storage.insert(key, taken, Actionable.MODULATE, source);
                }
                tell(player, "thaumicenergistics_ce.gui.essentia.network_empty", key.getId());
                return false;
            }
            carried.shrink(1);
            ItemStack filled = result.resultingStack();
            if (!player.getInventory().add(filled)) {
                player.drop(filled, false);
            }
            EssentiaTransferFeedback.playFill(player, filled, result.amountMoved());
            return true;
        }
        return EssentiaFillHelper.fillFromNetwork(level, storage, energy, source, player, carried, aspectId);
    }

    /** 堆栈只取一件：容量能力按单件报告，堆叠里的其余容器原样留在手里。 */
    public static ItemStack singleItem(ItemStack stack) {
        return stack.getCount() <= 1 ? stack : stack.copyWithCount(1);
    }

    private static boolean canFill(ItemStack single, Holder<IAspect> aspect) {
        IEssentiaItemStorage storage = single.getCapability(EssentiaCapabilities.ITEM_STORAGE);
        if (storage != null) {
            AspectList contents = storage.contents();
            boolean compatible = contents.isEmpty() || contents.amountOf(aspect) > 0;
            return EssentiaGesturePolicy.canFill(
                    storage.capacity(aspect), stored(single, aspect), compatible);
        }
        // 只注册了内容能力、没有容量能力的容器沿用 TECE 的空容器判据。
        return EssentiaFillHelper.isContainerEmpty(single);
    }

    private static int stored(ItemStack single, Holder<IAspect> aspect) {
        IEssentiaItemStorage storage = single.getCapability(EssentiaCapabilities.ITEM_STORAGE);
        if (storage != null) {
            return storage.contents().amountOf(aspect);
        }
        var container = single.getCapability(EssentiaCapabilities.CONTAINER);
        return container == null ? 0 : container.getAspects().amountOf(aspect);
    }

    private static void tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }
}
