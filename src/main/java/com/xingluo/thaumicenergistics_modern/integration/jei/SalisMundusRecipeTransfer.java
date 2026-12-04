package com.xingluo.thaumicenergistics_modern.integration.jei;

import appeng.api.stacks.AEItemKey;
import appeng.menu.SlotSemantics;
import appeng.menu.me.common.GridInventoryEntry;
import appeng.menu.me.common.IClientRepo;
import com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcRegistry;
import com.beiwu.thaumicenergistics_ce.menu.MenuEssentiaTerminalBase;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.recipe.SalisMundusRecipe;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.menu.MenuArcaneEncodingTerminal;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.network.ArcaneEncodingFillPayload;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.network.ArcaneGridFillPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * 世界盐（{@code thaumaturge:salis_mundus}）的配方转移。
 *
 * <p>这是条特殊合成配方：没有配料表，只在 {@code matches} 里检查「燧石 + 碗 + 红石粉 +
 * 三块<b>互不相同</b>的魔力水晶碎片」。JEI 靠 Thaumaturge 自己的合成分类扩展显示出六个输入槽，
 * 但普通转移走的是配料表，取不到任何东西，所以两个终端的加号都点不动。</p>
 *
 * <p>兼容策略：不看配料表，直接按这六个槽摆。前三格照 JEI 显示的物品取；
 * 后三格的水晶在客户端按「网络存量 + 背包携带」挑<b>三种不同要素</b>——
 * 三块同要素的碎片是合不出世界盐的，这一步必须由看得见全局的一侧决定。
 * 挑不够三种就整次拒绝，并把三个水晶槽标红。</p>
 */
