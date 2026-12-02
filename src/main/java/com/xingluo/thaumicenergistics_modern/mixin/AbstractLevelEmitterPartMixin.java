package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.parts.IPartCollisionHelper;
import appeng.parts.automation.AbstractLevelEmitterPart;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.part.AbstractVisAuraPart;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 灵气释放器/汲取器借用存储总线的外壳模型，但碰撞盒继承自发信器的窄探针，两者对不上。
 *
 * <p>{@code getBoxes()} 在父类里是 final，本仓子类不能覆写；这里只在目标实例是本仓部件时
 * 换成存储总线的三段碰撞盒，其余发信器保持原样。</p>
 *
 * <p>同样因为 final 覆写不了的是 {@code animateTick}：发信器「点亮」时会在接口处撒红石尘粒子，
 * 而这两个 Vis 部件既不发红石信号也没有「点亮」语义，粒子只会让人误以为它在输出红石，
 * 这里对本仓部件直接掐掉。</p>
 */
@Mixin(value = AbstractLevelEmitterPart.class, remap = false)
public abstract class AbstractLevelEmitterPartMixin {

    @Inject(method = "getBoxes", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$storageBusBoxes(IPartCollisionHelper helper, CallbackInfo ci) {
        if (!((Object) this instanceof AbstractVisAuraPart)) {
            return;
        }
        helper.addBox(3, 3, 15, 13, 13, 16);
        helper.addBox(2, 2, 14, 14, 14, 15);
        helper.addBox(5, 5, 12, 11, 11, 14);
        ci.cancel();
    }

    @Inject(method = "animateTick", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$noRedstoneParticles(Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if ((Object) this instanceof AbstractVisAuraPart) {
            ci.cancel();
        }
    }
}
