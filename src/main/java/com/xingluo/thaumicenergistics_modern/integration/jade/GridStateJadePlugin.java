package com.xingluo.thaumicenergistics_modern.integration.jade;

import appeng.api.networking.IGridNode;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.beiwu.thaumicenergistics_ce.block.BlockEssentiaVibrationChamber;
import com.beiwu.thaumicenergistics_ce.block.BlockGachaBox;
import com.beiwu.thaumicenergistics_ce.blockentity.gachabox.BlockEntityGachaBox;
import com.beiwu.thaumicenergistics_ce.blockentity.vibrationchamber.BlockEntityEssentiaVibrationChamber;
import com.beiwu.thaumicenergistics_ce.integration.jade.JadeGridState;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * 给神秘能源那两台「联网但没有网络状态行」的方块补一条连接状态。
 *
 * <p>AE2 的 Jade 兼容层把读取半边挂在 {@code AEBaseBlockEntity} 上、绘制半边挂在
 * {@code AEBaseEntityBlock} 上；神秘能源自己的方块都继承 {@code ThEBaseEntityBlock}，
 * 拿不到绘制那一半，所以整行都不出现。它自己的 {@code ThEJadePlugin} 只给装配室、
 * 注入供应器、观测器写了 {@code GridState}；源质供应器另有一支
 * {@code AlchemyProviderTooltipRegistrationMixin} 注入 AE2 的 {@code TooltipProviders}
 * 补了功率与网格状态，所以这里只管剩下的源质振动室与扭蛋箱，别和那两支重复。</p>
 *
 * <p>数据仍写神秘能源自己的 {@code GridState} 标签、文字与配色直接借它的
 * {@link JadeGridState}（就是 AE2 的「设备在线／缺频道」那套），所以不需要新翻译键。</p>
 */
@WailaPlugin
public final class GridStateJadePlugin implements IWailaPlugin {

    private static final ResourceLocation UID = ThaumicEnergisticsModern.id("tece_grid_state");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new StateDataProvider(), BlockEntityEssentiaVibrationChamber.class);
        registration.registerBlockDataProvider(new StateDataProvider(), BlockEntityGachaBox.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new StateBodyProvider(), BlockEssentiaVibrationChamber.class);
        registration.registerBlockComponent(new StateBodyProvider(), BlockGachaBox.class);
    }

    private static final class StateDataProvider implements IServerDataProvider<BlockAccessor> {

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof IGridConnectedBlockEntity host)) {
                return;
            }
            IGridNode node = host.getActionableNode();
            data.putByte(JadeGridState.TAG, (byte) state(node).ordinal());
        }

        /** 与神秘能源 {@code JadeGridState.of} 同一套判定，只是那个方法是包内可见，这里直接取枚举。 */
        private static JadeGridState state(IGridNode node) {
            if (node == null || !node.isPowered()) {
                return JadeGridState.OFFLINE;
            }
            if (!node.hasGridBooted()) {
                return JadeGridState.BOOTING;
            }
            if (!node.meetsChannelRequirements()) {
                return JadeGridState.MISSING_CHANNEL;
            }
            return JadeGridState.ONLINE;
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private static final class StateBodyProvider implements IBlockComponentProvider {

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(JadeGridState.TAG)) {
                return;
            }
            JadeGridState state = JadeGridState.read(data);
            tooltip.add(state.label().copy().withStyle(state.colour()));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
