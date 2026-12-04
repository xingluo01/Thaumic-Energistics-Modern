package com.xingluo.thaumicenergistics_modern.addons.alchemicalfurnace;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCapabilities;
import com.leclowndu93150.thaumaturge.api.essentia.IEssentiaStorage;
import com.leclowndu93150.thaumaturge.content.essentia.advancedfurnace.BlockEntityAdvancedAlchemicalFurnace;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 荒古炼金炉代理接口的注册入口。
 *
 * <p>方块放在炉体控制器正上方（蓝图上层中心是空格）。它不接 ME 网络、不开界面，
 * 只把两个能力挂在炉体上：物品侧收料直接调控制器的 {@code insertInput}，源质侧只吸收
 * 样板产物回执、不吐出源质。实物源质仍由贴喷嘴的输入总线抽回 ME。</p>
 */
public final class AlchemicalFurnaceInterfaceAddon {

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(ThaumicEnergisticsModern.MOD_ID);
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(ThaumicEnergisticsModern.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ThaumicEnergisticsModern.MOD_ID);

    public static final DeferredBlock<BlockAlchemicalFurnaceInterface> BLOCK =
            BLOCKS.registerBlock(
                    "alchemical_furnace_interface",
                    BlockAlchemicalFurnaceInterface::new,
                    // 完整立方体（cube_all），按实心方块处理：参与面剔除与遮光。
                    BlockBehaviour.Properties.of().strength(2.0F));

    public static final DeferredItem<BlockItem> BLOCK_ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntityAlchemicalFurnaceInterface>>
            BLOCK_ENTITY = BLOCK_ENTITIES.register("alchemical_furnace_interface", () ->
                    BlockEntityType.Builder.of(BlockEntityAlchemicalFurnaceInterface::new, BLOCK.get())
                            .build(null));

    private AlchemicalFurnaceInterfaceAddon() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener(AlchemicalFurnaceInterfaceAddon::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                BLOCK_ENTITY.get(),
                (entity, side) -> new FurnaceInputHandler(entity));
        event.registerBlockEntity(
                EssentiaCapabilities.STORAGE,
                BLOCK_ENTITY.get(),
                (entity, side) -> side == null ? null : new FurnaceReturnStorage(entity));
    }

    /** 控制器正下方的炉体；未成型或方块被拆时返回 {@code null}。 */
    static BlockEntityAdvancedAlchemicalFurnace furnaceOf(BlockEntityAlchemicalFurnaceInterface entity) {
        var level = entity.getLevel();
        if (level == null || level.isClientSide()) {
            return null;
        }
        var below = level.getBlockEntity(entity.getBlockPos().below());
        return below instanceof BlockEntityAdvancedAlchemicalFurnace furnace && furnace.isAssembled()
                ? furnace
                : null;
    }

    /**
     * 源质侧只进不出：样板产物回执在这里被吸收，不进样板供应器返回仓回网。
     *
     * <p>炉体不接受源质注入，所以 {@code insert} 只报一个「已收下」的假象，
     * 真正进入 ME 的源质由输入总线从喷嘴抽。{@code extract} 恒为 0，
     * 免得这条回执链路与输入总线重复记账。</p>
     */
    private record FurnaceReturnStorage(BlockEntityAlchemicalFurnaceInterface entity) implements IEssentiaStorage {

        @Override
        public AspectList contents() {
            return AspectList.EMPTY;
        }

        @Override
        public int insert(net.minecraft.core.Holder<IAspect> aspect, int amount, boolean simulate) {
            // 回执 Absorption：只认成型炉体。数量原样报收，源质实物不会因此进炉，
            // 由输入总线从喷嘴按实际产量抽回 ME。
            return amount > 0 && furnaceOf(entity) != null ? amount : 0;
        }

        @Override
        public int extract(net.minecraft.core.Holder<IAspect> aspect, int amount, boolean simulate) {
            return 0;
        }

        @Override
        public long contentRevision() {
            return 0L;
        }
    }
}
