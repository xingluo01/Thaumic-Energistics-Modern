package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.inventories.InternalInventory;
import appeng.api.parts.IPartItem;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import com.beiwu.thaumicenergistics_ce.part.PartArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 放置式终端：付费模式随部件存档；水晶槽只由 JEI 配方转移写入。 */
@Mixin(value = PartArcaneCraftingTerminal.class, remap = false)
public abstract class PartArcaneCraftingTerminalMixin implements ArcanePaymentPreference {

    private static final String TAG_CRYSTAL_FIRST = "thaumicenergistics_modern:crystal_first";

    @Unique private boolean modern$crystalFirst;

    @Shadow @Final private AppEngInternalInventory crystalInv;

    /**
     * 部件容器的插入一律拒绝：水晶只由 JEI 配方转移写入，而那条路径直接
     * {@code setItemDirect}，不经过过滤器。
     */
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void modern$blockCrystalInsert(IPartItem<?> partItem, CallbackInfo ci) {
        crystalInv.setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
                return false;
            }
        });
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"), remap = false)
    private void modern$readPreference(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        modern$crystalFirst = data.getBoolean(TAG_CRYSTAL_FIRST);
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = false)
    private void modern$writePreference(CompoundTag data, HolderLookup.Provider registries, CallbackInfo ci) {
        data.putBoolean(TAG_CRYSTAL_FIRST, modern$crystalFirst);
    }

    @Override
    public boolean crystalFirst() {
        return modern$crystalFirst;
    }

    @Override
    public void setCrystalFirst(boolean value) {
        if (modern$crystalFirst == value) {
            return;
        }
        modern$crystalFirst = value;
        ((PartArcaneCraftingTerminal) (Object) this).saveChanges();
    }
}
