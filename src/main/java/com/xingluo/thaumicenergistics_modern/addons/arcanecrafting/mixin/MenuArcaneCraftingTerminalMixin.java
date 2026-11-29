package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.storage.ITerminalHost;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 付费偏好跟随宿主：TECE 2.7.6 写玩家 NBT，这里在菜单创建时读宿主、
 * 切换时写回宿主。玩家 NBT 仍由上游保留，作为没有本 addon 宿主时的回退。
 */
@Mixin(value = MenuArcaneCraftingTerminal.class, remap = false)
public abstract class MenuArcaneCraftingTerminalMixin {

    @Unique private @Nullable ITerminalHost modern$host;

    @Accessor("craftInputSignature")
    abstract void modern$setCraftInputSignature(int value);

    @Inject(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/menu/slot/ArcaneCraftingResultSlot;refresh()V",
                    shift = At.Shift.BEFORE,
                    remap = false),
            remap = false)
    private void modern$loadPreference(
            MenuType<?> menuType, int id, Inventory playerInventory, ITerminalHost host, CallbackInfo ci) {
        modern$host = host;
        // 服务端配置（server toml）进世界才加载，这里再兜一次：菜单构造早于
        // broadcastChanges 里的 essentiaAccessEnabled 赋值，也早于任何点击。
        if (!((appeng.menu.AEBaseMenu) (Object) this).isClientSide()) {
            com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneEssentiaAccessConfig
                    .apply();
        }
        if (host instanceof ArcanePaymentPreference pref) {
            ((MenuArcaneCraftingTerminal) (Object) this).crystalFirst = pref.crystalFirst();
        }
    }

    @Inject(
            method = "togglePaymentSource",
            require = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/menu/slot/ArcaneCraftingResultSlot;refresh()V",
                    shift = At.Shift.BEFORE,
                    remap = false),
            remap = false)
    private void modern$savePreference(CallbackInfo ci) {
        if (modern$host instanceof ArcanePaymentPreference pref) {
            pref.setCrystalFirst(((MenuArcaneCraftingTerminal) (Object) this).crystalFirst);
        }
        // 模式变了预览必须重算；上游只刷结果槽，不重置输入签名。
        modern$setCraftInputSignature(-1);
    }
}
