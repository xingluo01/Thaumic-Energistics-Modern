package com.xingluo.thaumicenergistics_modern.addons.extendedassembler;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.MEStorage;
import appeng.util.inv.AppEngInternalInventory;
import com.beiwu.thaumicenergistics_ce.part.PartVisInterface;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.transaction.Transaction;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKeyType;
import java.util.Arrays;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * 拓展奥术装配室的法杖钱包：容量判定、两条 Vis 来源、刻度换算与逐要素结算。
 *
 * <p>两条来源是并列的，不是主辅：魔力访问卡加上绑定的 Vis 接口是一路，网络里的灵气存储
 * （{@link VisKey}）是另一路，后者与卡无关。钱包只认宿主给的最小面（{@link Host}），
 * 不碰页状态、不碰 tick 编排——那些留在方块实体里。
 *
 * <p>刻度有两套，不能混：网络条目 1 Vis = {@link VisKeyType#STORAGE_UNITS_PER_VIS} 个存储单位，
 * 法杖与 Vis 接口 1 Vis = {@link ExtendedAssemblerVis#CENTIVIS_PER_VIS} centivis。所有跨刻度的
 * 换算都收在本类，宿主只按 centivis 说话。
 */
final class ExtendedAssemblerVisWallet {

    /** 钱包需要宿主提供的最小面。方块实体实现它，钱包不反向写宿主的页状态。 */
    interface Host {

        AppEngInternalInventory wandInv();

        @Nullable Level level();

        boolean hasVisCard();

        /** 升级栏里那张魔力访问卡；没有卡时返回空栈。 */
        ItemStack visCard();

        @Nullable MEStorage networkStorage();

        /** 读卡这一侧所在的网络：卡的频率只在这张网里找接口，与 AE2 的 P2P 同口径。 */
        @Nullable IGrid grid();

        IActionSource actionSource();

        /** 法杖内容改完后落盘。 */
        void wandChanged();
    }

    /** 空闲涓流给每个要素的额度：1 Vis，与奥术合成终端每 tick 的涓流同量级。 */
    private static final int TRICKLE_CENTIVIS = ExtendedAssemblerVis.CENTIVIS_PER_VIS;

    private final Host host;

    ExtendedAssemblerVisWallet(Host host) {
        this.host = host;
    }

    /**
     * 法杖是否装得下这些费用：只看容量，不看网络里有没有 Vis、也不看魔力访问卡。
     *
     * <p>容量不够时这单永远付不出来，收单时就该拒绝；至于 Vis 够不够，留给运行中按需补。
     */
    boolean canHold(int[] costs) {
        ItemStack wand = host.wandInv().getStackInSlot(0);
        if (wand.isEmpty() || !(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        int max = WandVisHelper.getMaxVis(wand);
        for (int cost : costs) {
            if (cost > max) {
                return false;
            }
        }
        return true;
    }

    /**
     * 周期充能：只在法杖没满、且卡绑到了可用的输出端接口时补。
     *
     * <p>常态这条路径<b>只走魔力中继接口</b>，不碰网络灵气：网络只在这一单结算、法杖差额
     * 补不上时才动用。没插卡或卡没绑好时，法杖用一点少一点，等结算再一次性补差额。</p>
     */
    void chargePeriodically() {
        if (!hasInterface()) {
            return;
        }
        ItemStack wand = host.wandInv().getStackInSlot(0);
        if (!(wand.getItem() instanceof ItemWand)) {
            return;
        }
        int[] trickle = new int[ExtendedAssemblerVis.PRIMAL_COUNT];
        // 不是一次把整根杖灌满：每要素每秒 1 Vis。
        Arrays.fill(trickle, TRICKLE_CENTIVIS);
        ItemStack charged = drainFromInterface(wand, trickle);
        if (charged != null) {
            host.wandInv().setItemDirect(0, charged);
            host.wandChanged();
        }
    }

    /**
     * 把本页缺的那部分 Vis 充进法杖，两条来源依次尝试，只补到 {@code costs} 与本杖容量的更小值。
     *
     * <p>只在「成品到点、准备结算」这一个时机调用；两条路都取不到时返回 false，
     * 让调用方停在原地等，绝不先开工后欠账。</p>
     */
    boolean ensureBuffer(int[] costs) {
        if (!canHold(costs)) {
            return false;
        }
        ItemStack wand = host.wandInv().getStackInSlot(0);
        if (!(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        boolean touched = false;
        ItemStack fromInterface = drainFromInterface(wand, costs);
        if (fromInterface != null) {
            wand = fromInterface;
            touched = true;
        }
        // 接口没补够的部分再由网络灵气兜底；两段都只补到本页账单，不再灌满法杖。
        touched |= fillFromNetwork(wand, costs);

        // 法杖是普通物品，改完数据组件后要显式写回并落盘。
        if (touched) {
            host.wandInv().setItemDirect(0, wand);
            host.wandChanged();
        }
        return covers(wand, costs);
    }

    /** 法杖六个要素里有任何一项没到容量上限。 */
    boolean hasDeficit() {
        ItemStack wand = host.wandInv().getStackInSlot(0);
        if (!(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        int max = WandVisHelper.getMaxVis(wand);
        for (var aspect : TTAspects.PRIMALS) {
            if (WandVisHelper.getVis(wand, aspect) < max) {
                return true;
            }
        }
        return false;
    }

    /** 卡绑到了一个可用的输出端接口。常态充能只看这一条，不看网络。 */
    boolean hasInterface() {
        return resolveInterface() != null;
    }

    /** 网络里的灵气存储够不够付 {@code centivis}（法杖口径）。 */
    boolean has(int centivis) {
        MEStorage storage = host.networkStorage();
        if (storage == null) {
            return false;
        }
        long want = networkUnitsFor(centivis);
        return want > 0
                && storage.extract(VisKey.INSTANCE, want, Actionable.SIMULATE, host.actionSource()) >= want;
    }

    /**
     * 法杖是否够付这次账单：<b>逐要素足额</b>。
     *
     * <p>法杖的 Vis 分要素存储，Thaumaturge 的 {@code payExact} 也是这个口径。若按合计判定、
     * 允许欠项从别的要素拆借，等于给本机开了一比一元始互换。</p>
     */
    static boolean covers(ItemStack wand, int[] costs) {
        if (wand.isEmpty() || !(wand.getItem() instanceof ItemWand)) {
            return false;
        }
        for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
            if (WandVisHelper.getVis(wand, TTAspects.PRIMALS.get(i)) < costs[i]) {
                return false;
            }
        }
        return true;
    }

    /** 从法杖逐要素扣掉这一页的账单；调用前必须已通过 {@link #covers}。 */
    static void drain(ItemStack wand, int[] costs) {
        for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
            if (costs[i] <= 0) {
                continue;
            }
            var aspect = TTAspects.PRIMALS.get(i);
            WandVisHelper.storeVis(wand, aspect,
                    Math.max(0, WandVisHelper.getVis(wand, aspect) - costs[i]));
        }
    }

    /**
     * 这一单现在能不能开工。
     *
     * <p>零 Vis 配方不受限制：不要法杖、不要缓存。要 Vis 的配方必须同时满足两条——
     * 法杖在、且每一项都装得下（{@link #canHold}）；并且有办法把差额付清：法杖自身够、
     * 卡绑到了接口、或网络灵气够补差额。三条都不成立时这一单不能启动，
     * 免得把材料铺进格子再卡在满进度。</p>
     */
    boolean canStart(int[] costs) {
        if (ExtendedAssemblerVis.total(costs) <= 0) {
            return true;
        }
        if (!canHold(costs)) {
            // 没有法杖就没有 Vis 缓存空间；容量装不下单项也永远付不出来。
            return false;
        }
        ItemStack wand = host.wandInv().getStackInSlot(0);
        if (covers(wand, costs)) {
            return true;
        }
        if (hasInterface()) {
            // 接口能不能当场补上无法精确模拟，但这条路存在就允许开工；
            // 真补不到时在结算处原地等，不会吞材料。
            return true;
        }
        return has(missing(wand, costs));
    }

    /** 法杖离付清这份账单还差多少 centivis：逐要素差额之和，够的项记 0。 */
    private static int missing(ItemStack wand, int[] costs) {
        if (wand.isEmpty() || !(wand.getItem() instanceof ItemWand)) {
            return ExtendedAssemblerVis.total(costs);
        }
        int missing = 0;
        for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
            int have = WandVisHelper.getVis(wand, TTAspects.PRIMALS.get(i));
            missing += Math.max(0, costs[i] - have);
        }
        return missing;
    }

    /**
     * 顺着魔力访问卡找回 Vis 接口。卡是钥匙：只插卡不绑定接口，取不到任何 centivis。
     * 接口只在输出端才向网络供 vis，绑到输入端时直接当作没绑定。
     *
     * <p>卡上记的是频率，按 AE2 的 P2P 口径在本网络里找同频率的输出端（见
     * {@link VisRelayLookup}），所以中继重放、换位置都不影响这张卡；没有频率的旧卡仍按坐标找。</p>
     */
    private @Nullable PartVisInterface resolveInterface() {
        if (!host.hasVisCard() || !(host.level() instanceof net.minecraft.server.level.ServerLevel server)) {
            return null;
        }
        ItemStack card = host.visCard();
        if (card.isEmpty()) {
            return null;
        }
        IGrid grid = host.grid();
        if (grid == null) {
            return null;
        }
        PartVisInterface source = VisRelayLookup.resolve(grid, server, card);
        return source != null && source.isOutput() ? source : null;
    }

    /**
     * 照奥术合成终端 {@code TerminalAuraPayment#chargeWand} 的做法向绑定的 Vis 接口取料：
     * 每个要素只补到 {@code caps} 与本杖剩余容量里更小的那个，全程包在一个 {@link Transaction} 里。
     *
     * <p>改的是法杖的<b>副本</b>：事务提交成功才把它交回去。接口那头的灵气扣减在未提交时会随
     * 事务回滚，若这边直接改原杖，一旦提交失败就会白白多出一份 Vis。</p>
     *
     * @return 充过气的法杖副本；没有来源或一个要素都没取到时返回 {@code null}，原杖保持不变
     */
    private @Nullable ItemStack drainFromInterface(ItemStack wand, int[] caps) {
        PartVisInterface source = resolveInterface();
        if (source == null) {
            return null;
        }
        ItemStack copy = wand.copy();
        boolean any = false;
        try (Transaction tx = Transaction.openRoot()) {
            for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
                var aspect = TTAspects.PRIMALS.get(i);
                int deficit = Math.min(caps[i], WandVisHelper.getMaxVis(copy) - WandVisHelper.getVis(copy, aspect));
                if (deficit <= 0) {
                    continue;
                }
                int drained = source.drainCentivis(aspect, deficit, tx);
                if (drained <= 0) {
                    continue;
                }
                WandVisHelper.addRealVis(copy, aspect, drained, true);
                any = true;
            }
            if (any) {
                tx.commit();
            }
        }
        return any ? copy : null;
    }

    /**
     * 从 ME 网络里的灵气存储补差额，同样只补到 {@code caps} 与容量余量里更小的那个。
     *
     * <p>先在法杖口径算出要多少，再折成网络单位去抽；回填时按法杖口径加、装不下的再折回网络单位
     * 退回。少了这一层换算就是四倍充能，账面上看不出，只是网络里的灵气掉得比预期快得多。</p>
     */
    private boolean fillFromNetwork(ItemStack wand, int[] caps) {
        MEStorage storage = host.networkStorage();
        if (storage == null) {
            return false;
        }
        boolean any = false;
        int max = WandVisHelper.getMaxVis(wand);
        for (int i = 0; i < ExtendedAssemblerVis.PRIMAL_COUNT; i++) {
            var aspect = TTAspects.PRIMALS.get(i);
            int deficit = Math.min(caps[i], max - WandVisHelper.getVis(wand, aspect));
            if (deficit <= 0) {
                continue;
            }
            long want = networkUnitsFor(deficit);
            long extracted = storage.extract(VisKey.INSTANCE, want, Actionable.MODULATE, host.actionSource());
            if (extracted <= 0) {
                continue;
            }
            int leftover = WandVisHelper.addRealVis(wand, aspect, wandCentivisFor(extracted), true);
            long back = networkUnitsFloor(leftover);
            if (back > 0) {
                storage.insert(VisKey.INSTANCE, back, Actionable.MODULATE, host.actionSource());
            }
            any = true;
        }
        return any;
    }

    /**
     * 法杖口径的 centivis 折成网络灵气单位，向上取整：宁可从网络多抽一个单位，
     * 也不要在小额账单上永远差几个 centivis 补不齐。
     */
    private static long networkUnitsFor(int wandCentivis) {
        if (wandCentivis <= 0) {
            return 0;
        }
        return ((long) wandCentivis * VisKeyType.STORAGE_UNITS_PER_VIS
                + ExtendedAssemblerVis.CENTIVIS_PER_VIS - 1) / ExtendedAssemblerVis.CENTIVIS_PER_VIS;
    }

    /** 网络灵气单位折回法杖口径的 centivis。 */
    private static int wandCentivisFor(long networkUnits) {
        return (int) (networkUnits * ExtendedAssemblerVis.CENTIVIS_PER_VIS / VisKeyType.STORAGE_UNITS_PER_VIS);
    }

    /** 回填时向下取整：多出来的零头留在网络里，绝不凭空造出灵气。 */
    private static long networkUnitsFloor(int wandCentivis) {
        if (wandCentivis <= 0) {
            return 0;
        }
        return (long) wandCentivis * VisKeyType.STORAGE_UNITS_PER_VIS / ExtendedAssemblerVis.CENTIVIS_PER_VIS;
    }
}
