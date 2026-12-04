package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.jei;

import appeng.core.network.serverbound.FillCraftingGridFromRecipePacket;
import com.beiwu.thaumicenergistics_ce.integration.jei.ArcaneCraftingRecipeTransfer;
import com.beiwu.thaumicenergistics_ce.integration.jei.ArcaneRecipeTypes;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.network.ArcaneGridFillPayload;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 奥术配方的转移本来就会把缺料拦下来。AE2 的规矩是按住 Ctrl 时把缺料交给网络自动下单，
 * 这里在两处报错出口放行；不按 Ctrl 时行为保持上游原样。
 *
 * <p>发包这一步换成自有载荷 {@link ArcaneGridFillPayload}：AE2 的
 * {@code FillCraftingGridFromRecipePacket} 会在服务端把模板重新包成 {@code Ingredient}
 * 再按存量挑物品，而 {@code Ingredient.ItemValue} 的匹配只认物品、不认组件，
 * 元始魔力这类「六格同物品、靠组件区分」的配方六格会被抹成同一种水晶。
 * 自有包把 JEI 里看到的候选逐格送到服务端，组件原样保留。</p>
 */
@Mixin(value = ArcaneCraftingRecipeTransfer.class, remap = false)
public abstract class ArcaneCraftingRecipeTransferMixin {

    private static final String TRANSFER = "transferRecipe(Lcom/beiwu/thaumicenergistics_ce/menu/"
            + "MenuArcaneCraftingTerminal;Lnet/minecraft/world/item/crafting/RecipeHolder;"
            + "Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)"
            + "Lmezz/jei/api/recipe/transfer/IRecipeTransferError;";

    private static final String SEND_TO_SERVER = "Lnet/neoforged/neoforge/network/PacketDistributor;"
            + "sendToServer(Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;"
            + "[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V";

    private static final String HELPER_ERROR = "Lmezz/jei/api/recipe/transfer/IRecipeTransferHandlerHelper;";

    private static final int GRID_SIZE = 9;

    /** 从外层方法预捕获的上下文：调用点参数里只有模板，没有 recipe、display 与菜单。 */
    private MenuArcaneCraftingTerminal modern$menu;
    private RecipeHolder<?> modern$recipe;
    private IRecipeSlotsView modern$display;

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
    }

    /**
     * 上游准备发 AE2 的九宫填充包时改发自有包。其余网络包一律照原样透传，
     * 避免以后上游再加发包点时被无声吞掉。
     */
    @Redirect(
            method = TRANSFER,
            at = @At(value = "INVOKE", target = SEND_TO_SERVER, remap = false),
            remap = false)
    private void modern$sendGridFill(CustomPacketPayload payload, CustomPacketPayload[] extra) {
        if (payload instanceof FillCraftingGridFromRecipePacket && modern$menu != null) {
            PacketDistributor.sendToServer(
                    new ArcaneGridFillPayload(modern$menu.containerId, modern$cells(modern$recipe, modern$display)));
            return;
        }
        PacketDistributor.sendToServer(payload, extra);
    }

    /** 缺料格位在 JEI 里没有对应槽位时走这条出口。 */
    @Inject(
            method = TRANSFER,
            at = @At(
                    value = "INVOKE",
                    target = HELPER_ERROR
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

    /** 常规缺料出口。 */
    @Inject(
            method = TRANSFER,
            at = @At(
                    value = "INVOKE",
                    target = HELPER_ERROR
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
     * Ctrl 按下时照 AE2 的同名语义先填能填的九宫（缺的留空，不拦），
     * 再走上游的晶体槽补货；不按 Ctrl 则什么都不做，让上游照常返回错误。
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
            PacketDistributor.sendToServer(new ArcaneGridFillPayload(menu.containerId, modern$cells(recipe, display)));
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

    /**
     * 逐格收集 JEI 显示出来的候选：玩家在配方界面看到哪些，服务端就按这些去取料。
     *
     * <p>候选表而不是单个栈，是因为标签配方（{@code #vis_crystals}）里任何一个成员都合规；
     * 固定格（带 {@code crystal_aspect} 等组件）在 JEI 里只显示一个成员，候选自然只有一个，
     * 组件也就被钉死。显示项拿不到时退回 {@code cellsFor}，保持旧的兜底行为。</p>
     */
    private static List<List<ItemStack>> modern$cells(RecipeHolder<?> recipe, IRecipeSlotsView display) {
        List<IRecipeSlotView> views = display == null
                ? List.of()
                : display.getSlotViews(RecipeIngredientRole.INPUT);
        // 只兜底「JEI 少给了槽位」这一种情况：正常布局下 9 个输入槽一一对应，
        // 不会走到这里，也就不会被 cellsFor 那套按物品粗匹配的结果污染固定格。
        List<List<ItemStack>> fallback = ArcaneRecipeTypes.cellsFor(recipe);

        List<List<ItemStack>> cells = new ArrayList<>(GRID_SIZE);
        for (int cell = 0; cell < GRID_SIZE; cell++) {
            List<ItemStack> candidates = new ArrayList<>();
            if (cell < views.size()) {
                for (ItemStack shown : views.get(cell).getItemStacks().toList()) {
                    if (!shown.isEmpty()) {
                        candidates.add(shown.copyWithCount(1));
                    }
                }
            } else if (fallback != null && cell < fallback.size()) {
                for (ItemStack variant : fallback.get(cell)) {
                    if (!variant.isEmpty()) {
                        candidates.add(variant.copyWithCount(1));
                    }
                }
            }
            cells.add(candidates);
        }
        return cells;
    }
}
