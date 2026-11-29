package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.menu.slot.ArcaneCraftingResultSlot;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.TerminalArcaneCraftingInput;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneCraftingTransaction;
import com.leclowndu93150.thaumaturge.api.recipe.ArcaneWorkbenchContext;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneInputAccess;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneNetworkBridge;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ArcaneNetworkContext;
import com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.ModernArcaneCraftAccess;
import com.xingluo.thaumicenergistics_modern.mixin.MEStorageMenuAccessor;
import java.util.Arrays;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 结果槽接线：把 ME 存储上下文交给仓库；让成本事件看到网络晶体；
 * 原版回落用 3x3 快照缓存配方，避免每次点击重复查表。
 *
 * <p>网络三要素取自 {@code ownerMenu}：TECE 2.7.6 的结果槽只有
 * {@code serverPlayer} / {@code part} / {@code ownerMenu} / {@code lastFailure} 四个字段，
 * 并没有缓存 storage / energy / action，只能经菜单往下取。</p>
 */
@Mixin(value = ArcaneCraftingResultSlot.class, remap = false)
public abstract class ArcaneCraftingResultSlotMixin implements ModernArcaneCraftAccess {

    /**
     * 1.21.1_dev 的输入类多了 {@code networkCrystals} 参数（9 参构造器），{@code buildInput}
     * 已经把网络快照合并过一次。再走本类的补合并会让网络晶体算两遍，成本事件据此把
     * 法杖份额搬成晶体需求，实际扣取却不够，表现为「预览有产物、点击报无匹配」。
     * 上线版最多 8 参，仍由本类负责合并。
     */
    @Unique
    private static final boolean MODERN_INPUT_HAS_NETWORK =
            Arrays.stream(TerminalArcaneCraftingInput.class.getDeclaredConstructors())
                    .anyMatch(constructor -> constructor.getParameterCount() >= 9);

    @Unique private @Nullable RecipeHolder<CraftingRecipe> modern$vanillaRecipe;
    @Unique private @Nullable CraftingInput modern$vanillaSnapshot;
    @Unique private int modern$vanillaWidth;
    @Unique private int modern$vanillaHeight;

    @Accessor("ownerMenu")
    abstract MenuArcaneCraftingTerminal modern$ownerMenu();

    @Accessor("serverPlayer")
    abstract ServerPlayer modern$serverPlayer();

    @Shadow
    private TerminalArcaneCraftingInput buildInput() {
        throw new AssertionError("mixin shadow");
    }

    @Shadow
    private ArcaneWorkbenchContext workbenchContext() {
        throw new AssertionError("mixin shadow");
    }

    @Unique private MEStorage modern$storage() {
        return ((MEStorageMenuAccessor) modern$ownerMenu()).modern$storage();
    }

    @Unique private IEnergySource modern$energySrc() {
        return ((MEStorageMenuAccessor) modern$ownerMenu()).modern$energySource();
    }

    @Unique private IActionSource modern$actionSrc() {
        return modern$ownerMenu().getActionSource();
    }

    /**
     * 当前网格匹配到的配方 id，供切换支付模式后重新同步水晶使用。
     * 返回 null 表示网格为空或没有匹配配方。
     */
    @Override
    public @Nullable String modern$currentRecipeId() {
        TerminalArcaneCraftingInput input = buildInput();
        if (input == null || input.isEmpty()) {
            return null;
        }
        var inspection = ArcaneCraftingTransaction.inspect(
                workbenchContext(), modern$serverPlayer(), input);
        if (inspection == null || !inspection.successful()) {
            return null;
        }
        return inspection.recipeId().location().toString();
    }

    /** doClick 的每个返回点都配对出栈，避免 ThreadLocal 跨 tick 泄漏。 */
    @Inject(method = "doClick", at = @At("HEAD"), remap = false)
    private void modern$pushNetwork(CallbackInfo ci) {
        ArcaneNetworkContext.push(modern$storage(), modern$energySrc(), modern$actionSrc());
    }

    @Inject(method = "doClick", at = @At("RETURN"), remap = false)
    private void modern$popNetwork(CallbackInfo ci) {
        ArcaneNetworkContext.pop();
    }

    /**
     * JEI 转移的目标量剔除「法杖已覆盖」的要素：法杖优先且魔力足够时，这些槽位不需要水晶，
     * 需求量按 0 传出，填充与退回两边都据此处理。
     */
    @Inject(method = "crystalsForTransfer", at = @At("RETURN"), cancellable = true, remap = false)
    private void modern$dropWandCoveredCrystals(String recipeId, CallbackInfoReturnable<AspectList> cir) {
        AspectList required = cir.getReturnValue();
        MenuArcaneCraftingTerminal menu = modern$ownerMenu();
        if (required == null || required.isEmpty() || menu == null || menu.crystalFirst) {
            return;
        }
        TerminalArcaneCraftingInput input = buildInput();
        if (input == null || input.isEmpty()) {
            return;
        }
        var preview = ArcaneCraftingTransaction.preview(workbenchContext(), modern$serverPlayer(), input);
        if (preview == null || !preview.successful()) {
            return;
        }
        var cost = preview.cost();
        if (cost == null || !cost.paidFromWand() || cost.wandCentivis().isEmpty()) {
            return;
        }
        AspectList trimmed = AspectList.EMPTY;
        boolean changed = false;
        for (var entry : required.entries()) {
            var key = entry.aspect().unwrapKey().orElse(null);
            if (key != null && cost.wandCentivis().containsKey(key)) {
                changed = true;
                continue;
            }
            trimmed = trimmed.add(entry.aspect(), entry.amount());
        }
        if (changed) {
            cir.setReturnValue(trimmed);
        }
    }

