package com.xingluo.thaumicenergistics_modern.mixin;

import com.beiwu.thaumicenergistics_ce.blockentity.occultmonitor.BlockEntityOccultMonitor;
import com.xingluo.thaumicenergistics_modern.addons.infusion.AutoInfusionHost;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 注魔观测器的持有者记录。
 *
 * <p>观测器没有 GUI，能用的交互只有右击：普通右击放/取魔导手册，空手潜行右击取回手册。
 * 自动注魔的开关不在这里——手持物品时 {@code ItemStack.useOn} 会先于方块交互跑掉，
 * 混进 {@code useItemOn} 根本收不到法杖的右击，所以开关放在
 * {@link com.xingluo.thaumicenergistics_modern.addons.infusion.OccultMonitorInteractions}
 * 的方块交互事件里，这里只负责「空手交互时顺手记下持有者」。</p>
 */
@Mixin(value = com.beiwu.thaumicenergistics_ce.block.BlockOccultMonitor.class, remap = false)
public abstract class OccultMonitorBlockMixin {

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
