package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.behaviors.ContainerItemStrategies;
import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AEKeyType;
import appeng.api.stacks.GenericStack;
import com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcRegistry;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ArcanePatternDetails;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcanePatternFlags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 给带编码开关的奥术样板补上流体与源质输入候选。
 *
 * <p>AE2 的合成样板在编码时就把桶换成流体 key，装配室再把流体包装回桶。这里按同样的
 * 顺序重建候选：源质与流体排在物品前面，提供方按候选顺序抽料；物品候选保留在后面，
 * 网络里没有替换料时仍能回退到原物品。格位与 TECE 构建输入时同序，输入序号不会错位。</p>
 */
@Mixin(value = ArcanePatternDetails.class, remap = false)
public abstract class ArcanePatternEssentiaInputsMixin {

    @Inject(method = "getInputs", at = @At("RETURN"), cancellable = true, remap = false)
    private void modern$addSubstitutionInputs(CallbackInfoReturnable<IPatternDetails.IInput[]> cir) {
        var details = (ArcanePatternDetails) (Object) this;
        var flags = ArcanePatternFlags.read(details.getDefinition().toStack());
        if (!flags.fluidSubstitution() && flags.essentiaAspects().isEmpty()) {
            return;
        }
        List<IPatternDetails.IInput> rebuilt = new ArrayList<>();
        var grid = details.pattern().grid();
        for (int cell = 0; cell < grid.size(); cell++) {
            List<GenericStack> choices = new ArrayList<>();
            var aspectId = flags.essentiaAspects().get(cell);
            GenericStack fluid = flags.fluidSubstitution() ? containedFluid(grid.get(cell)) : null;
            if (aspectId != null) {
                // 与 AE2 的流体替换一致：替换开启后该格位只认替换料，不再回退到原物品。
                choices.add(new GenericStack(AEssentiaKey.of(aspectId), 1));
            } else if (fluid != null) {
                choices.add(fluid);
            } else {
                for (ItemStack choice : details.pattern().cellChoices(cell)) {
                    AEItemKey key = AEItemKey.of(choice);
                    if (key != null) {
                        choices.add(new GenericStack(key, 1));
                    }
                }
            }
            if (choices.isEmpty()) {
                continue;
            }
            rebuilt.add(new ChoiceInput(List.copyOf(choices)));
        }
        // 晶体输入跟在格位后面，顺序与 TECE 一致。
        for (var entry : details.pattern().crystalItems().entries()) {
            ItemStack stack = TcRegistry.crystalFor(entry.aspect(), entry.amount());
            if (!stack.isEmpty()) {
                rebuilt.add(new ChoiceInput(List.of(new GenericStack(AEItemKey.of(stack), entry.amount()))));
            }
        }
        cir.setReturnValue(rebuilt.toArray(IPatternDetails.IInput[]::new));
    }

    /**
     * 桶里装着的流体。范围与 AE2 的合成样板一致：只认桶和奶桶，
     * 其他容器（储罐、安瓿）倒出来是什么、剩下算什么，没有统一答案。
     */
    private static @Nullable GenericStack containedFluid(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        var item = stack.getItem();
        if (!(item instanceof BucketItem) && !(item instanceof MilkBucketItem)) {
            return null;
        }
        GenericStack contained = ContainerItemStrategies.getContainedStack(stack, AEKeyType.fluids());
        if (contained == null || contained.amount() <= 0) {
            return null;
        }
        return new GenericStack(contained.what(), contained.amount());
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
