package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.EssentiaSubstitution;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 装配室把网络里的非物品 key 包装成网格物品。
 *
 * <p>流体与源质都走 AE2 自己的 {@link GenericStack#wrapInItemStack}：格子里摆的是包装栈，由 AE2
 * 的绘制钩子画成该 key 的图标加数量，与分子装配室的流体替换同一个观感。源质一份的量按样板格位
 * 原本的容器标量算（水晶 1 / 安瓿 10 / 罐 250），只造整份，装不满一份的部分留在计数器里。</p>
 */
public final class AssemblerSubstitution {

    private AssemblerSubstitution() {}
    /**
     * 把一份非物品 key 包成槽位物品。
     *
     * <p>与 AE2 分子装配室的流体替换同一条路：包成通用的包装栈，而不是现造一个真桶/真罐。
     * 包装栈由 AE2 的绘制钩子画成该 key 的图标加数量，玩家一眼就能看出「这一格用的是网络里的
     * 替换料」；真容器则会和样板格位里那件东西长得一模一样，看起来像替换没生效。</p>
     *
     * @return 包装后的物品；key 不是流体或源质、或数量不足一份时返回 {@code null}
     */
    public static @Nullable ItemStack wrap(AEKey key, long amount) {
        if ((key instanceof AEFluidKey || key instanceof AEssentiaKey) && amount > 0) {
            ItemStack wrapped = GenericStack.wrapInItemStack(key, Math.min(amount, Integer.MAX_VALUE));
            return wrapped.isEmpty() ? null : wrapped;
        }
        return null;
    }

    /** 包装一件容器要从计数器扣掉多少 key 数量。 */
    public static long cost(AEKey key, ItemStack wrapped) {
        if (!(key instanceof AEFluidKey) && !(key instanceof AEssentiaKey)) {
            return 1;
        }
        GenericStack contained = GenericStack.unwrapItemStack(wrapped);
        return contained == null || !contained.what().equals(key)
                ? Long.MAX_VALUE
                : contained.amount();
    }

    /**
     * 格位声明的流体：只认桶和奶桶，与 AE2 的合成样板同范围。
     *
     * <p>其他容器（储罐、安瓿）倒出来是什么、剩什么，没有统一答案，不参与流体替换。</p>
     */
    public static @Nullable GenericStack containedFluid(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        var item = stack.getItem();
        if (!(item instanceof BucketItem) && !(item instanceof MilkBucketItem)) {
            return null;
        }
        GenericStack contained = ContainerItemStrategies.getContainedStack(stack, AEKeyType.fluids());
        if (contained == null || contained.amount() <= 0) {
            return null;
        }
        return contained;
    }

    /**
     * 格位里现有的这堆东西，算不算该输入已经就位。
     *
     * <p>替换料在格里是 AE2 的包装栈（流体与源质都一样），不是样板声明的那个物品 key，
     * 只按 {@code isValid(AEItemKey)} 判会把刚摆好的替换料当成非法材料又退回去。</p>
     */
    public static boolean isPlacedInput(IPatternDetails.IInput input, ItemStack stack, Level level) {
        if (stack.isEmpty()) {
            return false;
        }
        AEItemKey itemKey = AEItemKey.of(stack);
        if (itemKey != null && input.isValid(itemKey, level)) {
            return true;
        }
        GenericStack unwrapped = GenericStack.unwrapItemStack(stack);
        if (unwrapped != null && input.isValid(unwrapped.what(), level)) {
            return true;
        }
        // 手放的真桶/真容器也认：格位声明的是流体或源质时，容器里那味对得上就算就位。
        GenericStack fluid = containedFluid(stack);
        if (fluid != null && input.isValid(fluid.what(), level)) {
            return true;
        }
        AEssentiaKey essentia = EssentiaSubstitution.containedEssentia(stack);
        return essentia != null && input.isValid(essentia, level);
    }
}
