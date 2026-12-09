package com.xingluo.thaumicenergistics_modern.integration.jei;

import appeng.menu.SlotSemantics;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;

/**
 * 把奥术工作台配方转进 ME 奥术编码终端的九格编码网格。
 * 只接奥术配方分类：原版工作台配方不在这里出现，编码终端也只认奥术合成。
 *
 * <p>照 AE2 样板编码终端的规矩：编码网格记的是"要编什么"，不是"现在有什么"。
 * 所以这里不查网络库存、也不查背包，每格交给服务端一张候选表，服务端取第一个落格；
 * 材料够不够是组装机执行时的事，和编码无关。
 *
 * <p>候选表由 {@link JeiTransferCells} 统一构建：先放玩家在 JEI 里看到的，再补
 * {@code ArcaneRecipeTypes.cellsFor} 声明的其余变体。此前这里直接取 {@code cellsFor} 的首个成员，
 * 玩家在 JEI 里换过的变体不会被采纳，与合成终端 Ctrl 路径的口径对不上。
 */
public class ArcaneEncodingRecipeTransfer
        implements IRecipeTransferInfo<MenuArcaneEncodingTerminal, RecipeHolder<?>>,
                IRecipeTransferHandler<MenuArcaneEncodingTerminal, RecipeHolder<?>> {

    private final IRecipeTransferHandlerHelper helper;

    /**
     * JEI 按<b>菜单实际类</b>索引处理器（注册时 {@code table.put(handler.getContainerClass(), ...)}，
     * 查找时 {@code table.get(menu.getClass(), ...)}），基类不会命中子类。编码终端拆成
     * 知识核心与标准两个具体菜单后，就必须一个具体类注册一个实例，写抽象基类等于没注册。
     */
    private final Class<? extends MenuArcaneEncodingTerminal> container;

    public ArcaneEncodingRecipeTransfer(
            IRecipeTransferHandlerHelper helper, Class<? extends MenuArcaneEncodingTerminal> container) {
        this.helper = helper;
        this.container = container;
    }

    @Override
    public Class<? extends MenuArcaneEncodingTerminal> getContainerClass() {
        return container;
    }

    @Override
    public Optional<MenuType<MenuArcaneEncodingTerminal>> getMenuType() {
        return Optional.empty();
    }

    @Override
    public RecipeType<RecipeHolder<?>> getRecipeType() {
        return ArcaneJeiRecipeType.arcane();
    }

    @Override
    public boolean canHandle(MenuArcaneEncodingTerminal menu, RecipeHolder<?> recipe) {
        return !JeiTransferCells.candidates(recipe, null, MenuArcaneEncodingTerminal.GRID_SIZE).stream()
                .allMatch(List::isEmpty);
    }

    @Override
    public List<Slot> getRecipeSlots(MenuArcaneEncodingTerminal menu, RecipeHolder<?> recipe) {
        List<Slot> grid = menu.getSlots(SlotSemantics.CRAFTING_GRID);
        return grid.size() == MenuArcaneEncodingTerminal.GRID_SIZE ? grid : List.of();
    }

    @Override
    public List<Slot> getInventorySlots(MenuArcaneEncodingTerminal menu, RecipeHolder<?> recipe) {
        return menu.getSlots(SlotSemantics.PLAYER_INVENTORY);
    }

    @Override
    @SuppressWarnings("removal")
    public @Nullable IRecipeTransferError transferRecipe(
            MenuArcaneEncodingTerminal menu,
            RecipeHolder<?> holder,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer) {
        List<List<ItemStack>> cells =
                JeiTransferCells.candidates(holder, display, MenuArcaneEncodingTerminal.GRID_SIZE);
        if (cells.stream().allMatch(List::isEmpty)) {
            return helper.createInternalError();
        }
        if (getRecipeSlots(menu, holder).size() != MenuArcaneEncodingTerminal.GRID_SIZE) {
            return helper.createInternalError();
        }

        if (!doTransfer) {
            return null;
        }
        JeiTransferSender.send(menu, cells);
        return null;
    }
}
