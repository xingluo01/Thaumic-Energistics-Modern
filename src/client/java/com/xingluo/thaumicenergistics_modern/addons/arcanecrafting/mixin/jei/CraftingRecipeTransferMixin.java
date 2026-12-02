package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin.jei;

import appeng.core.localization.GuiText;
import appeng.menu.me.common.IClientRepo;
import appeng.util.CraftingRecipeUtil;
import com.beiwu.thaumicenergistics_ce.integration.jei.CraftingRecipeTransfer;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 原版工作台配方转进奥术合成终端时，上游直接发包让 AE2 从网络取料，完全不查有没有货。
 *
 * <p>这里在 JEI 的预检与发包前各补一次可用性检查：网络仓库与玩家背包都拿不到的格位拦下来并标黄；
 * 按住 Ctrl 时交给 AE2 的 {@code craftMissing} 语义——缺料转为网络下单，不再拦截。
 * 与 AE2 / JEI 集成的 {@code UseCraftingRecipeTransfer} 保持同一套修饰键。</p>
 */
@Mixin(value = CraftingRecipeTransfer.class, remap = false)
public abstract class CraftingRecipeTransferMixin {

    private static final String TRANSFER = "transferRecipe(Lcom/beiwu/thaumicenergistics_ce/menu/"
            + "MenuArcaneCraftingTerminal;Lnet/minecraft/world/item/crafting/RecipeHolder;"
            + "Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/world/entity/player/Player;ZZ)"
            + "Lmezz/jei/api/recipe/transfer/IRecipeTransferError;";

    private static final String PACKET_CTOR = "Lappeng/core/network/serverbound/"
            + "FillCraftingGridFromRecipePacket;<init>(Lnet/minecraft/resources/ResourceLocation;"
            + "Lnet/minecraft/core/NonNullList;Z)V";

    @Shadow @Final private IRecipeTransferHandlerHelper helper;

    /** Ctrl = AE2 的「缺料下单」，透传到发包第三个参数。 */
    @ModifyArg(
            method = TRANSFER,
            at = @At(value = "INVOKE", target = PACKET_CTOR, remap = false),
            index = 2,
            remap = false)
    private boolean modern$craftMissing(boolean value) {
        return value || Screen.hasControlDown();
    }

    /**
     * JEI 先以 {@code doTransfer=false} 取一次错误用于按钮提示，上游在这一阶段直接返回 null；
     * 缺料检查必须前移到方法头，预检才能拿到标黄与提示。点击阶段继续由发包处的检查负责。
     */
    @Inject(method = TRANSFER, at = @At("HEAD"), cancellable = true, remap = false)
    private void modern$warnMissingDuringCheck(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        if (doTransfer || Screen.hasControlDown()) {
            return;
        }
        IRecipeTransferError error = modern$missingError(menu, recipe, display, player);
        if (error != null) {
            cir.setReturnValue(error);
            cir.cancel();
        }
    }

    @Inject(
            method = TRANSFER,
            at = @At(value = "INVOKE", target = PACKET_CTOR, remap = false),
            cancellable = true,
            remap = false)
    private void modern$blockMissingIngredients(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer,
            CallbackInfoReturnable<IRecipeTransferError> cir) {
        if (Screen.hasControlDown()) {
            return;
        }
        IRecipeTransferError error = modern$missingError(menu, recipe, display, player);
        if (error != null) {
            cir.setReturnValue(error);
            cir.cancel();
        }
    }

    private IRecipeTransferError modern$missingError(
            MenuArcaneCraftingTerminal menu,
            RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView display,
            Player player) {
        if (!recipe.value().canCraftInDimensions(3, 3) || recipe.value().getIngredients().isEmpty()) {
            return null;
        }
        NonNullList<Ingredient> matrix = CraftingRecipeUtil.ensure3by3CraftingMatrix(recipe.value());
        IClientRepo repo = menu.getClientRepo();
        List<Integer> missing = new ArrayList<>();
        for (int i = 0; i < matrix.size(); i++) {
            Ingredient ingredient = matrix.get(i);
            if (ingredient.isEmpty() || modern$available(ingredient, repo, player)) {
                continue;
            }
            missing.add(i);
        }
        if (missing.isEmpty()) {
            return null;
        }

        // 缺料提示直接用 AE2 自己那套注册文本，不再维护本模组的重复文案。
        Component message = GuiText.CraftErrorMissingIngredient.text();
        List<IRecipeSlotView> inputs = display.getSlotViews(RecipeIngredientRole.INPUT);
        List<IRecipeSlotView> highlight = new ArrayList<>();
        for (int index : missing) {
            if (index < inputs.size()) {
                highlight.add(inputs.get(index));
            }
        }
        return highlight.isEmpty()
                ? helper.createUserErrorWithTooltip(message)
                : helper.createUserErrorForMissingSlots(message, highlight);
    }

    /** 网络仓库或背包里有任意一个匹配成员就算可供；不要求整组材料齐全。 */
    private static boolean modern$available(Ingredient ingredient, IClientRepo repo, Player player) {
        if (repo != null && !repo.getByIngredient(ingredient).isEmpty()) {
            return true;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (ingredient.test(player.getInventory().getItem(i))) {
                return true;
            }
        }
        return false;
    }
}
