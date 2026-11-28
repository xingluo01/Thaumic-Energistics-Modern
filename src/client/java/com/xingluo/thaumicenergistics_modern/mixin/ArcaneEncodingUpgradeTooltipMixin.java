package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.Upgrades;
import appeng.client.gui.widgets.UpgradesPanel;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneEncodingAddon;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 给编码终端的升级槽提示补上「可用升级：」标题行。
 *
 * <p>AE2 的 {@link UpgradesPanel} 只把 {@code getTooltipLinesForMachine} 的结果原样交给
 * tooltip，标题行是 {@code UpgradeableScreen} 那种界面才有的；终端类界面本来就没有。
 * TECE 的 {@code ArcaneUpgradeTooltipMixin} 用同样的手法给自己的四个奥术终端补了标题，
 * 但判定只认它自己的物品，本仓的编码终端（自己的物品）漏在外面——表现就是合成终端有
 * 标题、编码终端只剩一行卡名。</p>
 *
 * <p>这里照搬那套写法，只把判定换成本仓的两个编码终端物品：不改界面代码、不另拼 tooltip，
 * 走的仍然是 AE2 的标准面板。</p>
 */
@Mixin(value = UpgradesPanel.class, remap = false)
public abstract class ArcaneEncodingUpgradeTooltipMixin {

    @Shadow
    @Final
    @Mutable
    private Supplier<List<Component>> tooltipSupplier;

    @Inject(
            method = "<init>(Ljava/util/List;Lappeng/api/upgrades/IUpgradeableObject;)V",
            at = @At("RETURN"),
            remap = false)
    private void modern$addCompatibleUpgradesHeader(
            List<Slot> slots, IUpgradeableObject host, CallbackInfo ci) {
        var machine = host.getUpgrades().getUpgradableItem().asItem();
        if (machine != ArcaneEncodingAddon.ITEM.get() && machine != ArcaneEncodingAddon.WIRELESS_ITEM.get()) {
            return;
        }
        var original = this.tooltipSupplier;
        this.tooltipSupplier = () -> {
            var lines = new ArrayList<>(Upgrades.getTooltipLinesForMachine(machine));
            if (!lines.isEmpty()) {
                lines.addFirst(Component.translatable("gui.ae2.CompatibleUpgrades"));
            }
            return lines;
        };
    }
}
