package com.xingluo.thaumicenergistics_modern.addons.visstorage;

import com.mojang.serialization.MapCodec;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code thaumicenergistics_modern:vis} 网络条目类型。
 *
 * <p>1 字节存 25 centivis，1 Vis 是 100 centivis，所以每个 Vis 占 4 字节。
 * 显示时用 {@code amountPerUnit=100} 把 centivis 折回 Vis。</p>
 */
public final class VisKeyType extends AEKeyType {

    public static final ResourceLocation ID = ThaumicEnergisticsModern.id("vis");
    public static final VisKeyType INSTANCE = new VisKeyType();

    private VisKeyType() {
        super(ID, VisKey.class, Component.translatable("ae2.keytype.thaumicenergistics_modern.vis"));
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
        return 100;
    }

    @Override
    public int getAmountPerUnit() {
        return 100;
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
