package com.xingluo.thaumicenergistics_modern.datagen;

import appeng.recipes.game.StorageCellDisassemblyRecipe;
import appeng.recipes.handlers.InscriberProcessType;
import appeng.recipes.handlers.InscriberRecipeBuilder;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.recipe.ResearchGate;
import com.leclowndu93150.thaumaturge.content.aspect.Aspect;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.data.recipe.builders.InfusionRecipeBuilder;
import com.leclowndu93150.thaumaturge.data.recipe.builders.workbench.ArcaneWorkbenchShapedRecipeBuilder;
import com.leclowndu93150.thaumaturge.data.recipe.builders.workbench.ArcaneWorkbenchShapelessRecipeBuilder;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import de.mari_023.ae2wtlib.api.registration.WTDefinition;
import de.mari_023.ae2wtlib.wut.recipe.Combine;
import de.mari_023.ae2wtlib.wut.recipe.Upgrade;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.common.conditions.ModLoadedCondition;

/**
 * 本模组全部数据包配方的生成器。
 *
 * <p>此前 103 份配方以手写 JSON 放在 {@code src/main/resources}，与数据生成产物同 ID 会重复；
 * 迁移后手写文件已移除，配方只由这里产出。
 *
 * <p>物品一律按注册名解析：配方内容本身就是注册名，用常量反而多一层映射。
 */
public final class ThaumicEnergisticsRecipeProvider extends RecipeProvider {

    private static final String MOD_ID = ThaumicEnergisticsModern.MOD_ID;

    /** 存储元件十档，按容量升序；升级配方只允许朝后走。 */
    private static final List<String> TIERS =
            List.of("1k", "4k", "16k", "64k", "256k", "1m", "4m", "16m", "64m", "256m");

    private final CompletableFuture<HolderLookup.Provider> mergedLookup;
    private HolderLookup.Provider lookup;
    private HolderGetter<Item> items;
    private HolderGetter<IAspect> aspects;

