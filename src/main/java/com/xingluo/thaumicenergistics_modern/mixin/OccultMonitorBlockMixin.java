package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.blockentity.occultmonitor.BlockEntityOccultMonitor;
import com.xingluo.thaumicenergistics_modern.addons.infusion.AutoInfusionHost;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 注魔观测器的自动注魔开关与持有者记录。
 *
 * <p>观测器没有 GUI，能用的交互只有右击：普通右击放/取魔导手册，空手潜行右击取回手册。
 * 这里把「手持物品潜行右击」空出来当开关，避免和那两种操作抢；第一次交互时把玩家记成持有者，
 * 自动注魔启动时就用他的研究进度过 Thaumaturge 的门禁。</p>
 */
@Mixin(value = com.beiwu.thaumicenergistics_ce.block.BlockOccultMonitor.class, remap = false)
public abstract class OccultMonitorBlockMixin {

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$toggleAutoInfusion(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit,
            CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (level.isClientSide() || stack.isEmpty() || !player.isShiftKeyDown()) {
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof BlockEntityOccultMonitor monitor)
                || !(monitor instanceof AutoInfusionHost host)) {
            return;
        }
        if (host.autoInfusionOwner() == null) {
            host.autoInfusionOwner(player.getUUID());
        }
        boolean enabled = !host.autoInfusionEnabled();
        host.autoInfusionEnabled(enabled);
        player.displayClientMessage(Component.translatable(enabled
                ? "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.on"
                : "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.off"), true);
        cir.setReturnValue(ItemInteractionResult.SUCCESS);
    }

    /** 空手右击（含潜行取回手册）也顺手记一次持有者，免得玩家拿东西放手册之后又换了人。 */
    @Inject(method = "useWithoutItem", at = @At("HEAD"), remap = false)
    private void modern$rememberOwner(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (level.isClientSide()) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof BlockEntityOccultMonitor monitor
                && monitor instanceof AutoInfusionHost host
                && host.autoInfusionOwner() == null) {
            host.autoInfusionOwner(player.getUUID());
        }
    }
}
