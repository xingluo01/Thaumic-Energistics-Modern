package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.client.gui.me.common.RepoSlot;
import com.beiwu.thaumicenergistics_ce.client.gui.ScreenEssentiaTerminalBase;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.integration.ae2.essentia.EssentiaFillHelper;
import com.xingluo.thaumicenergistics_modern.essentia.EssentiaContainerCapacity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 源质终端的左键填充判据也按容量走。
 *
 * <p>上游把「容器非空」当成「已满」，半满的其他模组容器因此只会收到右键倒空提示。
 * 这里只改左键分支的判据：读取指向的要素与容器容量，半满容器继续按剩余容量灌装。
 * 右键倒空与左键存放拦截仍按「是否装了源质」判定，不受影响。</p>
 */
@Mixin(value = ScreenEssentiaTerminalBase.class, remap = false)
public abstract class ScreenEssentiaTerminalFillMixin {

    @Unique private ResourceLocation modern$aspectId;

    @Inject(method = "handleLeftClick", at = @At("HEAD"), remap = false)
    private void modern$rememberAspect(Slot hit, CallbackInfoReturnable<Boolean> cir) {
        modern$aspectId = null;
        if (hit instanceof RepoSlot repoSlot
                && repoSlot.getEntry() != null
                && repoSlot.getEntry().getWhat() instanceof AEssentiaKey key) {
            modern$aspectId = key.getId();
        }
    }

    @Redirect(
            method = "handleLeftClick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/integration/ae2/essentia/EssentiaFillHelper;"
                            + "isContainerEmpty(Lnet/minecraft/world/item/ItemStack;)Z",
                    remap = false),
            remap = false)
    private boolean modern$canFillByCapacity(ItemStack stack) {
        var screen = (ScreenEssentiaTerminalBase<?>) (Object) this;
        if (modern$aspectId == null) {
            return EssentiaFillHelper.isContainerEmpty(stack);
        }
        return EssentiaContainerCapacity.canFill(
                stack, modern$aspectId, screen.getMenu().getPlayerInventory().player.level());
    }
}
