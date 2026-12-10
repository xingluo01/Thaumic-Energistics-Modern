package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.storage.StorageCells;
import appeng.core.localization.PlayerMessages;
import appeng.recipes.game.StorageCellDisassemblyRecipe;
import appeng.util.InteractionUtil;
import com.beiwu.thaumicenergistics_ce.item.ItemEssentiaCell;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * 给源质存储元件补上 AE2 元件的「潜行 + 右键拆解」手势。
 *
 * <p>AE2 的拆解手势写在 {@code BasicStorageCell} 自己的 {@code use} 里；TECE 2.7.6.5 的
 * {@code ItemEssentiaCell} 只实现 {@code IBasicCellItem}、直接继承 {@code Item}，没有覆写这两个方法，
 * 于是数据里即使有 {@code ae2:storage_cell_disassembly} 配方也拆不开。</p>
 *
 * <p>这里直接往目标类补两个覆写方法：{@code use} 与 {@code onItemUseFirst} 的父类默认实现都是
 * 「什么都不做」，所以不需要调 {@code super}，只在认得元件、且拆得成时才给出结果，其余情况原样返回。
 * 上游若在 TECE 里内建同一套手势，本注入要随之删除（否则类里会出现同签名方法）。</p>
 */
@Mixin(value = ItemEssentiaCell.class, remap = false)
public abstract class ItemEssentiaCellDisassemblyMixin {

    /** 潜行 + 右键空中：与 AE2 元件同一手势。 */
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (modern$disassemble(stack, level, player)) {
            return new InteractionResultHolder<>(
                    InteractionResult.sidedSuccess(level.isClientSide()), stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    /** 潜行 + 右键方块：同一手势；不潜行或拆不成时交回默认行为。 */
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (modern$disassemble(stack, context.getLevel(), context.getPlayer())) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
        }
        return InteractionResult.PASS;
    }

    /**
     * 拆不拆得成由 {@code ae2:storage_cell_disassembly} 决定：产物写在那份配方里，
     * 没写拆解配方的等级（创造元件）自然不响应，不需要另一个开关。
     */
    @Unique
    private boolean modern$disassemble(ItemStack stack, Level level, Player player) {
        if (player == null || !InteractionUtil.isInAlternateUseMode(player)) {
            return false;
        }
        List<ItemStack> results = StorageCellDisassemblyRecipe.getDisassemblyResult(level, stack.getItem());
        if (results.isEmpty()) {
            return false;
        }
        var inventory = player.getInventory();
        if (inventory.getSelected() != stack) {
            return false;
        }
        // 有内容就先别拆：外壳能重做，源质丢了找不回来。
        var content = StorageCells.getCellInventory(stack, null);
        if (content != null && !content.getAvailableStacks().isEmpty()) {
            player.displayClientMessage(PlayerMessages.OnlyEmptyCellsCanBeDisassembled.text(), true);
            return false;
        }
        inventory.setItem(inventory.selected, ItemStack.EMPTY);
        for (ItemStack result : results) {
            inventory.placeItemBackInInventory(result.copy());
        }
        // 升级卡属于元件不属于外壳，拆完退回玩家。
        for (ItemStack upgrade : ((ItemEssentiaCell) (Object) this).getUpgrades(stack)) {
            inventory.placeItemBackInInventory(upgrade);
        }
        return true;
    }
}
