package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.networking.ticking.TickRateModulation;
import com.beiwu.thaumicenergistics_ce.blockentity.occultmonitor.BlockEntityOccultMonitor;
import com.xingluo.thaumicenergistics_modern.addons.infusion.AutoInfusionController;
import com.xingluo.thaumicenergistics_modern.addons.infusion.AutoInfusionHost;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 给 TECE 的注魔观测器补上「自动注魔」状态与周期驱动。
 *
 * <p>观测器原本只负责读数和红石脉冲。这里加两个字段（持有者 UUID、自动开关）与一次 tick
 * 调用，真正的判断放在 {@link AutoInfusionController} 里，mixin 只做接线与持久化。</p>
 */
@Mixin(value = BlockEntityOccultMonitor.class, remap = false)
public abstract class OccultMonitorAutoInfusionMixin implements AutoInfusionHost {

    @Unique
    private static final String MODERN$OWNER_KEY = "modern_auto_infusion_owner";

    @Unique
    private static final String MODERN$ENABLED_KEY = "modern_auto_infusion_enabled";

    @Unique
    private @Nullable UUID modern$autoInfusionOwner;

    @Unique
    private boolean modern$autoInfusionEnabled;

    @Override
    public @Nullable UUID autoInfusionOwner() {
        return modern$autoInfusionOwner;
    }

    @Override
    public void autoInfusionOwner(@Nullable UUID owner) {
        modern$autoInfusionOwner = owner;
        ((BlockEntityOccultMonitor) (Object) this).setChanged();
    }

    @Override
    public boolean autoInfusionEnabled() {
        return modern$autoInfusionEnabled;
    }

    @Override
    public void autoInfusionEnabled(boolean enabled) {
        modern$autoInfusionEnabled = enabled;
        ((BlockEntityOccultMonitor) (Object) this).setChanged();
    }

    /**
     * 在 tick 开头接线。没有放 TAIL：目标方法有多条返回分支，TAIL 只覆盖最后一条，
     * 上游加一个早退就会静默失效；早一拍读上一轮的读数对自动化没有影响。
     */
    @Inject(method = "tickingRequest", at = @At("HEAD"), remap = false)
    private void modern$autoInfusionTick(IGridNode node, int ticksSinceLastCall,
            CallbackInfoReturnable<TickRateModulation> cir) {
        AutoInfusionController.tick((BlockEntityOccultMonitor) (Object) this);
    }

    /**
     * 自动注魔开启时把扫描节奏从 10 tick 提到 5 tick，缩短「源质够了但还没启动」的滞后。
     * 关闭时保持 TECE 原频率，不替别的玩法付代价。
     */
    @Inject(method = "getTickingRequest", at = @At("RETURN"), cancellable = true, remap = false)
    private void modern$fasterAutoInfusion(IGridNode node,
            CallbackInfoReturnable<TickingRequest> cir) {
        if (modern$autoInfusionEnabled) {
            cir.setReturnValue(new TickingRequest(5, 5, false));
        }
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"), remap = false)
    private void modern$saveAutoInfusion(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (modern$autoInfusionOwner != null) {
            tag.putUUID(MODERN$OWNER_KEY, modern$autoInfusionOwner);
        }
        tag.putBoolean(MODERN$ENABLED_KEY, modern$autoInfusionEnabled);
    }

    @Inject(method = "loadTag", at = @At("TAIL"), remap = false)
    private void modern$loadAutoInfusion(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        modern$autoInfusionOwner = tag.hasUUID(MODERN$OWNER_KEY) ? tag.getUUID(MODERN$OWNER_KEY) : null;
        modern$autoInfusionEnabled = tag.getBoolean(MODERN$ENABLED_KEY);
    }
}
