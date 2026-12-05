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
 * <p>内部一律记「存储单位」：每字节 25 个单位，一个字节正好记 1 Vis，容量直接等于字节数；
 * 界面用 {@link #getAmountPerUnit()} 一除就显示成 Vis。</p>
 *
 * <p><b>这不是神秘使的 centivis。</b> 神秘使里 1 Vis = 100 centivis（{@code WandEconomy} 与
 * 节点一点都是 100），法杖里存的整数就是那个刻度。这里的 25 只服务 AE 存储密度，
 * 跨到法杖时必须先折回 Vis 再乘 100，不能拿 25 当兑换率。</p>
 */
public final class VisKeyType extends AEKeyType {

    public static final ResourceLocation ID = ThaumicEnergisticsModern.id("vis");
    public static final VisKeyType INSTANCE = new VisKeyType();

    /** 1 Vis 折 25 个存储单位，与每字节的存储密度相同，一个字节正好记 1 Vis。 */
    public static final int STORAGE_UNITS_PER_VIS = 25;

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
        return STORAGE_UNITS_PER_VIS;
    }

    @Override
    public int getAmountPerUnit() {
        return STORAGE_UNITS_PER_VIS;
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
