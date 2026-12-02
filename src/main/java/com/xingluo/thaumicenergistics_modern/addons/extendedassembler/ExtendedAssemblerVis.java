package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.items.IVisDiscountGear;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandEconomy;
import com.leclowndu93150.thaumaturge.registry.TTAttributes;
import appeng.util.inv.AppEngInternalInventory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;

/**
 * 拓展奥术装配室的费用换算。
 *
 * <p>口径与奥术合成终端一致：法杖倍率取自 {@link ItemWand#visCostFactor}，装备减免按
 * {@link IVisDiscountGear#getVisDiscount} 逐件相加，最后统一钳到 Thaumaturge 的
 * {@link WandEconomy#MIN_CONSUMPTION_MODIFIER}。终端没有玩家时不能走
 * {@code CasterManager.getTotalVisDiscount}，所以这里把装备槽的总和直接减到倍率上。</p>
 *
 * <p>元始魔力与 Vis 的换算沿用 Thaumaturge 的晶体替代比率：1 颗元始晶体 = 2 Vis，
 * 即 1 颗 = 200 centivis。6 个值全部以 centivis 记账，写进法杖前不再二次缩放。</p>
 */
public final class ExtendedAssemblerVis {

    public static final int PRIMAL_COUNT = 6;

    /** 显示与记账共用的减免上限：倍率不会低于 {@link WandEconomy#MIN_CONSUMPTION_MODIFIER}。 */
    public static final int MAX_DISCOUNT_PERCENT =
            (int) Math.round((1.0F - WandEconomy.MIN_CONSUMPTION_MODIFIER) * 100.0F);
    public static final int CENTIVIS_PER_VIS = WandEconomy.CENTIVIS_PER_VIS;
    public static final int CENTIVIS_PER_CRYSTAL = WandEconomy.CRYSTAL_SUBSTITUTE_VIS * CENTIVIS_PER_VIS;

    private ExtendedAssemblerVis() {}

    /** 界面显示的减免百分点：法杖自身倍率与 4 个装备槽合在一起，与实付账单同一个口径。 */
    public static int totalDiscountPercent(ItemStack wand, AppEngInternalInventory gear) {
        float factor = factor(wand, gearDiscountPercent(gear));
        return (int) Math.round((1.0 - factor) * 100.0);
    }

    /** 4 个装备槽的减免总和，单位是百分点。 */
    public static int gearDiscountPercent(AppEngInternalInventory gear) {
        double total = 0;
        for (int i = 0; i < gear.size(); i++) {
            total += stackDiscountPercent(gear.getStackInSlot(i));
        }
        // 倍率最终被 MIN_CONSUMPTION_MODIFIER 钳住，显示上限跟它一致，不要出现“120% 减免”。
        return (int) Math.round(Math.min(total, MAX_DISCOUNT_PERCENT));
    }

    /**
     * 单件装备的减免百分点。
     *
     * <p>口径跟随 Thaumaturge 本体：装备减免最终表现为玩家 {@code vis_discount} 属性上的修正
     * （{@code TTAttributes} 在 {@code ItemAttributeModifierEvent} 里把 {@code IVisDiscountGear}
     * 写成该修正）。因此带修正的装备优先按属性算（这样其它模组往同一属性挂修正的装备也算得进来），
     * 完全没有该属性修正时才回退到 {@link IVisDiscountGear} 的整数值。</p>
     */
    public static double stackDiscountPercent(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        double attribute = attributeDiscountPercent(stack);
        return attribute >= 0 ? attribute : gearPercent(stack);
    }

