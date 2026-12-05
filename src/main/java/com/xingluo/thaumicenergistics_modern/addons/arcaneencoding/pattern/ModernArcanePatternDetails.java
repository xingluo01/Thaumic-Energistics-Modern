package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsTooltip;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 本模组奥术合成样板的解码结果。
 *
 * <p>输入直接来自样板里存的稀疏 {@link GenericStack}：替换料（流体/源质）排在候选第一位，原物品
 * 候选跟在后面回退，与 AE2 {@code AECraftingPattern.Input} 的候选顺序同构；数量就是一份容器的
 * 实际含量，规划与发配按这个数量备料、交料。不再需要在 {@code getInputs()} 上打 mixin，也不再有
 * 「样板说有替换、机器按标志硬凑」的两套判定。</p>
 */
public final class ModernArcanePatternDetails implements IPatternDetails {

    private final ModernArcanePatternData data;
    private final AEItemKey definition;
    private final ThEArcanePattern pattern;
    private final IInput[] inputs;
    private final int[] inputOfCell;
    private final List<GenericStack> outputs;

    private ModernArcanePatternDetails(ModernArcanePatternData data, AEItemKey definition) {
        this.data = data;
        this.definition = definition;
        this.pattern = data.recipe();
        List<IPatternDetails.IInput> built = new ArrayList<>();
        int[] cellIndex = new int[ModernArcanePatternData.CELLS];
        java.util.Arrays.fill(cellIndex, -1);
        for (int cell = 0; cell < ModernArcanePatternData.CELLS; cell++) {
            List<GenericStack> choices = candidatesFor(cell);
            if (choices.isEmpty()) {
                continue;
            }
            cellIndex[cell] = built.size();
            built.add(new ChoiceInput(List.copyOf(choices)));
        }
        // 元始晶体输入跟在格位后面，顺序与 TECE 一致。
        for (var entry : pattern.crystalItems().entries()) {
            ItemStack stack = com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcRegistry
                    .crystalFor(entry.aspect(), entry.amount());
            if (!stack.isEmpty()) {
                built.add(new ChoiceInput(List.of(new GenericStack(AEItemKey.of(stack), entry.amount()))));
            }
        }
        this.inputOfCell = cellIndex;
        this.inputs = built.toArray(IPatternDetails.IInput[]::new);
        // 产物为空的样板不会是合法样板，但真遇到时不要让 List.of(null) 在这里崩掉。
        GenericStack output = pattern.result().isEmpty() ? null : GenericStack.fromItemStack(pattern.result());
        this.outputs = output == null ? List.of() : List.of(output);
    }

    /** 解码一份样板；数据不完整、或解码不出配方时返回 {@code null}。 */
    public static @Nullable ModernArcanePatternDetails decode(AEItemKey what, Level level) {
        if (what == null || level == null) {
            return null;
        }
        ModernArcanePatternData data = ModernArcanePatternData.of(what.toStack(), level.registryAccess());
        if (data == null) {
            return null;
        }
        return new ModernArcanePatternDetails(data, what);
    }

    /** 样板里写的配方语义（产物、网格、Vis、晶体、格位标签）。 */
    public ThEArcanePattern pattern() {
        return pattern;
    }

    public ModernArcanePatternData data() {
        return data;
    }

    /** 这一格的主候选（可能是流体或源质）；空格返回 {@code null}。 */
    public @Nullable GenericStack slotInput(int cell) {
        return data.slotInput(cell);
    }

    /** 这一格对应的输入序号；不属于任何输入的格位返回 {@code null}。 */
    public @Nullable IInput inputForCell(int cell) {
        if (cell < 0 || cell >= inputOfCell.length) {
            return null;
        }
        int index = inputOfCell[cell];
        return index < 0 ? null : inputs[index];
    }

    private List<GenericStack> candidatesFor(int cell) {
        List<GenericStack> choices = new ArrayList<>();
        GenericStack primary = data.slotInput(cell);
        if (primary != null && primary.amount() > 0) {
            choices.add(primary);
        }
        for (ItemStack choice : pattern.cellChoices(cell)) {
            AEItemKey key = AEItemKey.of(choice);
            // 普通格位的“候选”就是它自己，与主候选重复；重复项会让同一格在候选表里出现两次。
            if (key != null && (primary == null || !key.equals(primary.what()))) {
                choices.add(new GenericStack(key, 1));
            }
        }
        return choices;
    }

    @Override
    public AEItemKey getDefinition() {
        return definition;
    }

    @Override
    public IInput[] getInputs() {
        return inputs;
    }

    @Override
    public List<GenericStack> getOutputs() {
        return outputs;
    }

    @Override
    public PatternDetailsTooltip getTooltip(Level level, TooltipFlag flags) {
        PatternDetailsTooltip tooltip = IPatternDetails.super.getTooltip(level, flags);
        if (data.hasSubstitution()) {
            tooltip.addProperty(Component.translatable(
                    "gui.thaumicenergistics_modern.pattern.substitution"));
        }
        if (data.fluidSubstitution()) {
            tooltip.addProperty(Component.translatable(
                    "gui.thaumicenergistics_modern.pattern.fluid_substitution"));
        }
        if (!data.essentiaAspects().isEmpty()) {
            tooltip.addProperty(Component.translatable(
                    "gui.thaumicenergistics_modern.pattern.essentia_substitution"));
        }
        return tooltip;
    }

    /** 与 TECE 的 ItemChoicesInput 同语义：列举全部候选，命中任意一个即可。 */
    private record ChoiceInput(List<GenericStack> choices) implements IPatternDetails.IInput {
        @Override
        public GenericStack[] getPossibleInputs() {
            return choices.toArray(GenericStack[]::new);
        }

        @Override
        public long getMultiplier() {
            return 1;
        }

        @Override
        public boolean isValid(AEKey input, Level level) {
            for (GenericStack choice : choices) {
                if (input.equals(choice.what())) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public @Nullable AEKey getRemainingKey(AEKey template) {
            return null;
        }
    }
}
