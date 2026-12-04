package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * 奥术样板携带的编码开关与源质替换表。
 *
 * <p>TECE 2.7.6.3 的样板记录只有格位标签，没有流体/源质字段。这里把编码时的三个开关
 * 写进样板物品的 {@code CustomData}，与 TECE 自己的 {@code Pattern} 子标签并列：
 * {@code Substitution} 与 {@code FluidSubstitution} 是布尔，{@code EssentiaSubstitution}
 * 记录「格位 → 要素 id」。记录的是玩家编码格里的实际容器，不是样板显示堆里的物品——
 * 配方显示常常是空容器，靠它推不出要素。</p>
 */
public final class ArcanePatternFlags {

    private static final String SUBSTITUTION = "Substitution";
    private static final String FLUID = "FluidSubstitution";
    private static final String ESSENTIA = "EssentiaSubstitution";

    private ArcanePatternFlags() {}

    /**
     * @param substitution       物品替换（格位接受标签的任意成员）
     * @param fluidSubstitution  流体替换（桶装输入可用网络流体顶替）
     * @param essentiaAspects    格位下标 → 要素 id；空表表示没有源质替换
     */
    public record Flags(
            boolean substitution,
            boolean fluidSubstitution,
            Map<Integer, ResourceLocation> essentiaAspects) {

        public static final Flags NONE = new Flags(false, false, Map.of());
    }

    /**
     * 样板里有没有本模组写的开关记录。老样板（或别的模组产的样板）没有这一段，
     * 读出来会是「全关」，载入时不该拿它去覆盖界面上的开关。
     */
    public static boolean present(ItemStack pattern) {
        CompoundTag tag = pattern.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(SUBSTITUTION) || tag.contains(FLUID) || tag.contains(ESSENTIA);
    }

    public static Flags read(ItemStack pattern) {
        CompoundTag tag = pattern.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        Map<Integer, ResourceLocation> aspects = new LinkedHashMap<>();
        CompoundTag stored = tag.getCompound(ESSENTIA);
        for (String key : stored.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(stored.getString(key));
            if (id == null) {
                continue;
            }
            try {
                aspects.put(Integer.parseInt(key), id);
            } catch (NumberFormatException ignored) {
                // 非本模组写的键，跳过。
            }
        }
        return new Flags(tag.getBoolean(SUBSTITUTION), tag.getBoolean(FLUID), aspects);
    }

    public static void write(ItemStack pattern, Flags flags) {
        if (pattern.isEmpty()) {
            return;
        }
        CompoundTag tag = pattern.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        putBool(tag, SUBSTITUTION, flags.substitution());
        putBool(tag, FLUID, flags.fluidSubstitution());
        if (flags.essentiaAspects().isEmpty()) {
            tag.remove(ESSENTIA);
        } else {
            CompoundTag stored = new CompoundTag();
            flags.essentiaAspects()
                    .forEach((cell, id) -> stored.putString(Integer.toString(cell), id.toString()));
            tag.put(ESSENTIA, stored);
        }
        pattern.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static void putBool(CompoundTag tag, String key, boolean value) {
        if (value) {
            tag.putBoolean(key, true);
        } else {
            tag.remove(key);
        }
    }
}