    /** 装备自带的 {@code vis_discount} 属性修正，折算成百分点；没有该修正时返回 -1。 */
    private static double attributeDiscountPercent(ItemStack stack) {
        boolean found = false;
        double added = 0;
        double multiplier = 1.0;
        for (var entry : stack.getAttributeModifiers().modifiers()) {
            if (entry.attribute().value() != TTAttributes.VIS_DISCOUNT.value()) {
                continue;
            }
            found = true;
            var modifier = entry.modifier();
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                added += modifier.amount();
            } else if (modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                multiplier *= 1.0 + modifier.amount();
            }
            // ADD_MULTIPLIED_BASE 乘在 0 的基础上，不产生减免，忽略。
        }
        if (!found) {
            return -1;
        }
        double value = added * multiplier;
        return Math.max(0, Math.min(1.0, value)) * 100.0;
    }

    /** 实现 {@link IVisDiscountGear} 的装备按其自报的整数百分点计。 */
    private static double gearPercent(ItemStack stack) {
        if (stack.getItem() instanceof IVisDiscountGear gear) {
            return Math.max(0, gear.getVisDiscount(stack));
        }
        return 0;
    }

    /**
     * 当前法杖与装备共同决定的倍率。没有法杖时以 1.0 为基准，装备减免仍然生效。
     *
     * <p>法杖那部分由 {@code visCostFactor} 给出（杖端修正 + 权杖折扣）；它内部还会调
     * {@code CasterManager.getTotalVisDiscount(player)}，这里传 {@code null} 是因为机器没有
     * 玩家——该方法对空玩家直接返回 0，不抛异常。法杖物品自己若带 {@code vis_discount}
     * 修正（第三方模组的法杖），单独减掉，不与槽里的装备重复。</p>
     */
    public static float factor(ItemStack wand, int gearPercent) {
        float factor = 1.0F;
        if (!wand.isEmpty() && wand.getItem() instanceof ItemWand wandItem) {
            // 终端同样只传 false：crafting 参数在当前实现里未被读取。
            factor = wandItem.visCostFactor(wand, null, false);
        }
        factor -= gearPercent / 100.0F;
        factor -= (float) stackDiscountPercent(wand) / 100.0F;
        return Math.max(factor, WandEconomy.MIN_CONSUMPTION_MODIFIER);
    }

    /**
     * 按 6 元始顺序给出本次合成每个要素要消耗的 centivis。
     *
     * <p>基础 Vis 按六等分拆开（Thaumaturge 的 {@code evenSplit} 就是这个口径：1 Vis 拆成六要素各
     * 1/6），余数从风开始逐个补齐；元始晶体按 200 centivis/颗叠加。两处都<b>不</b>再取「至少 1」：
     * 小额分摊时给每格硬塞 1 centivis，会让 6 格合计明显高于账单，看起来就是「消耗忽多忽少」。</p>
     */
    public static int[] costs(ThEArcanePattern pattern, float factor) {
        int[] costs = new int[PRIMAL_COUNT];
        int baseVis = Math.max(0, pattern.baseVis());
        if (baseVis > 0) {
            long scaled = Math.round(baseVis * (double) CENTIVIS_PER_VIS * factor);
            int share = (int) (scaled / PRIMAL_COUNT);
            int remainder = (int) (scaled % PRIMAL_COUNT);
            for (int i = 0; i < PRIMAL_COUNT; i++) {
                costs[i] = share + (i < remainder ? 1 : 0);
            }
        }
        for (AspectInstance crystal : pattern.primalCrystals().entries()) {
            var key = crystal.aspect().unwrapKey().orElse(null);
            int index = TTAspects.PRIMALS.indexOf(key);
            if (index >= 0 && crystal.amount() > 0) {
                costs[index] += (int) Math.round(crystal.amount() * (double) CENTIVIS_PER_CRYSTAL * factor);
            }
        }
        return costs;
    }

    /** 6 个要素的合计账单，单位 centivis。 */
    public static int total(int[] costs) {
        int total = 0;
        for (int cost : costs) {
            total += cost;
        }
        return total;
    }

    /** 6 个槽位上显示的预估晶体数：向上取整，0 表示这一要素不消耗。 */
    public static int crystalCount(int centivis) {
        return centivis <= 0 ? 0 : (centivis + CENTIVIS_PER_CRYSTAL - 1) / CENTIVIS_PER_CRYSTAL;
    }

    /** centivis 到 vis 的显示：整 vis 不带小数，否则保留两位。 */
    public static String visText(int centivis) {
        if (centivis % CENTIVIS_PER_VIS == 0) {
            return Integer.toString(centivis / CENTIVIS_PER_VIS);
        }
        return String.format(java.util.Locale.ROOT, "%.2f", centivis / (double) CENTIVIS_PER_VIS);
    }
}
