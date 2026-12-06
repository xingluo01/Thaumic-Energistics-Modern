package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.jei;

import com.beiwu.thaumicenergistics_ce.integration.jei.ArcaneCraftingRecipeTransfer;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.integration.jei.JeiTransferCells;
import com.xingluo.thaumicenergistics_modern.integration.jei.JeiTransferSender;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把上游「缺料就整次拒绝」的 Ctrl 语义改回本模组旧版注入式修复的行为。
 *
 * <p>上游 2.7.6.5 的转移处理器先给九宫每格挑一个模板：有存量或可合成的格子能过，两者都没有的进
 * {@code missingCells}；只要 {@code missingCells} 非空就直接返回 {@code createUserErrorForMissingSlots}，
 * <b>按住 Ctrl 也一样拒绝</b>，玩家因此连「先把拿得到的八格填上」都做不到。旧版本仓的注入是在这两个
 * 报错出口放行：Ctrl 时照填能填的格、再补晶体槽，缺的留空自己补。</p>
 *
 * <p>这里只回复这一条语义，不动上游新加的东西：模板按存量挑选、可合成格子的蓝色提示、
 * {@code craftMissing} 让服务端真去下单，都保持上游原样；非 Ctrl 时同样保持上游原样。
 * 填充走 {@link JeiTransferSender}：一格里带的是 {@link JeiTransferCells} 给出的候选表，
 * 由服务端按物品 + 组件比对取料，{@code Ingredient} 只看物品会把组件钉死的格子（元始魔力那类水晶）
 * 抹成同一种。</p>
 */
@Mixin(value = ArcaneCraftingRecipeTransfer.class, remap = false)
public abstract class ArcaneCraftingTransferCtrlMixin {

    private static final String TRANSFER = "transferRecipe(Lcom/beiwu/thaumicenergistics_ce/menu/"
            + "MenuArcaneCraftingTerminal;Lnet/minecraft/world/item/crafting/RecipeHolder;"
            + "Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)"
            + "Lmezz/jei/api/recipe/transfer/IRecipeTransferError;";

    private static final String HELPER = "Lmezz/jei/api/recipe/transfer/IRecipeTransferHandlerHelper;";

    private static final String SEND_TO_SERVER = "Lnet/neoforged/neoforge/network/PacketDistributor;"
            + "sendToServer(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;"
            + "[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V";

    private static final int GRID_SIZE = 9;

    /** 缺料格在 JEI 里没有对应槽位时的报错出口。 */
    @Inject(
            method = TRANSFER,
            at = @At(
                    value = "INVOKE",
                    target = HELPER
                            + "createUserErrorWithTooltip(Lnet/minecraft/network/chat/Component;)"
                            + "Lmezz/jei/api/recipe/transfer/IRecipeTransferError;",
                    remap = false),
            cancellable = true,
            remap = false)
    private void modern$ctrlBypassTooltip(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        modern$allowWhenCtrl(menu, recipe, display, maxTransfer, doTransfer, cir);
    }

    /** 缺料格有对应槽位时的报错出口，会顺带把缺的格子标红。 */
    @Inject(
            method = TRANSFER,
            at = @At(
                    value = "INVOKE",
                    target = HELPER
                            + "createUserErrorForMissingSlots(Lnet/minecraft/network/chat/Component;"
                            + "Ljava/util/Collection;)Lmezz/jei/api/recipe/transfer/IRecipeTransferError;",
                    remap = false),
            cancellable = true,
            remap = false)
    private void modern$ctrlBypassHighlight(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        modern$allowWhenCtrl(menu, recipe, display, maxTransfer, doTransfer, cir);
    }

    /**
     * Ctrl 下单那条路：上游把补晶体槽关在 {@code if (!craftMissing)} 里，按下 Ctrl 就整段跳过，
     * 于是「Ctrl 一次到位」被拆成两步——网格填了、缺料下单了，水晶槽仍是空的，下一次合成因 Vis
     * 不足失败，得再点一次转移才补上。这里在发包之后补一次，恢复旧版行为。
     *
     * <p>补槽按「需求 − 已有」计算，天然幂等：上游在非 Ctrl 分支随后也补时，第二次是 0 动作，
     * 只是多一个客户端动作包。</p>
     */
    @Inject(
            method = TRANSFER,
            at = @At(value = "INVOKE", target = SEND_TO_SERVER, shift = At.Shift.AFTER, remap = false),
            remap = false)
    private void modern$topUpCrystalsAfterCtrlOrder(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfo ci) {
        if (!doTransfer || !Screen.hasControlDown()) {
            return;
        }
        String recipeId = recipe.id().toString();
        if (maxTransfer) {
            menu.fillRecipeMax(recipeId);
        } else {
            menu.fillRecipeCrystals(recipeId);
        }
    }

    /**
     * Ctrl 按下时照 AE2 的同名语义先填能填的九宫（缺的留空，不拦），再走上游的晶体槽补货；
     * 不按 Ctrl 则什么都不做，让上游照常返回缺料错误。
     */
    private static void modern$allowWhenCtrl(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            IRecipeSlotsView display,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        if (!Screen.hasControlDown()) {
            return;
        }
        if (doTransfer) {
            JeiTransferSender.send(menu, JeiTransferCells.candidates(recipe, display, GRID_SIZE));
            String recipeId = recipe.id().toString();
            if (maxTransfer) {
                menu.fillRecipeMax(recipeId);
            } else {
                menu.fillRecipeCrystals(recipeId);
            }
        }
        cir.setReturnValue(null);
        cir.cancel();
    }
}
