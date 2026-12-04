package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.inventories.InternalInventory;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;
import appeng.util.inv.PlayerInternalInventory;
import com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcWorkbench;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.menu.slot.ArcaneCraftingResultSlot;
import com.beiwu.thaumicenergistics_ce.menu.slot.CrystalSlot;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.EssentiaCrystals;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ModernArcaneCraftAccess;
import com.xingluo.thaumicenergistics_modern.mixin.MEStorageMenuAccessor;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 付费偏好跟随宿主：TECE 2.7.6 写玩家 NBT，这里在菜单创建时读宿主、
 * 切换时写回宿主。玩家 NBT 仍由上游保留，作为没有本 addon 宿主时的回退。
 */
@Mixin(value = MenuArcaneCraftingTerminal.class, remap = false)
public abstract class MenuArcaneCraftingTerminalMixin {

    @Unique private @Nullable ITerminalHost modern$host;

    @Shadow @Final private InternalInventory crystals;

    @Shadow private @Nullable ArcaneCraftingResultSlot resultSlot;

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

    /**
     * JEI 配方转移是水晶槽唯一的写入入口。{@code fillRecipeCrystals} 内部用
     * {@code CrystalSlot.mayPlace} 当过滤条件，而该方法已被 {@code CrystalSlotMixin} 恒拒，
     * 这里换回等价的要素校验，让转移仍然能填。
     */
    @Redirect(
            method = "fillRecipeCrystals(Ljava/lang/String;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/menu/slot/CrystalSlot;"
                            + "mayPlace(Lnet/minecraft/world/item/ItemStack;)Z",
                    remap = false),
            remap = false)
    private boolean modern$allowTransferInsert(CrystalSlot slot, ItemStack stack) {
        return TcWorkbench.isValidCrystal(stack, slot.requiredAspect());
    }

    /**
     * JEI 转移前清掉与新配方不匹配的水晶：槽里留着上一个配方的要素或超量部分，
     * 会一直被计进成本判断。退回顺序与上游一致——先网络，剩下的进玩家背包，
     * 背包也装不下就留在槽里，不凭空吞掉。
     */
    @Inject(method = "fillRecipeCrystals(Ljava/lang/String;I)V", at = @At("HEAD"), remap = false)
    private void modern$returnMismatchedCrystals(String recipeId, int amount, CallbackInfo ci) {
        var menu = (MenuArcaneCraftingTerminal) (Object) this;
        if (menu.isClientSide() || !menu.canCraft()) {
            return;
        }
        Map<ResourceLocation, Integer> wanted = modern$wanted(recipeId);
        PlayerInternalInventory playerInv = new PlayerInternalInventory(menu.getPlayerInventory());
        boolean moved = false;
        for (int i = 0; i < crystals.size(); i++) {
            ItemStack stack = crystals.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            Holder<IAspect> aspect = EssentiaCrystals.aspectOf(stack);
            var key = aspect == null ? null : aspect.unwrapKey().orElse(null);
            int keep = key == null ? 0 : wanted.getOrDefault(key.location(), 0);
            int excess = stack.getCount() - keep;
            if (excess <= 0) {
                continue;
            }
            ItemStack extra = stack.copyWithCount(excess);
            ItemStack leftover = modern$pushOut(menu, extra, playerInv);
            crystals.setItemDirect(i, leftover.isEmpty()
                    ? ItemStack.EMPTY
                    : stack.copyWithCount(stack.getCount() - excess + leftover.getCount()));
            moved = true;
        }
        if (moved) {
            menu.broadcastChanges();
        }
    }

    @Unique
    private Map<ResourceLocation, Integer> modern$wanted(String recipeId) {
        Map<ResourceLocation, Integer> wanted = new HashMap<>();
        if (resultSlot == null) {
            return wanted;
        }
        AspectList need = resultSlot.crystalsForTransfer(recipeId);
        for (var entry : need.entries()) {
            var key = entry.aspect().unwrapKey().orElse(null);
            if (key != null) {
                wanted.merge(key.location(), entry.amount(), Integer::sum);
            }
        }
        return wanted;
    }

    /** 先塞网络，剩下的交给玩家背包；返回仍放不下的部分。 */
    @Unique
    private ItemStack modern$pushOut(
            MenuArcaneCraftingTerminal menu, ItemStack stack, PlayerInternalInventory playerInv) {
        AEItemKey key = AEItemKey.of(stack);
        if (key == null) {
            return playerInv.addItems(stack);
        }
        IEnergySource energy = ((MEStorageMenuAccessor) menu).modern$energySource();
        MEStorage storage = ((MEStorageMenuAccessor) menu).modern$storage();
        IActionSource action = menu.getActionSource();
        long inserted = StorageHelper.poweredInsert(energy, storage, key, stack.getCount(), action);
        int remaining = stack.getCount() - (int) inserted;
        if (remaining <= 0) {
            return ItemStack.EMPTY;
        }
        return playerInv.addItems(stack.copyWithCount(remaining));
    }


    /**
     * 切换支付模式后立刻按新模式同步水晶：切到法杖优先会退回法杖已覆盖的要素，
     * 切到晶体优先会从网络补足缺失的晶体。走 {@code fillRecipeCrystals} 是因为
     * 它的 HEAD 已经被本类的裁剪逻辑接管，填充与退回用同一份需求。
     */
    @Inject(method = "togglePaymentSource", at = @At("TAIL"), remap = false)
    private void modern$syncCrystalsOnModeSwitch(CallbackInfo ci) {
        var menu = (MenuArcaneCraftingTerminal) (Object) this;
        if (menu.isClientSide() || resultSlot == null) {
            return;
        }
        String recipeId = ((ModernArcaneCraftAccess) resultSlot).modern$currentRecipeId();
        if (recipeId == null) {
            return;
        }
        menu.fillRecipeCrystals(recipeId);
    }

    /**
     * 源质访问恒开：终端不再要求插源质访问卡。
     *
     * <p>上游这条判定同时决定三件事——源质行是否显示（{@code EssentiaVisibility}）、
     * 手势是否启用（{@code ScreenArcaneCraftingTerminal.essentiaGesturesAtAll}）、
     * 容器策略是否放行（{@code EssentiaContainerStrategy.menuAllows}）。
     * 在这一处返回 true，三处一起放开，不用分别补丁。</p>
     */
    @Inject(method = "essentiaAccessGranted", at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$grantEssentiaAlways(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    /**
     * 部件版终端的第二个升级槽是上游给源质访问卡留的。卡退场之后这一格永远空着，
     * 面板上只会让人以为漏装了什么，所以空着就收起来；格里还有卡（老存档）时保持可见，
     * 让玩家能拿出来，拿走后的下一帧自然消失。
     *
     * <p>只处理部件版：无线版与通用终端的两个槽是 AE2/AE2WTLib 的通用升级槽
     * （能量卡、量子桥卡等），收掉会连带少掉一格真正能用的位置。</p>
     */
    @Inject(method = "updateUpgradeSlotVisibility", at = @At("TAIL"), remap = false)
    private void modern$hideUnusedAccessCardSlot(CallbackInfo ci) {
        var menu = (MenuArcaneCraftingTerminal) (Object) this;
        if (menu.part() == null) {
            return;
        }
        List<Slot> slots = menu.getSlots(SlotSemantics.UPGRADE);
        if (slots.size() < 2) {
            return;
        }
        Slot cardSlot = slots.get(1);
        if (cardSlot.getItem().isEmpty() && cardSlot instanceof AppEngSlot appEng) {
            appEng.setSlotEnabled(false);
        }
    }
}
