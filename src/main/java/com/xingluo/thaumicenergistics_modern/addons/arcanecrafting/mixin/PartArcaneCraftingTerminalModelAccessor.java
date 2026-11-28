package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.parts.IPartModel;
import com.beiwu.thaumicenergistics_ce.part.PartArcaneCraftingTerminal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * TECE 2.7.6 的 {@code MODELS_HAS_CHANNEL} 仍然复用 {@code MODEL_ON}：
 * 联网状态和"通电没频道"渲染同一套覆盖层，于是
 * {@code models/parts/arcane_crafting_terminal_has_channel.json} 只被缝合、从不生效。
 *
 * <p>本仓库覆盖了新的部件美术，三个状态必须各用各的模型，因此把该常量改绑。
 * 用 accessor 而不是注入 {@code <clinit>}：改绑时机由 addon 自己控制，
 * 万一将来上游修正了这里，删掉这次调用即可，不会在类初始化阶段炸掉。</p>
 */
@Mixin(value = PartArcaneCraftingTerminal.class, remap = false)
public interface PartArcaneCraftingTerminalModelAccessor {

    @Final
    @Mutable
    @Accessor("MODELS_HAS_CHANNEL")
    static void modern$setHasChannelModel(IPartModel model) {
        throw new AssertionError("mixin accessor");
    }
}
