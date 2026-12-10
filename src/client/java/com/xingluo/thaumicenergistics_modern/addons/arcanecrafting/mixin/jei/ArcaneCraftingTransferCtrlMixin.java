package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.jei;

import appeng.core.network.serverbound.FillCraftingGridFromRecipePacket;
import com.beiwu.thaumicenergistics_ce.integration.jei.ArcaneCraftingRecipeTransfer;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.integration.jei.JeiTransferCells;
import com.xingluo.thaumicenergistics_modern.integration.jei.JeiTransferSender;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把上游「缺料就整次拒绝」的 Ctrl 语义改回本模组旧版注入式修复的行为。
 *
 * <p>上游 2.7.6.5 的转移处理器先给九宫每格挑一个模板：有存量或可合成的格子能过，两者都没有的进
 * {@code missingCells}；只要 {@code missingCells} 非空就直接返回 {@code createUserErrorForMissingSlots}，
 * <b>按住 Ctrl 也一样拒绝</b>，玩家因此连「先把拿得到的八格填上」都做不到。这里在这两个报错出口放行：
 * Ctrl 时照填能填的格、缺的交给服务端下单、再补晶体槽。</p>
 *
 * <p>填充一律走 {@link JeiTransferSender}：一格里带的是 {@link JeiTransferCells} 给出的候选表，
 * 由服务端按物品 + 组件比对取料，{@code Ingredient} 只看物品会把组件钉死的格子（元始魔力那类水晶）
 * 抹成同一种。Ctrl 与非 Ctrl 走同一条，区别只在 {@code craftMissing}。</p>
 *
 * <p>提示样式另起一层：上游 {@code CraftableIngredients} 只有纯色高亮，这里在
 * {@link #modern$ae2StyleShortfallHint} 里换成 {@link ArcaneTransferHint}，与 AE2 自家的缺料读数同款。</p>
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

    /** 发包调用点只有载荷，菜单、配方与显示都得从外层方法预捕获。 */
    private MenuArcaneCraftingTerminal modern$menu;

    private RecipeHolder<?> modern$recipe;

    private IRecipeSlotsView modern$display;

    private boolean modern$maxTransfer;

    @Inject(method = TRANSFER, at = @At("HEAD"), remap = false)
    private void modern$captureContext(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        modern$menu = menu;
        modern$recipe = recipe;
        modern$display = display;
        modern$maxTransfer = maxTransfer;
    }

    /**
     * 上游准备发 AE2 的九宫填充包时改发自有载荷，把「JEI 里看到的候选」逐格带到服务端。
     *
     * <p>AE2 的包在服务端把模板重新包成 {@code Ingredient.of(模板)}，而 {@code Ingredient.ItemValue}
     * 的匹配只认物品、丢组件；服务端解析不到真实配方时就走这条回退，元始魔力那类靠
     * {@code thaumaturge:crystal_aspect} 区分的六格会被抹成同一种水晶。其余网络包一律原样透传，
     * 免得以后上游再加发包点时被无声吞掉。</p>
     *
     * <p>顺带补回 Ctrl 下单后的晶体槽：上游把这一步关在 {@code if (!craftMissing)} 里，按下 Ctrl
     * 就整段跳过，于是「Ctrl 一次到位」被拆成两步——网格填了、缺料下单了，水晶槽仍是空的，
     * 下一次合成因 Vis 不足失败。补槽按「需求 − 已有」计算，天然幂等：上游在非 Ctrl 分支随后
     * 也补时，第二次是 0 动作。</p>
     */
    @Redirect(
            method = TRANSFER,
            at = @At(value = "INVOKE", target = SEND_TO_SERVER, remap = false),
            remap = false)
    private void modern$sendGridFill(CustomPacketPayload payload, CustomPacketPayload[] extra) {
        if (!(payload instanceof FillCraftingGridFromRecipePacket) || modern$menu == null) {
            PacketDistributor.sendToServer(payload, extra);
            return;
        }
        boolean craftMissing = Screen.hasControlDown();
        JeiTransferSender.send(
                modern$menu, JeiTransferCells.candidates(modern$recipe, modern$display, GRID_SIZE), craftMissing);
        if (!craftMissing || modern$recipe == null) {
            return;
        }
        String recipeId = modern$recipe.id().toString();
        if (modern$maxTransfer) {
            modern$menu.fillRecipeMax(recipeId);
        } else {
            modern$menu.fillRecipeCrystals(recipeId);
        }
    }

    /**
     * 上游「可合成但还没下单」的纯色提示，换成与 AE2 同款的逐格着色与缺料计数。
     *
     * <p>上游那个 {@code CraftableIngredients} 是 TECE 的包内类型，这里不能直接引用，
     * 只按类名判定：只要返回的是它，就换成 {@link ArcaneTransferHint}。</p>
     */
    @Inject(method = TRANSFER, at = @At("RETURN"), cancellable = true, remap = false)
    private void modern$ae2StyleShortfallHint(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        IRecipeTransferError returned = cir.getReturnValue();
        if (returned != null
                && returned.getClass().getName().endsWith("ArcaneCraftingRecipeTransfer$CraftableIngredients")) {
            cir.setReturnValue(ArcaneTransferHint.of(menu, recipe, display, Screen.hasControlDown()));
        }
    }

    /**
     * Ctrl 按下时照 AE2 的同名语义先填能填的九宫（缺的留空，不拦），缺的格子由服务端下单、
     * 再走上游的晶体槽补货；不按 Ctrl 则什么都不做，让上游照常返回缺料错误。
     *
     * <p>「只是预览」的那次调用（{@code doTransfer=false}，JEI 用来画按钮）返回
     * {@link ArcaneTransferHint}：这样按着 Ctrl 悬停时看到的是 AE2 那套逐格着色与缺料计数，
     * 而不是一块纯色。真正点击时（{@code doTransfer=true}）才发货。</p>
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
        if (!doTransfer) {
            cir.setReturnValue(ArcaneTransferHint.of(menu, recipe, display, true));
            cir.cancel();
            return;
        }
        JeiTransferSender.send(menu, JeiTransferCells.candidates(recipe, display, GRID_SIZE), true);
        String recipeId = recipe.id().toString();
        if (maxTransfer) {
            menu.fillRecipeMax(recipeId);
        } else {
            menu.fillRecipeCrystals(recipeId);
        }
        cir.setReturnValue(null);
        cir.cancel();
    }
}
