package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern;

import appeng.api.stacks.GenericStack;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.HolderLookup;
import org.jspecify.annotations.Nullable;

/**
 * 本模组奥术合成样板承载的数据。
 *
 * <p>这是与 TECE 样板最本质的区别：<b>每一格的输入是一份 {@link GenericStack}</b>，物品、流体、源质
 * 都是一等公民，写进样板本身就带数量。TECE 的样板只有九格 {@link ItemStack}，替换料只能靠样板上的
 * 附加开关在 {@code getInputs()} 里现编，规划与发配看不到它的真实数量。</p>
 *
 * <p>配方语义（产物、网格、Vis、元始晶体、格位标签）沿用 TECE 的 {@link ThEArcanePattern} 结构，
 * 只作为存档载荷；研究门槛不写入（知识核心与本模组样板无关）。</p>
 *
 * @param slotInputs 与九宫格同序的主候选，空格为 {@code null}；排在候选第一位
 * @param fluidSubstitution 编码时是否开了流体替换，仅用于界面回显
 * @param essentiaAspects 格位下标 → 要素 id，仅用于界面回显
 */
public record ModernArcanePatternData(
        ThEArcanePattern recipe,
        List<GenericStack> slotInputs,
        boolean fluidSubstitution,
        Map<Integer, ResourceLocation> essentiaAspects) {

    public static final int CELLS = ThEArcanePattern.MAX_GRID;

    private static final String TAG_RECIPE = "Recipe";
    private static final String TAG_INPUTS = "Inputs";
    private static final String TAG_FLUID = "FluidSubstitution";
    private static final String TAG_ESSENTIA = "EssentiaSubstitution";
    private static final String TAG_CELL = "Cell";
    private static final String TAG_ASPECT = "Aspect";

    public ModernArcanePatternData {
        slotInputs = pad(slotInputs);
        essentiaAspects = Map.copyOf(essentiaAspects);
    }

    private static List<GenericStack> pad(List<GenericStack> inputs) {
        List<GenericStack> padded = new ArrayList<>(CELLS);
        for (int cell = 0; cell < CELLS; cell++) {
            padded.add(cell < inputs.size() ? inputs.get(cell) : null);
        }
        // 空格位就是 null，不能用 List.copyOf（它拒收 null 元素，会在运行时抛 NPE）。
        return Collections.unmodifiableList(padded);
    }

    public @Nullable GenericStack slotInput(int cell) {
        return cell < 0 || cell >= slotInputs.size() ? null : slotInputs.get(cell);
    }

    /** 有没有任何一格用的是非物品主候选，供 tooltip 判断要不要提示替换。 */
    public boolean hasSubstitution() {
        for (GenericStack input : slotInputs) {
            if (input != null && !(input.what() instanceof appeng.api.stacks.AEItemKey)) {
                return true;
            }
        }
        return false;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put(TAG_RECIPE, recipe.save(registries));
        ListTag inputs = new ListTag();
        for (GenericStack input : slotInputs) {
            inputs.add(GenericStack.writeTag(registries, input));
        }
        tag.put(TAG_INPUTS, inputs);
        tag.putBoolean(TAG_FLUID, fluidSubstitution);
        ListTag aspects = new ListTag();
        for (var entry : essentiaAspects.entrySet()) {
            CompoundTag one = new CompoundTag();
            one.putInt(TAG_CELL, entry.getKey());
            one.putString(TAG_ASPECT, entry.getValue().toString());
            aspects.add(one);
        }
        tag.put(TAG_ESSENTIA, aspects);
        return tag;
    }

    public static @Nullable ModernArcanePatternData load(HolderLookup.Provider registries, CompoundTag tag) {
        if (!tag.contains(TAG_RECIPE, Tag.TAG_COMPOUND)) {
            return null;
        }
        ThEArcanePattern recipe = ThEArcanePattern.load(registries, tag.getCompound(TAG_RECIPE));
        if (recipe == null) {
            return null;
        }
        List<GenericStack> inputs = new ArrayList<>(CELLS);
        ListTag inputTags = tag.getList(TAG_INPUTS, Tag.TAG_COMPOUND);
        for (int cell = 0; cell < CELLS; cell++) {
            CompoundTag one = cell < inputTags.size() ? inputTags.getCompound(cell) : new CompoundTag();
            inputs.add(one.isEmpty() ? null : GenericStack.readTag(registries, one));
        }
        Map<Integer, ResourceLocation> aspects = new LinkedHashMap<>();
        ListTag aspectTags = tag.getList(TAG_ESSENTIA, Tag.TAG_COMPOUND);
        for (int i = 0; i < aspectTags.size(); i++) {
            CompoundTag one = aspectTags.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(one.getString(TAG_ASPECT));
            if (id != null) {
                aspects.put(one.getInt(TAG_CELL), id);
            }
        }
        return new ModernArcanePatternData(recipe, inputs, tag.getBoolean(TAG_FLUID), aspects);
    }

    public void writeTo(ItemStack stack, HolderLookup.Provider registries) {
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(save(registries)));
    }

    public static @Nullable ModernArcanePatternData of(ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            return null;
        }
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        return custom == null ? null : load(registries, custom.copyTag());
    }
}
