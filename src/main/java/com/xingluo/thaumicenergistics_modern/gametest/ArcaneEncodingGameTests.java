package com.xingluo.thaumicenergistics_modern.gametest;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import com.beiwu.thaumicenergistics_ce.compat.thaumaturge.TcRegistry;
import com.beiwu.thaumicenergistics_ce.integration.ae2.AEssentiaKey;
import com.beiwu.thaumicenergistics_ce.recipe.arcane.ThEArcanePattern;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.ArcaneCrystalFill;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.SpecialCraftingPattern;
import com.xingluo.thaumicenergistics_modern.addons.arcaneencoding.pattern.ModernArcanePatternData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 奥术编码终端里不依赖界面与玩家的那部分：占位水晶补全、奥术合成样板数据的往返、特殊配方兜底。
 *
 * <p>这两块逻辑最容易在重构里悄悄坏掉，而实机复现要开客户端、摆配方、等 JEI，
 * 所以放在 GameTest 里跑。需要真实注册表的用例一律从 {@link ServerLevel} 取要素，
 * 不硬编码要素 id。</p>
 *
 * <p>{@code template = "empty"} 指向 {@code data/thaumicenergistics_modern/structure/empty.nbt}：
 * 3×3×3 的空结构，只为了让 GameTest 有个位置可跑，用例本身不碰方块。</p>
 *
 * <p>每个方法都必须走到 {@code helper.succeed()}：只返回而不表态，GameTest 会判「100 tick
 * 内没有成功也没有失败」。</p>
 */
@GameTestHolder("thaumicenergistics_modern")
@PrefixGameTestTemplate(false)
public final class ArcaneEncodingGameTests {

    private static final String TEMPLATE = "empty";

    private static final int CELLS = ThEArcanePattern.MAX_GRID;

    // -- 占位水晶补全 ------------------------------------------------------

    /** 网络里有具体水晶时，占位物换成它，数量不变，别的格不动。 */
    @GameTest(template = TEMPLATE)
    public static void networkCrystalFillsPlaceholder(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 1);
        List<ItemStack> cells = emptyGrid();
        ItemStack placeholder = placeholder(aspects.getFirst());
        placeholder.setCount(2);
        cells.set(4, placeholder);
        cells.set(0, new ItemStack(Items.STONE));

        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(
                cells, new FakeStorage(List.of(crystal(aspects.getFirst()))));

