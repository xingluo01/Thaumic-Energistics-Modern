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
 * <p>数量按「存储单位」记：1 Vis = 25 个存储单位，一个字节正好记 1 Vis
 * （{@link VisKeyType#STORAGE_UNITS_PER_VIS}）。这不是神秘使的 centivis——那边 1 Vis = 100，
 * 节点一点也是 1 Vis；跨到法杖时要先折回 Vis 再乘 100。</p>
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