    public ThaumicEnergisticsRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupFuture,
            ResourceManager resourceManager) {
        this(output, mergeAspects(lookupFuture, resourceManager), true);
    }

    /** 私有构造：公开入口先算出合并后的 lookup，再委托到这里（super 必须是首句）。 */
    private ThaumicEnergisticsRecipeProvider(PackOutput output,
            CompletableFuture<HolderLookup.Provider> mergedLookup, boolean ignored) {
        super(output, mergedLookup);
        this.mergedLookup = mergedLookup;
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        this.lookup = mergedLookup.join();
        this.items = lookup.lookupOrThrow(Registries.ITEM);
        this.aspects = lookup.lookupOrThrow(IAspect.REGISTRY_KEY);

        workbenchShaped(output);
        workbenchShapeless(output);
        infusion(output);
        inscriber(output);
        vanillaCrafting(output);
        storageCellRecipes(output);
        wirelessTerminalRecipes(output);
    }

    /**
     * 数据生成自带的 lookup 不含数据包注册表，而配方保存时要用到 {@code thaumaturge:aspect}。
     * 这里把前置放在数据包里的源质注册表从生成器资源中加载出来，再与基础 lookup 合并。
     */
    private static CompletableFuture<HolderLookup.Provider> mergeAspects(
            CompletableFuture<HolderLookup.Provider> base, ResourceManager resourceManager) {
        return base.thenApply(provider -> new MergedLookup(provider, loadAspects(resourceManager)));
    }

    private static HolderLookup.Provider loadAspects(ResourceManager resourceManager) {
        return RegistryDataLoader.load(resourceManager,
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
                List.of(new RegistryDataLoader.RegistryData<>(IAspect.REGISTRY_KEY, Aspect.CODEC, true)));
    }

    /** 先查数据包注册表，再回落到原版加模组的基础注册表。 */
    private record MergedLookup(HolderLookup.Provider base, HolderLookup.Provider extra)
            implements HolderLookup.Provider {

        @Override
        public Stream<ResourceKey<? extends Registry<?>>> listRegistries() {
            return Stream.concat(base.listRegistries(), extra.listRegistries());
        }

        @Override
        public <T> Optional<HolderLookup.RegistryLookup<T>> lookup(
                ResourceKey<? extends Registry<? extends T>> key) {
            Optional<HolderLookup.RegistryLookup<T>> found = extra.lookup(key);
            return found.isPresent() ? found : base.lookup(key);
        }
    }

    private void workbenchShaped(RecipeOutput output) {
        arcaneShaped("alchemical_furnace_interface", 40, "alchemical_furnace_interface")
                .pattern("BAB").pattern("ACA").pattern("BAB")
                .define('A', ing("ae2:quartz_glass"))
                .define('B', ing("thaumaturge:advanced_alchemical_construct"))
                .define('C', ing("ae2:interface"))
                .aspect(TTAspects.AQUA)
                .save(output, id("alchemical_furnace_interface"));

        arcaneShaped("extended_vis_collector", 120, "vis_collector")
                .pattern("TNT").pattern("OMO").pattern("DCD")
                .define('T', ing("thaumaturge:ingot_thaumium"))
                .define('N', ing("thaumaturge:arcane_workbench_charger"))
                .define('D', tag("thaumaturge:vis_crystals"))
                .define('M', ing("thaumicenergistics_modern:vis_processor"))
                .define('O', ing("thaumicenergistics_modern:vis_collector"))
                .define('C', ing("thaumicenergistics_ce:diffusion_core"))
                .aspect(TTAspects.PERDITIO)
                .save(output, id("extended_vis_collector"));

        arcaneShaped("extended_vis_emitter", 120, "vis_emitter")
                .pattern("TNT").pattern("OMO").pattern("DCD")
                .define('T', ing("thaumaturge:ingot_thaumium"))
                .define('N', ing("thaumaturge:arcane_workbench_charger"))
                .define('D', tag("thaumaturge:vis_crystals"))
                .define('M', ing("thaumicenergistics_modern:vis_processor"))
                .define('O', ing("thaumicenergistics_modern:vis_emitter"))
                .define('C', ing("thaumicenergistics_ce:coalescence_core"))
                .aspect(TTAspects.ORDO)
                .save(output, id("extended_vis_emitter"));

        arcaneShaped("vis_collector", 60, "vis_collector")
                .pattern("TBT").pattern("CMC").pattern("TDT")
                .define('T', ing("thaumaturge:ingot_thaumium"))
                .define('B', ing("thaumicenergistics_modern:vis_processor"))
                .define('C', auramCrystal())
                .define('M', ing("ae2:level_emitter"))
                .define('D', ing("thaumicenergistics_ce:diffusion_core"))
                .aspect(TTAspects.PERDITIO)
                .save(output, id("vis_collector"));

        arcaneShaped("vis_emitter", 60, "vis_emitter")
                .pattern("TBT").pattern("CMC").pattern("TET")
                .define('T', ing("thaumaturge:ingot_thaumium"))
                .define('B', ing("thaumicenergistics_modern:vis_processor"))
                .define('C', auramCrystal())
                .define('M', ing("ae2:level_emitter"))
                .define('E', ing("thaumicenergistics_ce:coalescence_core"))
                .aspect(TTAspects.ORDO)
                .save(output, id("vis_emitter"));

        arcaneShaped("vis_receiver", 90, "vis_receiver")
                .pattern("TBT").pattern("CMC").pattern("TDT")
                .define('T', ing("thaumaturge:ingot_thaumium"))
                .define('B', ing("thaumicenergistics_modern:vis_processor"))
                .define('C', auramCrystal())
                .define('M', ing("ae2:quartz_fiber"))
                .define('D', ing("thaumicenergistics_ce:diffusion_core"))
                .aspect(TTAspects.ORDO)
                .save(output, id("vis_receiver"));

        storageCells(output);
        storageComponents(output);
    }

    /** 十档存储元件：壳体统一，档位只改组件、Vis 与晶体。 */
    private void storageCells(RecipeOutput output) {
        storageCell(output, "1k", 20, AER);
        storageCell(output, "4k", 30, AER, IGNIS);
        storageCell(output, "16k", 50, IGNIS, AQUA);
        storageCell(output, "64k", 80, AQUA, ORDO);
        storageCell(output, "256k", 120, aspect(TTAspects.ORDO, 2), aspect(TTAspects.PERDITIO, 2));

        storageCell(output, "1m", 150, AER, AQUA, IGNIS, ORDO, PERDITIO, TERRA);
        storageCell(output, "4m", 200, AER, AQUA, IGNIS, ORDO, PERDITIO, TERRA);
        storageCell(output, "16m", 250, aspect(TTAspects.AER, 2), aspect(TTAspects.AQUA, 2),
                aspect(TTAspects.IGNIS, 2), aspect(TTAspects.ORDO, 2),
                aspect(TTAspects.PERDITIO, 2), aspect(TTAspects.TERRA, 2));
        storageCell(output, "64m", 300, aspect(TTAspects.AER, 2), aspect(TTAspects.AQUA, 2),
                aspect(TTAspects.IGNIS, 2), aspect(TTAspects.ORDO, 2),
                aspect(TTAspects.PERDITIO, 2), aspect(TTAspects.TERRA, 2));
        storageCell(output, "256m", 400, aspect(TTAspects.AER, 3), aspect(TTAspects.AQUA, 3),
                aspect(TTAspects.IGNIS, 3), aspect(TTAspects.ORDO, 3),
                aspect(TTAspects.PERDITIO, 3), aspect(TTAspects.TERRA, 3));
    }

    private void storageCell(RecipeOutput output, String tier, int vis, AspectAmount... crystals) {
        var builder = arcaneShaped("vis_storage_cell_" + tier, vis, "vis_storage_" + tier)
                .pattern("aba").pattern("bcb").pattern("ded")
                .define('a', ing("ae2:quartz_glass"))
                .define('b', ing("minecraft:redstone"))
                .define('c', ing("thaumicenergistics_modern:vis_storage_component_" + tier))
                .define('d', ing("thaumaturge:ingot_thaumium"))
                .define('e', ing("thaumaturge:ingot_brass"));
        for (AspectAmount crystal : crystals) {
            builder.aspect(crystal.aspect(), crystal.amount());
        }
        builder.save(output, id("vis_storage_cell_" + tier));
    }

    /**
     * 十档存储组件。
     *
     * <p>晶体不再参与组件造价：组件只由陨石粉、低一阶组件、蕴灵处理器与石英玻璃构成，
     * 灵气门槛统一走 Vis 字段。1k 是唯一直接消耗银树晶体的一档。
     */
    private void storageComponents(RecipeOutput output) {
        arcaneShaped("vis_storage_component_1k", 30, "vis_storage_1k")
                .pattern("aba").pattern("bcb").pattern("aba")
                .define('a', ing("ae2:sky_dust"))
                .define('b', ing("thaumicenergistics_modern:silverwood_crystal"))
                .define('c', ing("thaumicenergistics_modern:vis_processor"))
                .save(output, id("vis_storage_component_1k"));

        storageComponent(output, "4k", "1k");
        storageComponent(output, "16k", "4k");
        storageComponent(output, "64k", "16k");
        storageComponent(output, "256k", "64k");
        storageComponent(output, "1m", "256k");
        storageComponent(output, "4m", "1m");
        storageComponent(output, "16m", "4m");
        storageComponent(output, "64m", "16m");
        storageComponent(output, "256m", "64m");
    }

    private void storageComponent(RecipeOutput output, String tier, String previous) {
        arcaneShaped("vis_storage_component_" + tier, 30, "vis_storage_" + tier)
                .pattern("aba").pattern("bcb").pattern("ada")
                .define('a', ing("ae2:sky_dust"))
                .define('b', ing("thaumicenergistics_modern:vis_storage_component_" + previous))
                .define('c', ing("thaumicenergistics_modern:vis_processor"))
                .define('d', ing("ae2:quartz_glass"))
                .save(output, id("vis_storage_component_" + tier));
    }

    private void workbenchShapeless(RecipeOutput output) {
        arcaneShapeless("arcane_encoding_terminal", "arcane_encoding_terminal", 80, "arcane_encoding_terminal")
                .requires(ing("ae2:pattern_encoding_terminal"))
                .requires(ing("thaumicenergistics_ce:knowledge_core"))
                .requires(ing("thaumaturge:ingot_thaumium"))
                .requires(ing("thaumaturge:ingot_thaumium"))
                .requires(ing("thaumicenergistics_ce:mystic_processor"))
                .requires(ing("ae2:quartz_glass"))
                .requires(ing("ae2:quartz_glass"))
                .aspect(TTAspects.AER)
                .aspect(TTAspects.ORDO)
                .save(output, id("arcane_encoding_terminal"));

        arcaneShapeless("network_scanner", "network_scanner", 100, "network_scanner")
                .requires(ing("thaumicenergistics_ce:occult_monitor"))
                .requires(ing("thaumaturge:thaumometer"))
                .requires(ing("thaumaturge:ingot_thaumium"))
                .requires(ing("thaumaturge:ingot_thaumium"))
                .requires(ing("thaumicenergistics_ce:mystic_processor"))
                .requires(ing("ae2:quartz_glass"))
                .requires(ing("ae2:quartz_glass"))
                .aspect(TTAspects.AER)
                .aspect(TTAspects.ORDO)
                .save(output, id("network_scanner"));

        arcaneShapeless("wireless_arcane_encoding_terminal", "wireless_arcane_encoding_terminal", 60,
                        "arcane_encoding_terminal")
                .requires(ing("thaumicenergistics_modern:arcane_encoding_terminal"))
                .requires(ing("ae2:wireless_receiver"))
                .requires(ing("thaumicenergistics_ce:mystic_processor"))
                .requires(ing("thaumaturge:ingot_thaumium"))
                .aspect(TTAspects.AER)
                .aspect(TTAspects.ORDO)
                .save(output, id("wireless_arcane_encoding_terminal"));

        // 元件拆壳重组：与整件合成的 Vis、晶体保持一致。
        reassembly(output, "1k", 20, AER);
        reassembly(output, "4k", 30, AER, IGNIS);
        reassembly(output, "16k", 50, IGNIS, AQUA);
        reassembly(output, "64k", 80, AQUA, ORDO);
        reassembly(output, "256k", 120, aspect(TTAspects.ORDO, 2), aspect(TTAspects.PERDITIO, 2));

        reassembly(output, "1m", 150, AER, AQUA, IGNIS, ORDO, PERDITIO, TERRA);
        reassembly(output, "4m", 200, AER, AQUA, IGNIS, ORDO, PERDITIO, TERRA);
        reassembly(output, "16m", 250, aspect(TTAspects.AER, 2), aspect(TTAspects.AQUA, 2),
                aspect(TTAspects.IGNIS, 2), aspect(TTAspects.ORDO, 2),
                aspect(TTAspects.PERDITIO, 2), aspect(TTAspects.TERRA, 2));
        reassembly(output, "64m", 300, aspect(TTAspects.AER, 2), aspect(TTAspects.AQUA, 2),
                aspect(TTAspects.IGNIS, 2), aspect(TTAspects.ORDO, 2),
                aspect(TTAspects.PERDITIO, 2), aspect(TTAspects.TERRA, 2));
        reassembly(output, "256m", 400, aspect(TTAspects.AER, 3), aspect(TTAspects.AQUA, 3),
                aspect(TTAspects.IGNIS, 3), aspect(TTAspects.ORDO, 3),
                aspect(TTAspects.PERDITIO, 3), aspect(TTAspects.TERRA, 3));
    }

    private void reassembly(RecipeOutput output, String tier, int vis, AspectAmount... crystals) {
        var builder = arcaneShapeless("vis_storage_cell_" + tier + "_reassembly", "vis_storage_cell_" + tier,
                        vis, "vis_storage_" + tier)
                .requires(ing("thaumicenergistics_modern:vis_storage_housing"))
                .requires(ing("thaumicenergistics_modern:vis_storage_component_" + tier));
        for (AspectAmount crystal : crystals) {
            builder.aspect(crystal.aspect(), crystal.amount());
        }
        builder.save(output, id("vis_storage_cell_" + tier + "_reassembly"));
    }

    private void infusion(RecipeOutput output) {
        new InfusionRecipeBuilder(aspects, RecipeCategory.MISC, stack("crystal_silverwood_sapling"),
                        ing("thaumaturge:sapling_silverwood"))
                .component(ing("ae2:charged_certus_quartz_crystal"))
                .component(ing("ae2:charged_certus_quartz_crystal"))
                .component(ing("thaumaturge:essentia_crystal"))
                .component(ing("thaumaturge:essentia_crystal"))
                .component(ing("thaumaturge:salis_mundus"))
                .component(ing("thaumaturge:amber"))
                .aspect(TTAspects.PRAECANTATIO, 96)
                .aspect(TTAspects.VITREUS, 64)
                .aspect(TTAspects.AURAM, 64)
                .aspect(TTAspects.HERBA, 32)
                .instability(12)
                .gate(gate("crystal_silverwood"))
                .save(output, id("crystal_silverwood_sapling"));

        new InfusionRecipeBuilder(aspects, RecipeCategory.MISC, stack("extended_arcane_assembler"),
                        ing("thaumicenergistics_ce:arcane_assembler"))
                .component(ing("thaumicenergistics_ce:mystic_processor"))
                .component(ing("thaumicenergistics_ce:mystic_processor"))
                .component(ing("thaumicenergistics_ce:diffusion_core"))
                .component(ing("thaumicenergistics_ce:diffusion_core"))
                .component(ing("thaumicenergistics_ce:coalescence_core"))
                .component(ing("thaumicenergistics_ce:mystic_crystal"))
                .component(ing("thaumaturge:salis_mundus"))
                .component(sceptreWand())
                .aspect(TTAspects.FABRICO, 64)
                .aspect(TTAspects.MACHINA, 48)
                .aspect(TTAspects.PRAECANTATIO, 32)
                .aspect(TTAspects.AURAM, 24)
                .aspect(TTAspects.PERMUTATIO, 16)
                .instability(6)
                .gate(gate("extended_arcane_assembler"))
                .save(output, id("extended_arcane_assembler"));

        new InfusionRecipeBuilder(aspects, RecipeCategory.MISC, stack("vis_imprint_template"),
                        tag("ae2:inscriber_presses"))
                .component(ing("thaumicenergistics_modern:silverwood_crystal"))
                .component(ing("thaumicenergistics_modern:silverwood_crystal"))
                .component(ing("thaumaturge:amber"))
                .component(ing("thaumaturge:salis_mundus"))
                .aspect(TTAspects.PRAECANTATIO, 48)
                .aspect(TTAspects.INSTRUMENTUM, 32)
                .aspect(TTAspects.AURAM, 16)
                .instability(4)
                .gate(gate("crystal_silverwood"))
                .save(output, id("vis_imprint_template"));
    }

    private void inscriber(RecipeOutput output) {
        InscriberRecipeBuilder.inscribe(ing("thaumicenergistics_modern:silverwood_crystal"),
                        item("thaumicenergistics_modern:vis_circuit_board"), 1)
                .setTop(ing("thaumicenergistics_modern:vis_imprint_template"))
                .setMode(InscriberProcessType.INSCRIBE)
                .save(output, id("vis_circuit_board"));

        InscriberRecipeBuilder.inscribe(ing("thaumicenergistics_modern:vis_circuit_board"),
                        item("thaumicenergistics_modern:vis_processor"), 1)
                .setTop(ing("ae2:silicon"))
                .setBottom(ing("thaumaturge:salis_mundus"))
                .setMode(InscriberProcessType.PRESS)
                .save(output, id("vis_processor"));
    }

    private void vanillaCrafting(RecipeOutput output) {
        // 原版 builder 要求至少一条解锁条件，会额外产出进度文件；这里直接构造配方，保持无进度。
        output.accept(id("silverwood_crystal_from_shards"), new ShapedRecipe("", CraftingBookCategory.MISC,
                ShapedRecipePattern.of(Map.of('#', ing("thaumicenergistics_modern:silverwood_crystal_shard")),
                        "###", "###", "###"),
                stack("silverwood_crystal")), null);

        output.accept(id("vis_storage_housing"), new ShapedRecipe("", CraftingBookCategory.MISC,
                ShapedRecipePattern.of(Map.of(
                        'a', ing("ae2:quartz_glass"),
                        'b', ing("minecraft:redstone"),
                        'd', ing("thaumaturge:ingot_brass")),
                        "aba", "b b", "ddd"),
                stack("vis_storage_housing")), null);
    }

    /**
     * 元件拆解与跨档升级：档位按 {@link #TIERS} 升序，任意两档之间只朝高阶升一次。
     *
     * <p>拆解走 AE2 的 {@link StorageCellDisassemblyRecipe}，与 AE2 元件共用同一套潜行手势。
     * 升级走奥术工作台：低档元件 + 目标档组件，固定 30 Vis，研究门槛跟着目标档走；
     * 低档组件随元件一起被消耗，不再像 AE2 合成格配方那样退回。</p>
     *
     * <p>奥术配方产出的是干净的新物品，元件的源质内容、分区与升级卡保存在组件里。
     * 这部分由 {@code ArcaneCellComponentCarryMixin} 在产物生成后从输入元件补回。</p>
     */
    private void storageCellRecipes(RecipeOutput output) {
        for (int from = 0; from < TIERS.size(); from++) {
            String tier = TIERS.get(from);
            output.accept(id("cell_upgrade/vis_storage_cell_" + tier),
                    new StorageCellDisassemblyRecipe(item(MOD_ID + ":vis_storage_cell_" + tier),
                            List.of(new ItemStack(item(MOD_ID + ":vis_storage_housing")),
                                    new ItemStack(item(MOD_ID + ":vis_storage_component_" + tier)))),
                    null);

            for (int to = from + 1; to < TIERS.size(); to++) {
                String target = TIERS.get(to);
                arcaneShapeless("vis_storage_cell_" + tier + "_to_" + target, "vis_storage_cell_" + target,
                                30, "vis_storage_" + target)
                        .requires(ing(MOD_ID + ":vis_storage_cell_" + tier))
                        .requires(ing(MOD_ID + ":vis_storage_component_" + target))
                        .save(output, id("upgrade/vis_storage_cell_" + tier + "_to_" + target));
            }
        }
    }

    private void wirelessTerminalRecipes(RecipeOutput output) {
        RecipeOutput conditioned = output.withConditions(new ModLoadedCondition("ae2wtlib"));
        conditioned.accept(id("wireless_universal_terminal/combine_arcane_terminals"),
                new Combine(Ingredient.of(item("thaumicenergistics_ce:wireless_arcane_crafting_terminal")),
                        Ingredient.of(item("thaumicenergistics_modern:wireless_arcane_encoding_terminal")),
                        WTDefinition.of("thaumicenergistics_arcane_crafting"),
                        WTDefinition.of("thaumicenergistics_arcane_encoding")),
                null);
        conditioned.accept(id("wireless_universal_terminal/upgrade_arcane_encoding"),
                new Upgrade(Ingredient.of(item("thaumicenergistics_modern:wireless_arcane_encoding_terminal")),
                        WTDefinition.of("thaumicenergistics_arcane_encoding")),
                null);
    }

    private ArcaneWorkbenchShapedRecipeBuilder arcaneShaped(String name, int vis, String research) {
        return new ArcaneWorkbenchShapedRecipeBuilder(RecipeCategory.MISC, stack(name), items, aspects, vis)
                .gate(gate(research));
    }

    private ArcaneWorkbenchShapelessRecipeBuilder arcaneShapeless(String name, String result, int vis,
            String research) {
        return new ArcaneWorkbenchShapelessRecipeBuilder(RecipeCategory.MISC, stack(result), aspects, vis, items)
                .gate(gate(research));
    }

    private Ingredient auramCrystal() {
        Holder<IAspect> auram = Aspects.resolve(lookup, TTAspects.AURAM);
        return DataComponentIngredient.of(false, TTDataComponents.CRYSTAL_ASPECT.get(),
                new AspectInstance(auram, 1), item("thaumaturge:essentia_crystal"));
    }

    /** 拓展奥术装配室的注魔基材：权杖杖芯 + 银树杖杆 + sceptre 形态的完整法杖。 */
    private Ingredient sceptreWand() {
        WandParts parts = new WandParts(TTWandParts.CAP_THAUMIUM.get(), TTWandParts.ROD_SILVERWOOD.get(), true);
        return DataComponentIngredient.of(false, TTDataComponents.WAND_PARTS.get(), parts,
                item("thaumaturge:wand"));
    }

    private static ResearchGate gate(String entry) {
        return new ResearchGate(ResourceLocation.fromNamespaceAndPath(MOD_ID, entry), Optional.empty(), false);
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, name);
    }

    private static ItemStack stack(String name) {
        return new ItemStack(item(name.contains(":") ? name : MOD_ID + ":" + name));
    }

    private static Ingredient ing(String id) {
        return Ingredient.of(item(id));
    }

    private static Ingredient tag(String id) {
        return Ingredient.of(TagKey.create(Registries.ITEM, ResourceLocation.parse(id)));
    }

    private static Item item(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        Item item = BuiltInRegistries.ITEM.get(key);
        if (item == null || (item == Items.AIR && !key.equals(ResourceLocation.withDefaultNamespace("air")))) {
            throw new IllegalStateException("配方引用了不存在的物品：" + id);
        }
        return item;
    }

    private static AspectAmount aspect(ResourceKey<IAspect> aspect, int amount) {
        return new AspectAmount(aspect, amount);
    }

    private record AspectAmount(ResourceKey<IAspect> aspect, int amount) {}

    private static final AspectAmount AER = aspect(TTAspects.AER, 1);
    private static final AspectAmount AQUA = aspect(TTAspects.AQUA, 1);
    private static final AspectAmount IGNIS = aspect(TTAspects.IGNIS, 1);
    private static final AspectAmount ORDO = aspect(TTAspects.ORDO, 1);
    private static final AspectAmount PERDITIO = aspect(TTAspects.PERDITIO, 1);
    private static final AspectAmount TERRA = aspect(TTAspects.TERRA, 1);
}
