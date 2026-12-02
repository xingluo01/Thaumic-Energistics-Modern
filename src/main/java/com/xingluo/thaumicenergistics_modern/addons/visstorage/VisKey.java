package com.xingluo.thaumicenergistics_modern.addons.visstorage;

import com.mojang.serialization.MapCodec;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 网络中的灵气条目。灵气只有一种，没有要素区分，所以用单例 Key 表达。
 *
 * <p>数量单位是 centivis：1 Vis = 25 centivis（节点一点是 100 centivis，即 4 Vis）。{@link VisKeyType} 把每字节换算成
 * 25 centivis，正好是 4 字节 = 1 Vis。</p>
 */
public final class VisKey extends AEKey {

    public static final VisKey INSTANCE = new VisKey();
    public static final MapCodec<VisKey> MAP_CODEC = MapCodec.unit(INSTANCE);

    /**
     * 显示名直接用神秘使的 Auram（灵气）要素：同一套中英文本，不在本模组另立一份。
     * 要素（源质）术语由 TECE 统一，这里跟它走。
     */
    public static final Component DISPLAY_NAME = Component.translatable("aspect.thaumaturge.auram");

    private VisKey() {}

    @Override
    public AEKeyType getType() {
        return VisKeyType.INSTANCE;
    }

    @Override
    public AEKey dropSecondary() {
        return this;
    }

    @Override
    public CompoundTag toTag(HolderLookup.Provider registries) {
        return new CompoundTag();
    }

    @Override
    public Object getPrimaryKey() {
        return "vis";
    }

    @Override
    public ResourceLocation getId() {
        return ThaumicEnergisticsModern.id("vis");
    }

    @Override
    public void writeToPacket(RegistryFriendlyByteBuf buffer) {
        // 单例 Key 没有负载
    }

    @Override
    protected Component computeDisplayName() {
        return DISPLAY_NAME;
    }

    @Override
    public void addDrops(long amount, List<ItemStack> drops, Level level, BlockPos pos) {
        // 灵气不落物品
    }

    @Override
    public boolean hasComponents() {
        return false;
    }
}
