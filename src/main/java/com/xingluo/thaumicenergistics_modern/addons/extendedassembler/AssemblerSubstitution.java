package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKeyType;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.content.essentia.item.ComponentEssentia;
import com.leclowndu93150.thaumaturge.content.item.PhialItem;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import org.jspecify.annotations.Nullable;

/**
 * 装配室把网络里的非物品 key 包装成网格物品。
 *
 * <p>流体走 AE2 自己的 {@link GenericStack#wrapInItemStack}：桶装，余料由原版配方处理。
 * 源质按标量包装：水晶碎片 1、安瓿 10、罐子 250。只造整份，装不满一份的部分留在
 * 计数器里，避免生成半瓶这种原版交互认不出的物品。</p>
 */
public final class AssemblerSubstitution {

    private AssemblerSubstitution() {}

    /** @return 包装后的物品；key 不是流体或源质、或数量不足一份时返回 {@code null} */
    public static @Nullable ItemStack wrap(AEKey key, long amount, Level level) {
        if (key instanceof AEFluidKey fluid) {
            ItemStack wrapped = GenericStack.wrapInItemStack(fluid, Math.min(amount, Integer.MAX_VALUE));
            return wrapped.isEmpty() ? null : wrapped;
        }
        if (key instanceof AEssentiaKey essentia) {
            return wrapEssentia(essentia, amount, level);
        }
        return null;
    }

    /**
     * 按样板格位原本的容器类型包装一份：水晶碎片 1、安瓿 10、罐子 250。
     * 包装类型必须与样板声明一致，否则消耗量与配方要求对不上。
     */
    public static @Nullable ItemStack wrapEssentiaForScalar(AEssentiaKey key, int scalar, Level level) {
        return wrapEssentia(key, scalar, level);
    }

    /** 包装一件容器要从计数器扣掉多少 key 数量。 */
    public static long cost(AEKey key, ItemStack wrapped) {
        if (key instanceof AEssentiaKey) {
            Integer scalar = com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.EssentiaSubstitution
                    .scalar(wrapped);
            return scalar == null ? Long.MAX_VALUE : scalar;
        }
        if (key instanceof AEFluidKey) {
            GenericStack contained = GenericStack.unwrapItemStack(wrapped);
            return contained == null || !contained.what().equals(key)
                    ? Long.MAX_VALUE
                    : contained.amount();
        }
        return 1;
    }

    private static @Nullable ItemStack wrapEssentia(AEssentiaKey key, long amount, Level level) {
        if (amount < 1) {
            return null;
        }
        // 必须用当前 level 的注册表解析：resolveAspect() 在集成服务器上会拿到客户端注册表，
        // 生成的 Holder 存进物品组件后，服务端保存区块时会报 not valid in current registry set。
        Holder<IAspect> aspect = AEssentiaKeyType.aspectOf(level.registryAccess(), key.getId());
        if (aspect == null) {
            return null;
        }
        if (amount >= 250) {
            ItemStack jar = new ItemStack(TTItems.JAR_NORMAL.get());
            ComponentEssentia.jar(jar).setAspects(
                    com.leclowndu93150.thaumaturge.api.aspect.AspectList.of(new AspectInstance(aspect, 250)));
            return jar;
        }
        if (amount >= 10) {
            return PhialItem.makeFilled(aspect, 10);
        }
        if (amount >= 1) {
            ItemStack crystal = new ItemStack(TTItems.ESSENTIA_CRYSTAL.get());
            crystal.set(TTDataComponents.CRYSTAL_ASPECT.get(), new AspectInstance(aspect, 1));
            return crystal;
        }
        return null;
    }
}