        helper.assertFalse(ArcaneCrystalFill.isPlaceholder(resolved.get(4)), "格 4 的占位水晶没被补全");
        helper.assertTrue(tagOf(aspects.getFirst()).equals(tagOf(resolved.get(4))), "格 4 补成了别的水晶");
        helper.assertTrue(resolved.get(4).getCount() == 2, "补全时丢了数量");
        helper.assertTrue(resolved.get(0).is(Items.STONE), "无关格被改写");
        helper.succeed();
    }

    /** 网络里有多块水晶时取要素 tag 排序最小的那块，结果与网络返回顺序无关。 */
    @GameTest(template = TEMPLATE)
    public static void networkCrystalIsLowestAspectTag(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 2);
        Holder<IAspect> first = aspects.get(0);
        Holder<IAspect> second = aspects.get(1);
        String firstTag = tagOf(first);
        String secondTag = tagOf(second);
        List<ItemStack> cells = emptyGrid();
        cells.set(0, placeholder(first));

        // 故意把顺序反过来放，取到的最小 tag 才算数。
        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(
                cells, new FakeStorage(List.of(crystal(second), crystal(first))));

        ItemStack chosen = resolved.get(0);
        helper.assertFalse(ArcaneCrystalFill.isPlaceholder(chosen), "占位水晶没被补全");
        if (firstTag.equals(secondTag)) {
            helper.assertTrue(tagOf(chosen).equals(firstTag), "补成了第三种水晶");
        } else {
            String expected = firstTag.compareTo(secondTag) < 0 ? firstTag : secondTag;
            helper.assertTrue(expected.equals(tagOf(chosen)), "没有取要素 tag 最小的水晶");
        }
        helper.succeed();
    }

    /** 网格里玩家手放的水晶优先于网络首选，且那一格本身不被改写。 */
    @GameTest(template = TEMPLATE)
    public static void playerCrystalBeatsNetwork(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 2);
        Holder<IAspect> inGrid = aspects.get(0);
        Holder<IAspect> inNetwork = aspects.get(1);

        List<ItemStack> cells = emptyGrid();
        cells.set(0, placeholder(inGrid));
        cells.set(8, crystal(inGrid));

        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(
                cells, new FakeStorage(List.of(crystal(inNetwork))));

        helper.assertTrue(tagOf(inGrid).equals(tagOf(resolved.get(0))), "占位格没采用玩家手放的水晶");
        helper.assertTrue(tagOf(inGrid).equals(tagOf(resolved.get(8))), "玩家手放的那一格被改写");
        helper.succeed();
    }

    /** 两个占位格 + 两块手放水晶：各取一块，不共用同一块。 */
    @GameTest(template = TEMPLATE)
    public static void twoPlaceholdersTakeDistinctManualCrystals(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 2);
        Holder<IAspect> first = aspects.get(0);
        Holder<IAspect> second = aspects.get(1);

        List<ItemStack> cells = emptyGrid();
        cells.set(0, placeholder(first));
        cells.set(1, crystal(first));
        cells.set(2, crystal(second));
        cells.set(3, placeholder(first));

        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(cells, null);

        helper.assertTrue(tagOf(first).equals(tagOf(resolved.get(0))), "第一个占位格没取到手放水晶");
        helper.assertTrue(tagOf(second).equals(tagOf(resolved.get(3))), "第二个占位格复用了同一块手放水晶");
        helper.succeed();
    }

    /** 网格与网络都没有具体水晶：占位物原样保留，不复制、不报错。 */
    @GameTest(template = TEMPLATE)
    public static void noCrystalKeepsPlaceholder(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 1);
        ItemStack placeholder = placeholder(aspects.getFirst());
        placeholder.setCount(3);
        List<ItemStack> cells = emptyGrid();
        cells.set(5, placeholder);

        helper.assertTrue(ArcaneCrystalFill.firstInNetwork(null) == null, "空存储不该给出水晶");

        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(cells, new FakeStorage(List.of()));
        helper.assertTrue(ArcaneCrystalFill.isPlaceholder(resolved.get(5)), "无料可补时占位物被改掉了");
        helper.assertTrue(resolved.get(5).getCount() == 3, "无料可补时改了数量");
        helper.succeed();
    }

    /** 没有占位物时不新建列表，调用方拿回原对象。 */
    @GameTest(template = TEMPLATE)
    public static void noPlaceholderKeepsListIdentity(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 1);
        List<ItemStack> cells = emptyGrid();
        cells.set(0, crystal(aspects.getFirst()));

        List<ItemStack> resolved = ArcaneCrystalFill.resolveCells(cells, null);
        helper.assertTrue(resolved == cells, "没有占位物时不该复制网格");
        helper.succeed();
    }

    /** 样板解析出的网格同样要补；重建样板时产物、Vis、研究门槛等元数据不能丢。 */
    @GameTest(template = TEMPLATE)
    public static void patternResolveKeepsMetadata(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 1);
        List<ItemStack> patternGrid = emptyGrid();
        patternGrid.set(4, placeholder(aspects.getFirst()));
        ThEArcanePattern pattern = new ThEArcanePattern(
                new ItemStack(Items.STONE),
                patternGrid,
                List.of(),
                ThEArcanePattern.GRID_SIDE,
                ThEArcanePattern.GRID_SIDE,
                AspectList.EMPTY,
                12,
                null,
                null,
                Collections.nCopies(CELLS, null),
                true);

        List<ItemStack> cells = emptyGrid();
        cells.set(2, crystal(aspects.getFirst()));

        ThEArcanePattern resolved = ArcaneCrystalFill.resolve(pattern, cells, null);

        helper.assertFalse(ArcaneCrystalFill.isPlaceholder(resolved.grid().get(4)), "样板里的占位水晶没被补全");
        helper.assertTrue(resolved.baseVis() == 12, "重建样板时丢了 Vis");
        helper.assertTrue(resolved.result().is(Items.STONE), "重建样板时丢了产物");
        helper.assertTrue(resolved.gridWidth() == 3 && resolved.gridHeight() == 3, "重建样板时改了网格尺寸");
        helper.assertTrue(ArcaneCrystalFill.isPlaceholder(pattern.grid().get(4)), "原样板被就地改写");
        helper.succeed();
    }

    // -- 奥术合成样板数据 ---------------------------------------------------

    /** 样板数据写进 CustomData 后能原样读回：配方、格位主候选的数量、两个替换开关。 */
    @GameTest(template = TEMPLATE)
    public static void patternDataRoundTrip(GameTestHelper helper) {
        List<ItemStack> patternGrid = emptyGrid();
        patternGrid.set(0, new ItemStack(Items.STONE));
        ThEArcanePattern recipe = new ThEArcanePattern(
                new ItemStack(Items.STONE),
                patternGrid,
                List.of(),
                ThEArcanePattern.GRID_SIDE,
                ThEArcanePattern.GRID_SIDE,
                AspectList.EMPTY,
                0,
                null,
                null,
                Collections.nCopies(CELLS, null),
                true);

        ResourceLocation ignis = ResourceLocation.fromNamespaceAndPath("thaumaturge", "ignis");
        List<GenericStack> slotInputs = new ArrayList<>(Collections.nCopies(CELLS, null));
        // 一格按源质走，数量就是容器标量；规划与发配读的就是这个数。
        slotInputs.set(2, new GenericStack(AEssentiaKey.of(ignis), 10));
        ModernArcanePatternData data = new ModernArcanePatternData(
                recipe, slotInputs, true, Map.of(2, ignis));

        var registries = helper.getLevel().registryAccess();
        ItemStack stack = new ItemStack(Items.PAPER);
        data.writeTo(stack, registries);

        ModernArcanePatternData read = ModernArcanePatternData.of(stack, registries);
        helper.assertTrue(read != null, "写进去的样板数据读不回来");
        helper.assertTrue(read.recipe().result().is(Items.STONE), "配方产物没读回来");
        helper.assertTrue(read.fluidSubstitution(), "流体替换开关没读回来");
        helper.assertTrue(ignis.equals(read.essentiaAspects().get(2)), "源质替换表没读回来");
        GenericStack primary = read.slotInput(2);
        helper.assertTrue(primary != null && primary.amount() == 10, "格位主候选的数量没读回来");
        helper.assertTrue(primary != null && primary.what().equals(AEssentiaKey.of(ignis)), "格位主候选的 key 变了");
        helper.assertTrue(read.slotInput(0) == null, "没有替换的空格被写成非空");
        helper.succeed();
    }

    /** 只有 TECE 自己那份 Pattern 子标签的老样板不再被本模组认成样板。 */
    @GameTest(template = TEMPLATE)
    public static void oldPatternIsNotAccepted(GameTestHelper helper) {
        ItemStack stack = new ItemStack(Items.PAPER);
        CompoundTag tag = new CompoundTag();
        CompoundTag pattern = new CompoundTag();
        pattern.putString("Id", "thaumaturge:salis_mundus");
        tag.put("Pattern", pattern);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

        helper.assertTrue(
                ModernArcanePatternData.of(stack, helper.getLevel().registryAccess()) == null,
                "老样板被读成了本模组样板");
        helper.succeed();
    }

    // -- 反填判据 ----------------------------------------------------------

    /**
     * 产物槽反填的比对依据：同内容副本必须 {@code matches}，组件表哈希必须按内容算。
     * 这两条塌了就会回到「每 tick 重载样板」——清除按钮清不掉的那个 bug。
     */
    @GameTest(template = TEMPLATE)
    public static void stackContentEqualityContract(GameTestHelper helper) {
        List<Holder<IAspect>> aspects = aspects(helper.getLevel(), 1);
        ItemStack original = crystal(aspects.getFirst());
        ItemStack copy = original.copy();

        helper.assertFalse(original == copy, "副本不该是同一个对象");
        helper.assertTrue(ItemStack.matches(original, copy), "同内容副本没有 matches");
        helper.assertTrue(
                original.getComponents().hashCode() == copy.getComponents().hashCode(),
                "组件表哈希没有按内容算");
        helper.succeed();
    }

    // -- 特殊配方兜底 ------------------------------------------------------

    /** 空网格与明显不是配方的网格都不该被当成特殊合成配方。 */
    @GameTest(template = TEMPLATE)
    public static void specialPatternRejectsNonRecipeGrid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(SpecialCraftingPattern.resolve(level, List.of()) == null, "空网格被判成了特殊配方");

        List<ItemStack> junk = emptyGrid();
        for (int cell = 0; cell < CELLS; cell++) {
            junk.set(cell, new ItemStack(Items.STRUCTURE_VOID));
        }
        helper.assertTrue(
                SpecialCraftingPattern.resolve(level, junk) == null, "结构空位被当成了特殊配方");
        helper.succeed();
    }

    // -- 工具 --------------------------------------------------------------

    private static List<ItemStack> emptyGrid() {
        List<ItemStack> cells = new ArrayList<>(CELLS);
        for (int cell = 0; cell < CELLS; cell++) {
            cells.add(ItemStack.EMPTY);
        }
        return cells;
    }

    /** 注册表里前 {@code atLeast} 个要素；不够就让测试失败而不是猜。 */
    private static List<Holder<IAspect>> aspects(ServerLevel level, int atLeast) {
        List<Holder<IAspect>> all = new ArrayList<>();
        level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY).listElements().forEach(all::add);
        if (all.size() < atLeast) {
            throw new IllegalStateException("要素注册表只有 " + all.size() + " 项，测试需要 " + atLeast + " 项");
        }
        return all;
    }

    private static ItemStack crystal(Holder<IAspect> aspect) {
        return TcRegistry.crystalStack(aspect, 1);
    }

    /** 配方的「未知魔力水晶碎片」：同一个物品，不带 crystal_aspect 组件。 */
    private static ItemStack placeholder(Holder<IAspect> any) {
        return new ItemStack(TcRegistry.crystalStack(any, 1).getItem());
    }

    private static String tagOf(ItemStack stack) {
        Holder<IAspect> aspect = TcRegistry.crystalAspect(stack);
        return aspect == null ? null : tagOf(aspect);
    }

    private static String tagOf(Holder<IAspect> aspect) {
        return aspect.value().tag();
    }

    /** 只报「有哪些物品」的假网络，占位补全只读这一份清单。 */
    private static final class FakeStorage implements MEStorage {

        private final List<ItemStack> stacks;

        private FakeStorage(List<ItemStack> stacks) {
            this.stacks = stacks;
        }

        @Override
        public void getAvailableStacks(KeyCounter out) {
            for (ItemStack stack : stacks) {
                AEItemKey key = AEItemKey.of(stack);
                if (key != null) {
                    out.add(key, stack.getCount());
                }
            }
        }

        @Override
        public Component getDescription() {
            return Component.literal("gametest");
        }
    }
}
