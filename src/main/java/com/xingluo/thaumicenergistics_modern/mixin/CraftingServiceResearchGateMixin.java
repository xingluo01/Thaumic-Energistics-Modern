package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.CraftingSubmitErrorCode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.crafting.ICraftingSubmitResult;
import appeng.api.networking.security.IActionSource;
import appeng.crafting.execution.CraftingSubmitResult;
import appeng.me.service.CraftingService;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ArcanePatternDetails;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 拓展奥术装配室接单前先过研究门槛，沿整条合成树逐个样板检查。
 *
 * <p>装配室本身拿不到「谁下的单」：{@code pushPattern} 只带样板与材料，CPU 计算阶段
 * 也没有玩家上下文。真正带着玩家身份的地方只有提交任务这一刻，所以在
 * {@code submitJob} 的 HEAD 上拦。</p>
 *
 * <p>检查范围取 {@link ICraftingPlan#patternTimes()}，那是这次规划实际用到的全部样板，
 * 因而中间产物里的奥术样板同样会被检查到——只查最终产物的话，未解锁的研究可以靠
 * 一条已解锁的上游配方绕过。</p>
 *
 * <p>只拦玩家发起的请求。{@code IActionSource} 里没有玩家（接口推送、样板供应器
 * 自触发等自动化路径）时一律放行，否则会连带掐死自动化产线。</p>
 */
@Mixin(value = CraftingService.class, remap = false)
public abstract class CraftingServiceResearchGateMixin {

    @Inject(method = "submitJob", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$requireArcaneResearch(ICraftingPlan job, ICraftingRequester requestingMachine,
            ICraftingCPU target, boolean prioritizePower, IActionSource src,
            CallbackInfoReturnable<ICraftingSubmitResult> cir) {
        if (!(src.player().orElse(null) instanceof ServerPlayer server)) {
            return;
        }
        for (var details : job.patternTimes().keySet()) {
            var pattern = arcanePatternOf(details);
            if (pattern == null) {
                continue;
            }
            var gate = pattern.gate().orElse(null);
            if (gate == null || ResearchGate.passes(server, gate)) {
                continue;
            }
            // AE2 的错误码里没有「研究未解锁」，借用计划不完整这一项，另外给玩家一句明确原因。
            server.displayClientMessage(
                    Component.translatable("gui.thaumicenergistics_modern.arcane_assembler.research_locked"), true);
            cir.setReturnValue(CraftingSubmitResult.simpleError(CraftingSubmitErrorCode.INCOMPLETE_PLAN));
            return;
        }
    }

    /** 两种奥术样板都认：本模组自己的合成样板，以及 TECE 的旧样板（仍在其它机器里流通）。 */
    private static @Nullable ThEArcanePattern arcanePatternOf(IPatternDetails details) {
        if (details instanceof ModernArcanePatternDetails modern) {
            return modern.pattern();
        }
        if (details instanceof ArcanePatternDetails legacy) {
            return legacy.pattern();
        }
        return null;
    }
}
