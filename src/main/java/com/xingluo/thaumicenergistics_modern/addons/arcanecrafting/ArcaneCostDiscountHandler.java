package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneCraftCost;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneCraftCostEvent;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 终端里法杖 vis 的消耗倍率。
 *
 * <p>倍率由法杖自己声明：{@code ItemWand.visCostFactor} 已经把杖端修正、
 * 玩家装备与饰品的总减免（{@code CasterManager.getTotalVisDiscount}）、权杖折扣算在一起，
 * 终端只需要把终端槽里那根法杖的倍率乘到 {@code wandCentivis} 上，不要自己再扫装备，
 * 否则会与玩家的减免属性重复计算。</p>
 *
 * <p>接线点是 {@link ArcaneCraftCostEvent}：它在 {@code WorkbenchPayment.planInternal} 里
 * post，{@code preview} 与 {@code craft} 都经过，改完的 cost 同时用于显示与实扣。</p>
 *
 * <p>倍率只在纯法杖支付的合成上生效。凡是本次要消耗水晶（{@code crystalsNeeded} 非空）的，
 * 一律按原值结算——水晶是整数，倍率打折后的零头无法用水晶表示。</p>
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID)
public final class ArcaneCostDiscountHandler {

    private ArcaneCostDiscountHandler() {}

    @SubscribeEvent
    public static void onCraftCost(ArcaneCraftCostEvent event) {
        if (!(event.getPlayer().containerMenu instanceof MenuArcaneCraftingTerminal menu)) {
            return;
        }
        ItemStack wand = menu.wandInventory().getStackInSlot(0);
        if (wand.isEmpty() || !(wand.getItem() instanceof ItemWand wandItem)) {
            return;
        }
        // 布尔参数在 visCostFactor 的实现里未被读取，传 false 即可。
        float factor = wandItem.visCostFactor(wand, event.getPlayer(), false);
        ArcaneCraftCost cost = event.getCost();
        // 水晶只能整数计。一旦本次消耗里出现水晶，按比例缩放产生的零头既补不进水晶槽，
        // 也无法用水晶数量表达，只会让「法杖付多少、水晶补多少」的分配对不上，
        // 所以这种场合倍率整体不参与，法杖与水晶都按原值结算。
        if (!cost.crystalsNeeded().isEmpty()) {
            return;
        }
        if (cost.wandCentivis().isEmpty() || Math.abs(factor - 1.0F) < 1.0E-4F) {
            return;
        }
        Map<ResourceKey<IAspect>, Integer> scaled = new LinkedHashMap<>();
        for (var entry : cost.wandCentivis().entrySet()) {
            int amount = Math.max(1, (int) Math.round(entry.getValue() * factor));
            scaled.put(entry.getKey(), amount);
        }
        event.setCost(new ArcaneCraftCost(
                cost.paidFromWand(), scaled, cost.crystalsNeeded(), cost.auraVis(), cost.affordable()));
    }
}
