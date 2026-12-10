package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.parts.IPartHost;
import appeng.util.Platform;
import com.beiwu.thaumicenergistics_ce.item.ItemVisConnectionCard;
import com.beiwu.thaumicenergistics_ce.part.PartVisInterface;
import com.xingluo.thaumicenergistics_modern.addons.extendedassembler.VisRelayLookup;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 魔力访问卡的提示行改成「频率：xxxx」口径。
 *
 * <p>上游把绑定结果写成维度与坐标，玩家看到的是一串数字，读不出这张卡接的是哪一路魔力。
 * 上游的绑定本身仍按方块位置记（{@code VisRelayPosition} 三件套不动），这里只在绑定的同一
 * 时刻把该中继接口的 P2P 频率一并抄进卡里，供提示行显示；频率显示格式照抄 AE2 内存卡复制
 * P2P 频率那一行：四位十六进制、逐位取 {@link appeng.api.util.AEColor#whiteVariant} 上色、
 * 加粗，外层套灰色。</p>
 *
 * <p>本类不拦截绑定逻辑：HEAD 只写自定义键，上游随后 {@code bind()} 复制整份 tag 再加自己的
 * 三件套，先写后复制不会互相覆盖。旧卡（本次更新前绑定的）没有频率键，提示退回「未知」。</p>
 */
@Mixin(value = ItemVisConnectionCard.class, remap = false)
public abstract class ItemVisConnectionCardMixin {

    /** 与上游 {@code VisRelayPosition} 等同级存放；读卡那边按同频率在该网络里找输出端。 */
    @Unique
    private static final String modern$FREQUENCY_KEY = VisRelayLookup.FREQUENCY_KEY;

    /** 上游提示行的公共前缀，用来把整行撤掉重画。 */
    @Unique
    private static final String modern$UPSTREAM_KEY_PREFIX = "item.thaumicenergistics_ce.vis_connection_card.";

    /**
     * 绑定的同时记下中继接口的频率。
     *
     * <p>条件与上游完全一致（潜行、点到 {@code IPartHost}、选中的是输出端），只是上游把
     * 真正的写入放在服务端分支里，这里也只在服务端写，避免客户端改动本地副本。</p>
     */
    @Inject(method = "onItemUseFirst", at = @At("HEAD"), remap = false)
    private void modern$captureFrequency(ItemStack stack, UseOnContext context,
            CallbackInfoReturnable<InteractionResult> cir) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown() || context.getLevel().isClientSide()) {
            return;
        }
        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof IPartHost host)) {
            return;
        }
        if (!(host.selectPartWorld(context.getClickLocation()).part instanceof PartVisInterface relay)
                || !relay.isOutput()) {
            return;
        }
        var data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        tag.putShort(modern$FREQUENCY_KEY, relay.getFrequency());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /**
     * 撤掉上游的提示行，按两态重画。
     *
     * <p>未绑定只留一行操作提示；已绑定换成一行「频率：四位十六进制」。撤销按翻译键前缀匹配，
     * 上游将来加减行都不会把别的行误删。</p>
     *
     * <p>「绑过没有」按频率键判定，不按坐标键：上游新版的 {@code bind()} 只写频率、不再写
     * {@code VisRelayPosition}，按坐标判定会让新卡一直显示未绑定；本仓注入层在旧版上会补写频率，
     * 两种上游都能判对。旧卡（本次更新前绑定的）没有频率键，仍按未绑定显示。</p>
     */
    @Inject(method = "appendHoverText", at = @At("TAIL"), remap = false)
    private void modern$rewriteTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines,
            TooltipFlag flags, CallbackInfo ci) {
        lines.removeIf(line -> line.getContents() instanceof TranslatableContents contents
                && contents.getKey().startsWith(modern$UPSTREAM_KEY_PREFIX));

        var data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? null : data.copyTag();
        if (tag == null || !tag.contains(modern$FREQUENCY_KEY)) {
            lines.add(Component.translatable("item.thaumicenergistics_modern.vis_connection_card.bind_hint")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        lines.add(Component.translatable("item.thaumicenergistics_modern.vis_connection_card.frequency",
                tag.getShort(modern$FREQUENCY_KEY) == 0
                        ? Component.translatable(
                                "item.thaumicenergistics_modern.vis_connection_card.frequency.unknown")
                        : Platform.p2p().toColoredHexString(tag.getShort(modern$FREQUENCY_KEY))
                                .withStyle(ChatFormatting.BOLD))
                .withStyle(ChatFormatting.GRAY));
    }
}