    /** 成本事件把网络库存当可供清单；实际扣取仍由 store 负责，不会重复计费。 */
    @Inject(method = "buildInput", at = @At("RETURN"), cancellable = true, remap = false)
    private void modern$withNetworkCrystals(CallbackInfoReturnable<TerminalArcaneCraftingInput> cir) {
        if (MODERN_INPUT_HAS_NETWORK) {
            return;
        }
        TerminalArcaneCraftingInput input = cir.getReturnValue();
        if (input == null) {
            return;
        }
        AspectList network = ArcaneNetworkBridge.networkCrystals(
                modern$storage(), modern$energySrc(), modern$actionSrc(), modern$serverPlayer());
        if (network.isEmpty()) {
            return;
        }
        AspectList merged = ArcaneNetworkBridge.merge(input.availableCrystals(), network);
        // TerminalArcaneCraftingInput 是 final 且静态类型不实现该接口，
        // javac 会判定 inconvertible；经 Object 中转后由 Mixin 注入的实现来满足。
        ((ArcaneInputAccess) (Object) input).modern$setCrystals(merged);
    }

    /**
     * 原版回落只在 NO_RECIPE 时发生；这里缓存的是「点下去那一刻」的网格快照。
     * CraftingInput.of 不复制列表，直接缓存活网格会在扣料后失配，所以先逐格 copy。
     *
     * <p>宽高必须取 {@code live} 自己的：上游 {@code vanillaOutput} 用 {@code CraftingInput.of(3,3,...)}
     * 构造后，{@code ofPositioned} 会按非空物品的包围盒裁掉空行空列，传到这里的最多是 3x3，
     * 常见 3x2 / 2x3 / 1x1。写成常量 3x3 时 {@code of(3,3,6 个元素)} 会在 {@code items.get(6)} 越界，
     * 异常经 {@code broadcastChanges} 冒到容器点击处理，整个点击包被丢弃（连背包槽都点不动）。</p>
     *
     * <p>查表直接走 {@code RecipeManager}：父类 {@code CraftingTermSlot#findRecipe} 是
     * {@code protected} 且声明在超类上，{@code @Shadow} 与 {@code @Invoker} 都可能取不到；
     * 而它唯一的额外分支是「菜单是 {@code CraftingTermMenu} 时用当前配方」，
     * 本槽的 ownerMenu 恒为 {@code MenuArcaneCraftingTerminal}，不会走到那一支。</p>
     */
    @Redirect(
            method = "vanillaOutput",
            require = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/beiwu/thaumicenergistics_ce/menu/slot/ArcaneCraftingResultSlot;"
                            + "findRecipe(Lnet/minecraft/world/item/crafting/CraftingInput;"
                            + "Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/item/crafting/RecipeHolder;",
                    remap = true))
    private @Nullable RecipeHolder<CraftingRecipe> modern$cachedVanillaRecipe(
            ArcaneCraftingResultSlot slot, CraftingInput live, Level level) {
        int width = live.width();
        int height = live.height();
        List<ItemStack> cells = live.items();
        // 空网格走 CraftingInput.EMPTY（宽高 0、列表空）；尺寸与元素数不符时同样不能重建。
        if (width <= 0 || height <= 0 || cells.isEmpty() || width * height != cells.size()) {
            modern$vanillaRecipe = null;
            modern$vanillaSnapshot = null;
            return null;
        }
        if (modern$vanillaRecipe != null
                && modern$vanillaSnapshot != null
                && width == modern$vanillaWidth
                && height == modern$vanillaHeight
                && modern$sameCells(modern$vanillaSnapshot, live)) {
            return modern$vanillaRecipe;
        }
        List<ItemStack> snapshot = cells.stream().map(ItemStack::copy).toList();
        CraftingInput frozen = CraftingInput.of(width, height, snapshot);
        modern$vanillaRecipe = level.getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, frozen, level)
                .orElse(null);
        modern$vanillaSnapshot = frozen;
        modern$vanillaWidth = width;
        modern$vanillaHeight = height;
        return modern$vanillaRecipe;
    }

    private boolean modern$sameCells(CraftingInput frozen, CraftingInput live) {
        List<ItemStack> expected = frozen.items();
        List<ItemStack> actual = live.items();
        if (expected.size() != actual.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            if (!ItemStack.matches(expected.get(i), actual.get(i))) {
                return false;
            }
        }
        return true;
    }
}
