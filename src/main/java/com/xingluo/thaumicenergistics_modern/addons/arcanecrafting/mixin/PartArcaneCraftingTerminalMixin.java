package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.inventories.InternalInventory;
import appeng.api.parts.IPartItem;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.part.PartArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.EssentiaCrystals;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcanePaymentPreference;
import net.minecraft.core.Holder;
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

/** 放置式终端：付费模式随部件存档；晶体槽按槽位要素收紧插入规则。 */
@Mixin(value = PartArcaneCraftingTerminal.class, remap = false)
public abstract class PartArcaneCraftingTerminalMixin implements ArcanePaymentPreference {

    private static final String TAG_CRYSTAL_FIRST = "thaumicenergistics_modern:crystal_first";

    @Unique private boolean modern$crystalFirst;

    @Shadow @Final private AppEngInternalInventory crystalInv;

    /**
     * 上游过滤器只按物品判断，AE2 的容器转移能把无要素或别的要素的晶体塞进任意槽位；
     * 槽位随后在 {@code hasCrystals} 里找不到所需要素，合成被判成材料变化。
     * 菜单点击有 {@code CrystalSlot.mayPlace} 兜底，容器这条路没有，必须在这里补。
     */
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void modern$strictCrystalFilter(IPartItem<?> partItem, CallbackInfo ci) {
        crystalInv.setFilter(new IAEItemFilter() {
            @Override
            public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
                Holder<IAspect> aspect = EssentiaCrystals.aspectOf(stack);
                return aspect != null && aspect.is(MenuArcaneCraftingTerminal.aspectOf(slot));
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
