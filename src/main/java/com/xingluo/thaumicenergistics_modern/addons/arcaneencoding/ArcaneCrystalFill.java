package com.xingluo.thaumicenergistics_modern.addons.arcaneencoding;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcRegistry;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 奥术配方里「任意魔力水晶碎片」的补全。
 *
 * <p>Thaumaturge 的配方用不带 {@code crystal_aspect} 组件的 {@code essentia_crystal} 表示
 * 「哪种水晶都行」（游戏内显示为「未知魔力水晶碎片」），例如奥术石正中间那一格。
 * 这个占位物一旦原样编进样板，组装机会按「无组件的碎片」向网络要料——网络里只会存在
 * 带要素的碎片，合成计划于是永远卡在缺料。这里把它换成网络里第一块具体水晶，并把
 * 玩家自己放进格子的水晶排在那之前：手动换过的格子不会被重新填回网络首选。</p>
 *
 * <p>两个入口：编码前整理网格（{@link #resolveCells}），以及把网格写进样板前整理样板
 * （{@link #resolve}）——配方重新解析出来的网格又会退回占位物，必须按网格再补一次。</p>
 */
public final class ArcaneCrystalFill {

    private ArcaneCrystalFill() {}

    /** 无要素的魔力水晶碎片，也就是配方的「任意水晶」占位物。 */
    public static boolean isPlaceholder(ItemStack stack) {
        return !stack.isEmpty() && TcRegistry.isCrystal(stack) && TcRegistry.crystalAspect(stack) == null;
    }

    /** 带要素的具体水晶。 */
    public static boolean isResolved(ItemStack stack) {
        return !stack.isEmpty() && TcRegistry.crystalAspect(stack) != null;
    }

    /**
     * 网络里第一块具体水晶，按要素 tag 排序取第一个（与 Thaumaturge 自己给要素排序的口径一致）。
     * 网络里一块水晶都没有时返回 {@code null}，占位物保持原样，由玩家手动换。
     */
    public static @Nullable ItemStack firstInNetwork(@Nullable MEStorage storage) {
        if (storage == null) {
            return null;
        }
        Holder<IAspect> first = null;
        String firstTag = null;
        for (AEKey key : storage.getAvailableStacks().keySet()) {
            if (!(key instanceof AEItemKey itemKey)) {
                continue;
            }
            Holder<IAspect> aspect = TcRegistry.crystalAspect(itemKey.getReadOnlyStack());
            if (aspect == null) {
                continue;
            }
            String tag = aspect.value().tag();
            if (firstTag == null || tag.compareTo(firstTag) < 0) {
                first = aspect;
                firstTag = tag;
            }
        }
        return first == null ? null : TcRegistry.crystalStack(first, 1);
    }

    /**
     * 整理编码网格：占位水晶换成具体水晶。优先用网格里已有的具体水晶（玩家手放的那一块），
     * 没有再取网络里第一块。没有占位物时原样返回，不做任何复制。
     */
    public static List<ItemStack> resolveCells(List<ItemStack> cells, @Nullable MEStorage storage) {
        int[] pending = placeholderCells(cells);
        if (pending.length == 0) {
            return cells;
        }
        boolean[] used = new boolean[cells.size()];
        ItemStack networkCrystal = firstInNetwork(storage);
        List<ItemStack> resolved = new ArrayList<>(cells);
        for (int cell : pending) {
            int manual = manualIndex(cells, used);
            ItemStack chosen = manual >= 0 ? cells.get(manual) : networkCrystal;
            if (chosen == null) {
                continue;
            }
            if (manual >= 0) {
                used[manual] = true;
            }
            resolved.set(cell, chosen.copyWithCount(Math.max(1, cells.get(cell).getCount())));
        }
        return resolved;
    }

    /**
     * 整理解析出来的样板：配方给的网格同样是占位水晶，按编码网格与网络把它换成具体水晶。
     * 同一格优先采用玩家放进编码网格的那一块，其次用网格里别处的具体水晶
     * （样板可能被镜像或偏移摆放，格号对不上），最后才用网络首选。
     */
    public static ThEArcanePattern resolve(
            ThEArcanePattern pattern, List<ItemStack> cells, @Nullable MEStorage storage) {
        List<ItemStack> grid = pattern.grid();
        int[] pending = placeholderCells(grid);
        if (pending.length == 0) {
            return pattern;
        }
        boolean[] used = new boolean[cells.size()];
        ItemStack networkCrystal = firstInNetwork(storage);
        List<ItemStack> resolved = new ArrayList<>(grid);
        for (int cell : pending) {
            int manual = sameCellManual(cells, used, cell);
            if (manual < 0) {
                manual = manualIndex(cells, used);
            }
            ItemStack chosen = manual >= 0 ? cells.get(manual) : networkCrystal;
            if (chosen == null) {
                continue;
            }
            if (manual >= 0) {
                used[manual] = true;
            }
            resolved.set(cell, chosen.copyWithCount(Math.max(1, grid.get(cell).getCount())));
        }
        if (resolved.equals(grid)) {
            return pattern;
        }
        return new ThEArcanePattern(
                pattern.result(),
                resolved,
                pattern.ingredients(),
                pattern.gridWidth(),
                pattern.gridHeight(),
                pattern.crystals(),
                pattern.baseVis(),
                pattern.research(),
                pattern.researchStage(),
                pattern.cellTags(),
                pattern.substitution());
    }

    /** 占位水晶的格号，按网格顺序。 */
    private static int[] placeholderCells(List<ItemStack> cells) {
        List<Integer> pending = new ArrayList<>();
        for (int cell = 0; cell < cells.size(); cell++) {
            if (isPlaceholder(cells.get(cell))) {
                pending.add(cell);
            }
        }
        int[] result = new int[pending.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = pending.get(i);
        }
        return result;
    }

    /** 指定格号上还没被占用的具体水晶，没有就是 -1。 */
    private static int sameCellManual(List<ItemStack> cells, boolean[] used, int cell) {
        if (cell >= 0 && cell < cells.size() && !used[cell] && isResolved(cells.get(cell))) {
            return cell;
        }
        return -1;
    }

    /** 网格里第一块还没被占用的具体水晶，没有就是 -1。 */
    private static int manualIndex(List<ItemStack> cells, boolean[] used) {
        for (int cell = 0; cell < cells.size(); cell++) {
            if (!used[cell] && isResolved(cells.get(cell))) {
                return cell;
            }
        }
        return -1;
    }
}
