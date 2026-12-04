package com.xingluo.thaumicenergistics_modern.integration.jei;

import appeng.api.stacks.GenericStack;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.compat.jei.ingredient.AspectIngredientType;
import mezz.jei.api.ingredients.IIngredientType;
import net.minecraft.core.Holder;
import org.jetbrains.annotations.Nullable;
import tamaized.ae2jeiintegration.api.integrations.jei.IngredientConverter;

/**
 * 源质 {@link AEssentiaKey} 与神秘使 JEI 要素配料 {@link AspectInstance} 之间的转换器。
 *
 * <p>AE2 的 JEI 整合只自带物品与流体两条转换，别的 {@code AEKeyType} 它不认识。没这条转换，
 * 终端与样板槽里对着源质按 R/U 查不到任何配方——因为它拿不到可查的 JEI 配料。注册之后源质
 * 等同于 {@link AspectInstance}，R 能落到神秘使的「从物品堆提取要素」页。
 *
 * <p>方向相反的那条（把 JEI 要素拖进槽位）走幽灵配料处理器，不经过这里。
 */
public final class EssentiaKeyJeiConverter implements IngredientConverter<AspectInstance> {

    public static final EssentiaKeyJeiConverter INSTANCE = new EssentiaKeyJeiConverter();

    private EssentiaKeyJeiConverter() {}

    @Override
    public IIngredientType<AspectInstance> getIngredientType() {
        return AspectIngredientType.INSTANCE;
    }

    @Override
    public @Nullable AspectInstance getIngredientFromStack(GenericStack stack) {
        if (!(stack.what() instanceof AEssentiaKey key)) {
            return null;
        }
        Holder<IAspect> aspect = key.resolveAspect();
        if (aspect == null) {
            return null;
        }
        // AE2 用 amount=0 表示「只关心这一种 key」，样板槽与只读条目都会这么传；
        // AspectInstance 不接受 0，所以非正数按 1 展示。JEI 查表只看 aspect。
        long amount = stack.amount();
        return new AspectInstance(aspect, amount > 0 ? (int) Math.min(Integer.MAX_VALUE, amount) : 1);
    }

    @Override
    public @Nullable GenericStack getStackFromIngredient(AspectInstance ingredient) {
        AEssentiaKey key = AEssentiaKey.of(ingredient.aspect());
        return key == null ? null : new GenericStack(key, ingredient.amount());
    }
}
