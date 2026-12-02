package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.jei;

import appeng.core.network.serverbound.FillCraftingGridFromRecipePacket;
import com.beiwu.thaumicenergistics_ce.integration.jei.ArcaneCraftingRecipeTransfer;
import com.beiwu.thaumicenergistics_ce.integration.jei.ArcaneRecipeTypes;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import java.util.List;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 奥术配方的转移本来就会把缺料拦下来。AE2 的规矩是按住 Ctrl 时把缺料交给网络自动下单，
 * 这里在两处报错出口放行，并把发包里的 craftMissing 打开；不按 Ctrl 时行为保持上游原样。
 *
 * <p>模板不用捕获上游局部变量：按同一份 {@code ArcaneRecipeTypes.cellsFor} 重算即可，
 * 避免缺 LVT 时 local capture 失败。上游该方法本身也只改前 9 格，语义一致。</p>
 */
@Mixin(value = ArcaneCraftingRecipeTransfer.class, remap = false)
public abstract class ArcaneCraftingRecipeTransferMixin {

    private static final String TRANSFER = "transferRecipe(Lcom/beiwu/thaumicenergistics_ce/menu/"
            + "MenuArcaneCraftingTerminal;Lnet/minecraft/world/item/crafting/RecipeHolder;"
            + "Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)"
            + "Lmezz/jei/api/recipe/transfer/IRecipeTransferError;";

    private static final String PACKET_CTOR = "Lappeng/core/network/serverbound/"
            + "FillCraftingGridFromRecipePacket;<init>(Lnet/minecraft/resources/ResourceLocation;"
            + "Lnet/minecraft/core/NonNullList;Z)V";

    private static final String HELPER_ERROR = "Lmezz/jei/api/recipe/transfer/IRecipeTransferHandlerHelper;";

    private static final int GRID_SIZE = 9;

    @ModifyArg(
            method = TRANSFER,
            at = @At(value = "INVOKE", target = PACKET_CTOR, remap = false),
            index = 2,
            remap = false)
    private boolean modern$craftMissing(boolean value) {
        return value || Screen.hasControlDown();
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
        modern$allowWhenCtrl(menu, recipe, maxTransfer, doTransfer, cir);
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
        modern$allowWhenCtrl(menu, recipe, maxTransfer, doTransfer, cir);
    }

    /**
     * Ctrl 按下时按 AE2 的同名语义发一次带 craftMissing 的填充包，后续水晶填充与
     * 上游成功路径一致；不按 Ctrl 则什么都不做，让上游照常返回错误。
     */
    private static void modern$allowWhenCtrl(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<?> recipe,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        if (!Screen.hasControlDown()) {
            return;
        }
        if (doTransfer) {
            PacketDistributor.sendToServer(
                    new FillCraftingGridFromRecipePacket(null, modern$templates(recipe), true));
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

    /** 与上游成功路径共用同一份格位解析：每格取配方的第一个可行成员。 */
    private static NonNullList<ItemStack> modern$templates(RecipeHolder<?> recipe) {
        NonNullList<ItemStack> templates = NonNullList.withSize(GRID_SIZE, ItemStack.EMPTY);
        List<List<ItemStack>> cells = ArcaneRecipeTypes.cellsFor(recipe);
        if (cells == null) {
            return templates;
        }
        for (int cell = 0; cell < GRID_SIZE && cell < cells.size(); cell++) {
            for (ItemStack variant : cells.get(cell)) {
                if (!variant.isEmpty()) {
                    templates.set(cell, variant.copyWithCount(1));
                    break;
                }
            }
        }
        return templates;
    }
}