final class SalisMundusRecipeTransfer
        implements IRecipeTransferInfo<MenuEssentiaTerminalBase, RecipeHolder<CraftingRecipe>>,
                IRecipeTransferHandler<MenuEssentiaTerminalBase, RecipeHolder<CraftingRecipe>> {

    private static final int GRID_SIZE = 9;

    /** 世界盐要三块要素互不相同的碎片，数量写死在配方里（{@code SalisMundusRecipe#matches}）。 */
    private static final int CRYSTALS = 3;

    private final IRecipeTransferHandlerHelper helper;

    /** JEI 按容器类索引处理器：两个终端各注册一个实例，这里存的就是对应的那个类。 */
    private final Class<? extends MenuEssentiaTerminalBase> container;

    SalisMundusRecipeTransfer(
            IRecipeTransferHandlerHelper helper, Class<? extends MenuEssentiaTerminalBase> container) {
        this.helper = helper;
        this.container = container;
    }

    // ---- IRecipeTransferInfo -------------------------------------------

    @Override
    public Class<? extends MenuEssentiaTerminalBase> getContainerClass() {
        return container;
    }

    @Override
    public Optional<MenuType<MenuEssentiaTerminalBase>> getMenuType() {
        return Optional.empty();
    }

    @Override
    public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    public boolean canHandle(MenuEssentiaTerminalBase menu, RecipeHolder<CraftingRecipe> recipe) {
        return recipe.value() instanceof SalisMundusRecipe;
    }

    @Override
    public List<Slot> getRecipeSlots(
            MenuEssentiaTerminalBase menu, RecipeHolder<CraftingRecipe> recipe) {
        List<Slot> grid = menu.getSlots(SlotSemantics.CRAFTING_GRID);
        return grid.size() == GRID_SIZE ? grid : List.of();
    }

    @Override
    public List<Slot> getInventorySlots(
            MenuEssentiaTerminalBase menu, RecipeHolder<CraftingRecipe> recipe) {
        return menu.getSlots(SlotSemantics.PLAYER_INVENTORY);
    }

    // ---- IRecipeTransferHandler ----------------------------------------

    @Override
    public @Nullable IRecipeTransferError transferRecipe(
            MenuEssentiaTerminalBase menu,
            RecipeHolder<CraftingRecipe> recipe,
            IRecipeSlotsView display,
            Player player,
            boolean maxTransfer,
            boolean doTransfer) {
        if (getRecipeSlots(menu, recipe).isEmpty()) {
            return helper.createInternalError();
        }
        List<IRecipeSlotView> inputs = display.getSlotViews(RecipeIngredientRole.INPUT);
        List<IRecipeSlotView> crystalViews = inputs.stream().filter(SalisMundusRecipeTransfer::isCrystalSlot).toList();

        List<List<ItemStack>> cells = new ArrayList<>(GRID_SIZE);
        for (int cell = 0; cell < GRID_SIZE; cell++) {
            cells.add(List.of());
        }
        int cell = 0;
        for (IRecipeSlotView view : inputs) {
            if (isCrystalSlot(view)) {
                continue;
            }
            if (cell >= GRID_SIZE) {
                break;
            }
            cells.set(cell++, shownItems(view));
        }
        List<ItemStack> crystals = pickCrystals(menu, player, inputs);
        if (crystals.size() < CRYSTALS) {
            // 凑不出三种要素就整次拒绝：半填的九宫格看着像「终端合不了」，不像「缺料」。
            Component message = Component.translatable("gui.thaumicenergistics_modern.salis_mundus.crystals");
            return crystalViews.isEmpty()
                    ? helper.createUserErrorWithTooltip(message)
                    : helper.createUserErrorForMissingSlots(message, crystalViews);
        }
        for (int i = 0; i < CRYSTALS && cell < GRID_SIZE; i++) {
            cells.set(cell++, List.of(crystals.get(i)));
        }

        if (doTransfer) {
            if (menu instanceof MenuArcaneEncodingTerminal encoding) {
                // 编码终端是模板格：送每格的首选，服务端只写格不扣料。
                PacketDistributor.sendToServer(
                        new ArcaneEncodingFillPayload(encoding.containerId, firstOfEach(cells)));
            } else {
                PacketDistributor.sendToServer(new ArcaneGridFillPayload(menu.containerId, cells));
            }
        }
        return null;
    }

    /** JEI 里这一槽显示的全是魔力水晶碎片。 */
    private static boolean isCrystalSlot(IRecipeSlotView view) {
        List<ItemStack> shown = shownItems(view);
        return !shown.isEmpty() && shown.stream().allMatch(TcRegistry::isCrystal);
    }

    private static List<ItemStack> shownItems(IRecipeSlotView view) {
        List<ItemStack> items = new ArrayList<>();
        view.getItemStacks().toList().forEach(stack -> {
            if (!stack.isEmpty()) {
                items.add(stack.copyWithCount(1));
            }
        });
        return items;
    }

    private static List<ItemStack> firstOfEach(List<List<ItemStack>> cells) {
        List<ItemStack> flat = new ArrayList<>(cells.size());
        for (List<ItemStack> candidates : cells) {
            flat.add(candidates.isEmpty() ? ItemStack.EMPTY : candidates.getFirst().copyWithCount(1));
        }
        return flat;
    }

    /**
     * 三块要素互不相同的水晶：先网络（按存量降序），再背包，最后才用 JEI 展示里出现过的那些
     * （展示用的是「已发现要素」，不代表拿得出来）。
     */
    private static List<ItemStack> pickCrystals(
            MenuEssentiaTerminalBase menu, Player player, List<IRecipeSlotView> inputs) {
        Map<ResourceKey<IAspect>, Candidate> byAspect = new LinkedHashMap<>();
        IClientRepo repo = menu.getClientRepo();
        if (repo != null) {
            for (GridInventoryEntry entry : repo.getAllEntries()) {
                if (entry.getWhat() instanceof AEItemKey key) {
                    consider(byAspect, key.getReadOnlyStack(), entry.getStoredAmount());
                }
            }
        }
        for (ItemStack carried : player.getInventory().items) {
            consider(byAspect, carried, carried.getCount());
        }
        for (IRecipeSlotView view : inputs) {
            for (ItemStack shown : shownItems(view)) {
                consider(byAspect, shown, 1L);
            }
        }
        if (byAspect.size() < CRYSTALS) {
            return List.of();
        }
        return byAspect.values().stream()
                .sorted(Comparator.comparingLong(Candidate::supply)
                        .reversed()
                        .thenComparing(candidate -> candidate.stack().getHoverName().getString()))
                .limit(CRYSTALS)
                .map(candidate -> candidate.stack().copyWithCount(1))
                .toList();
    }

    private static void consider(
            Map<ResourceKey<IAspect>, Candidate> byAspect, ItemStack stack, long supply) {
        if (stack.isEmpty() || !TcRegistry.isCrystal(stack)) {
            return;
        }
        var aspect = TcRegistry.crystalAspect(stack);
        if (aspect == null) {
            return;
        }
        ResourceKey<IAspect> key = aspect.unwrapKey().orElse(null);
        if (key == null) {
            return;
        }
        Candidate known = byAspect.get(key);
        if (known == null || known.supply() < supply) {
            byAspect.put(key, new Candidate(stack.copyWithCount(1), supply));
        }
    }

    private record Candidate(ItemStack stack, long supply) {}
}
