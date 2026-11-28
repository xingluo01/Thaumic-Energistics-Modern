package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import com.beiwu.thaumicenergistics_ce.part.PartArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 放置式终端：付费模式随部件存档；旧部件缺键时按法杖优先。 */
@Mixin(value = PartArcaneCraftingTerminal.class, remap = false)
public abstract class PartArcaneCraftingTerminalMixin implements ArcanePaymentPreference {

    private static final String TAG_CRYSTAL_FIRST = "thaumicenergistics_modern:crystal_first";

    @Unique private boolean modern$crystalFirst;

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
