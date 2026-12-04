package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.upgrades.Upgrades;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 源质访问卡不再登记给本模组管辖的四个终端。
 *
 * <p>卡本身还在（总线、样板供应器、接口仍要靠它开源质支持），只是奥术合成终端与
 * 奥术编码终端已经不再需要它——源质访问恒开。上游在 {@code ThaumicEnergisticsCE}
 * 里把卡登记给合成终端的部件版与无线版，本仓无法从下游删表，只能在这一层拦掉这次登记。</p>
 *
 * <p>拦 {@code Upgrades.add} 而不是拦槽位校验：AE2 的卡片 tooltip 与槽位过滤器都读同一张
 * 登记表，从源头不登记，两条路一起消失，不会出现「提示里有、槽里放不进」的半吊子状态。
 * 按注册名比对，避免在极早期类加载阶段触碰 TECE 的静态物品字段。</p>
 */
@Mixin(value = Upgrades.class, remap = false)
public abstract class UpgradesEssentiaCardMixin {

    @Unique
    private static final ResourceLocation modern$ACCESS_CARD =
            ResourceLocation.fromNamespaceAndPath("thaumicenergistics_ce", "essentia_access_card");

    /** 四个终端：TECE 的合成终端部件/无线版，本模组的编码终端部件/无线版。 */
    @Unique
    private static final Set<ResourceLocation> modern$NO_CARD_MACHINES = Set.of(
            ResourceLocation.fromNamespaceAndPath("thaumicenergistics_ce", "arcane_crafting_terminal"),
            ResourceLocation.fromNamespaceAndPath("thaumicenergistics_ce", "wireless_arcane_crafting_terminal"),
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "arcane_encoding_terminal"),
            ResourceLocation.fromNamespaceAndPath(ThaumicEnergisticsModern.MOD_ID, "wireless_arcane_encoding_terminal"));

    @Inject(
            method = "add(Lnet/minecraft/world/level/ItemLike;Lnet/minecraft/world/level/ItemLike;ILjava/lang/String;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void modern$skipEssentiaAccessCard(
            ItemLike card, ItemLike machine, int maxSupported, String tooltipGroup, CallbackInfo ci) {
        if (!modern$ACCESS_CARD.equals(BuiltInRegistries.ITEM.getKey(card.asItem()))) {
            return;
        }
        if (modern$NO_CARD_MACHINES.contains(BuiltInRegistries.ITEM.getKey(machine.asItem()))) {
            ci.cancel();
        }
    }
}
