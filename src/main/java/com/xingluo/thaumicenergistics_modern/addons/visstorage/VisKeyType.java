package com.xingluo.thaumicenergistics_modern.addons.visstorage;

import com.mojang.serialization.MapCodec;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code thaumicenergistics_modern:vis} 网络条目类型。
 *
 * <p>内部一律记 centivis：节点一点是 100 centivis（与 {@code NodeCentivis.CENTIVIS_PER_POINT} 一致）。
 * 对外 1 Vis 折 25 centivis，与每字节的存储密度一致，所以一个字节记 1 Vis，容量直接等于字节数。</p>
 */
public final class VisKeyType extends AEKeyType {

    public static final ResourceLocation ID = ThaumicEnergisticsModern.id("vis");
    public static final VisKeyType INSTANCE = new VisKeyType();

    /** 1 Vis 折 25 centivis，与每字节的存储密度相同，一个字节正好记 1 Vis。 */
    public static final int CENTIVIS_PER_VIS = 25;

    private VisKeyType() {
        super(ID, VisKey.class, VisKey.DISPLAY_NAME);
    }

    @Override
    public MapCodec<? extends AEKey> codec() {
        return VisKey.MAP_CODEC;
    }

    @Override
    public AEKey readFromPacket(RegistryFriendlyByteBuf buffer) {
        return VisKey.INSTANCE;
    }

    @Override
    public int getAmountPerByte() {
        return 25;
    }

    @Override
    public int getAmountPerOperation() {
        return CENTIVIS_PER_VIS;
    }

    @Override
    public int getAmountPerUnit() {
        return CENTIVIS_PER_VIS;
    }

    @Override
    public String getUnitSymbol() {
        return "Vis";
    }

    @Override
    public boolean supportsFuzzyRangeSearch() {
        return false;
    }
}
