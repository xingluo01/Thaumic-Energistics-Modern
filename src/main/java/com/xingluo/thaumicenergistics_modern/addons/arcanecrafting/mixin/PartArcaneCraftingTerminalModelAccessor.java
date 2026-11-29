package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.parts.IPartModel;
import com.beiwu.thaumicenergistics_ce.part.PartArcaneCraftingTerminal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 部件的 {@code MODELS_HAS_CHANNEL} 复用 {@code MODEL_ON}：联网与「通电但没频道」渲染同一套
 * 覆盖层，于是 {@code models/parts/arcane_crafting_terminal_has_channel.json} 只被缝合、
 * 从不生效。本仓库覆盖了新的部件美术，三个状态必须各用各的模型，因此改绑该常量。
 *
 * <p>用 accessor 而非注入 {@code <clinit>}：改绑时机由 addon 控制，不依赖类初始化顺序。</p>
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
