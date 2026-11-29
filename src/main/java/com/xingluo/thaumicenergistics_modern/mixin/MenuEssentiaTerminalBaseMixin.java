package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.menu.SlotSemantic;
import com.beiwu.thaumicenergistics_ce.item.QuantumTerminalSupport;
import com.beiwu.thaumicenergistics_ce.menu.MenuEssentiaTerminalBase;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.integration.ae2wtlib.AE2WTIntegration;
import java.util.List;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 无线终端的奇点槽补丁：语义解析与 Shift-Click 回落。升级槽显隐由上游接管，本类不介入。
 *
 * <ol>
 *   <li><b>奇点槽语义解析</b>：{@code SlotSemantics.get("AE2WTLIB_SINGULARITY")} 是软查。
 *       该语义由 AE2WTLib 的静态块注册，那个类要到玩家首次打开 AE2WTLib 界面才加载；
 *       先打开本 mod 的无线终端就会查到 {@code null}，奇点槽落进本 mod 自己的语义。
 *       而 {@code ScrollingUpgradesPanel} 只收集 {@code UPGRADE} 与其奇点语义，并把列表
 *       首槽硬编码成奇点槽，于是奇点槽无处安放、第一个升级槽被顶掉。这里改为主动读静态
 *       字段，把类初始化提前到槽位挂载那一刻。</li>
 *   <li><b>Shift-Click 奇点</b>：上游只在自有语义里找奇点槽；装了 AE2WTLib 时奇点槽挂在
 *       其语义下，转移会落空并退回通用转移，这里补一层回落。</li>
 * </ol>
 *
 * <p>槽位自身的 {@code mayPlace}/{@code isSlotEnabled} 写在匿名内部类里，不替换槽实例
 * 无法改写；升级槽已全可见、奇点槽已回到滚动面板，实际影响仅剩服务端校验偏松。</p>
 */
@Mixin(value = MenuEssentiaTerminalBase.class, remap = false)
public abstract class MenuEssentiaTerminalBaseMixin {

    /** AE2WTLib 在场时用它的奇点语义；缺依赖时原方法自己退回本 mod 语义。 */
    @Inject(method = "ae2wtlibSingularitySemantic", at = @At("HEAD"), cancellable = true, remap = false)
    private static void modern$resolveSingularitySemantic(CallbackInfoReturnable<SlotSemantic> cir) {
        SlotSemantic semantic = AE2WTIntegration.singularitySlotSemantic();
        if (semantic != null) {
            cir.setReturnValue(semantic);
        }
    }

    /** Shift-Click 奇点时，自有语义没找到槽就回落 AE2WTLib 的语义。 */
    @Inject(method = "transferStackToMenu", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$transferIntoSingularity(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (!QuantumTerminalSupport.validSingularity(stack)) {
            return;
        }
        MenuEssentiaTerminalBase menu = (MenuEssentiaTerminalBase) (Object) this;
        List<Slot> slots = menu.getSlots(MenuEssentiaTerminalBase.QUANTUM_SINGULARITY);
        if (slots.isEmpty()) {
            SlotSemantic wt = AE2WTIntegration.singularitySlotSemantic();
            if (wt == null) {
                return;
            }
            slots = menu.getSlots(wt);
        }
        if (slots.isEmpty()) {
            return;
        }
        ItemStack remaining = stack.copy();
        for (Slot slot : slots) {
            if (slot.isActive()) {
                remaining = slot.safeInsert(remaining);
            }
        }
        int transferred = stack.getCount() - remaining.getCount();
        if (transferred > 0) {
            cir.setReturnValue(transferred);
        }
    }
}
