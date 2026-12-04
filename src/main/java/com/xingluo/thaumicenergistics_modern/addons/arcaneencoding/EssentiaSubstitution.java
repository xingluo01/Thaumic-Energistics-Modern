package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IItemEssentia;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 源质替换的容器标量：一件容器代表多少单位源质。
 *
 * <p>只有这里声明过的容器参与替换，其他容器（水晶、魔力豆、虚空罐等）
 * 即使带着源质组件也不动——它们的写回语义与整瓶容器不同，
 * 按标量替换会把源质-scale 错。安瓿与罐子的标量取自 Thaumaturge 的容量常量。</p>
 */
public final class EssentiaSubstitution {

    private EssentiaSubstitution() {}

    /** @return 一件容器对应的源质量；不在名单里返回 {@code null} */
    public static @Nullable Integer scalar(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.is(TTItems.ESSENTIA_CRYSTAL.get())) {
            return 1;
        }
        if (stack.is(TTItems.PHIAL.get())) {
            return 10;
        }
        if (stack.is(TTItems.JAR_NORMAL.get())) {
            return 250;
        }
        return null;
    }

    public static boolean isSupported(ItemStack stack) {
        return scalar(stack) != null;
    }

    /**
     * 一件装了单一源质的容器能给出的源质输入。只要容器里有一味源质即可，
     * 实际替代量按容器类型的标量计算——罐子半满时仍按 250 一份替换，
     * 否则玩家得先把容器灌满才能编码，与「标量」的定义不符。
     * 空容器没有要素可替换；混装没有唯一答案。
     */
    public static @Nullable AEssentiaKey containedEssentia(ItemStack stack) {
        if (scalar(stack) == null) {
            return null;
        }
        IItemEssentia view = stack.getCapability(EssentiaCapabilities.CONTAINER);
        if (view == null) {
            return null;
        }
        AspectList contents = view.getAspects();
        if (contents == null || contents.entries().size() != 1) {
            return null;
        }
        AspectInstance entry = contents.entries().getFirst();
        return entry.amount() > 0 ? AEssentiaKey.of(entry.aspect()) : null;
    }
}
