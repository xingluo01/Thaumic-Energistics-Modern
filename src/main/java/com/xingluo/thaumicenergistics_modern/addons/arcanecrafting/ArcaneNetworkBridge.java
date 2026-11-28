package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import com.beiwu.thaumicenergistics_ce.menu.MenuArcaneCraftingTerminal;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.EssentiaCrystals;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * 网络晶体快照与扣取的唯一口径：成本事件、可用性判断和实际扣取共用同一套滤波与钳制。
 * 网络库存是 long，落到 ItemStack / AspectList 前必须钳制到 int，否则创造元件会变负数。
 */
public final class ArcaneNetworkBridge {

    private static final int CRYSTAL_SLOTS = 6;
    private static final double MIN_POWER = 0.9;

    private ArcaneNetworkBridge() {}

    /** 网络有电才允许把库存算进可供清单，避免成本与扣费口径不一致。 */
    public static boolean energized(@Nullable IEnergySource energy) {
        return energy != null
                && energy.extractAEPower(1, Actionable.SIMULATE, PowerMultiplier.CONFIG) >= MIN_POWER;
    }

    /** 从网络抽走至多 {@code amount} 个；没电、没网、没货返回 0，扣成功才计费。 */
    public static long withdraw(
            @Nullable MEStorage storage,
            @Nullable IEnergySource energy,
            @Nullable IActionSource action,
            AEItemKey key,
            long amount) {
        if (storage == null || action == null || amount <= 0 || !energized(energy)) {
            return 0;
        }
        long got = storage.extract(key, amount, Actionable.MODULATE, action);
        if (got > 0) {
            energy.extractAEPower(1, Actionable.MODULATE, PowerMultiplier.CONFIG);
        }
        return got;
    }

    /** 把取出来却无处安放的东西退回网络。 */
    public static void giveBack(
            @Nullable MEStorage storage,
            @Nullable IEnergySource energy,
            @Nullable IActionSource action,
            AEItemKey key,
            long amount) {
        if (storage == null || action == null || amount <= 0) {
            return;
        }
        if (energy == null) {
            storage.insert(key, amount, Actionable.MODULATE, action);
        } else {
            StorageHelper.poweredInsert(energy, storage, key, amount, action);
        }
    }

    /** 某一要素在网络里的可用碎片数；long 直接转 int 在超过 21 亿时会变负。 */
    public static int available(
            @Nullable MEStorage storage,
            @Nullable IEnergySource energy,
            @Nullable IActionSource action,
            Holder<IAspect> aspect) {
        if (storage == null || action == null || !energized(energy)) {
            return 0;
        }
        AEItemKey key = AEItemKey.of(EssentiaCrystals.create(aspect, 1));
        if (key == null) {
            return 0;
        }
        long count = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, action);
        return clampToInt(count);
    }

    /**
     * 成本计算用的六种元始晶体快照。只参与成本判断，不进晶体槽；
     * 实际扣取由 TerminalArcaneCraftingStore 完成，避免同一批晶体被算两次。
     */
    public static AspectList networkCrystals(
            @Nullable MEStorage storage,
            @Nullable IEnergySource energy,
            @Nullable IActionSource action,
            @Nullable Player player) {
        if (storage == null || action == null || player == null || player.level() == null || !energized(energy)) {
            return AspectList.EMPTY;
        }
        var registry = player.level().registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
        List<ItemStack> found = new ArrayList<>(CRYSTAL_SLOTS);
        for (int i = 0; i < CRYSTAL_SLOTS; i++) {
            Holder<IAspect> aspect = registry.getHolder(MenuArcaneCraftingTerminal.aspectOf(i)).orElse(null);
            if (aspect == null) {
                continue;
            }
            AEItemKey key = AEItemKey.of(EssentiaCrystals.create(aspect, 1));
            if (key == null) {
                continue;
            }
            long count = storage.extract(key, Long.MAX_VALUE, Actionable.SIMULATE, action);
            if (count > 0) {
                found.add(EssentiaCrystals.create(aspect, clampToInt(count)));
            }
        }
        return merge(found, List.of());
    }

    /** 本地晶体槽与网络快照按要素求和；先走 long 再一次性钳制，规避 AspectList.add 的 int 溢出。 */
    public static AspectList merge(List<ItemStack> local, List<ItemStack> network) {
        Map<Holder<IAspect>, Long> totals = new LinkedHashMap<>();
        for (List<ItemStack> source : List.of(local, network)) {
            for (ItemStack stack : source) {
                if (stack.isEmpty()) {
                    continue;
                }
                Holder<IAspect> aspect = EssentiaCrystals.aspectOf(stack);
                if (aspect != null) {
                    totals.merge(aspect, (long) stack.getCount(), Long::sum);
                }
            }
        }
        AspectList result = AspectList.EMPTY;
        for (var entry : totals.entrySet()) {
            int amount = clampToInt(entry.getValue());
            if (amount > 0) {
                result = result.add(entry.getKey(), amount);
            }
        }
        return result;
    }

    /** 两份 AspectList 的 long 求和版本，供 buildInput 在网络有货时替换晶体清单。 */
    public static AspectList merge(AspectList local, AspectList network) {
        Map<Holder<IAspect>, Long> totals = new LinkedHashMap<>();
        for (var entry : local.entries()) {
            totals.merge(entry.aspect(), (long) entry.amount(), Long::sum);
        }
        for (var entry : network.entries()) {
            totals.merge(entry.aspect(), (long) entry.amount(), Long::sum);
        }
        AspectList result = AspectList.EMPTY;
        for (var entry : totals.entrySet()) {
            int amount = clampToInt(entry.getValue());
            if (amount > 0) {
                result = result.add(entry.getKey(), amount);
            }
        }
        return result;
    }

    public static int clampToInt(long value) {
        if (value <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, value);
    }
}
