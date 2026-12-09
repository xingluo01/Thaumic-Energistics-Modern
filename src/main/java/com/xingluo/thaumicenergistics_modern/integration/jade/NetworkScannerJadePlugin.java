package com.xingluo.thaumicenergistics_modern.integration.jade;

import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.networkscanner.BlockEntityNetworkScanner;
import com.xingluo.thaumicenergistics_modern.addons.networkscanner.BlockNetworkScanner;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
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
 * 网络扫描器的 Jade 读数：这台机器替谁在学、已经学了多少。
 *
 * <p>扫描器没有界面，右键也不出声，这两行是它唯一能表达自身状态的地方。
 * 人数与计数都在服务端算好塞进 serverData，客户端只做排版。</p>
 */
@WailaPlugin
public final class NetworkScannerJadePlugin implements IWailaPlugin {

    private static final ResourceLocation UID = ThaumicEnergisticsModern.id("network_scanner");

    private static final String TAG_OWNER = "modern_scanner_owner";

    private static final String TAG_LEARNED = "modern_scanner_learned";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new ScannerDataProvider(), BlockEntityNetworkScanner.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new ScannerBodyProvider(), BlockNetworkScanner.class);
    }

    private static final class ScannerDataProvider implements IServerDataProvider<BlockAccessor> {

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof BlockEntityNetworkScanner scanner)) {
                return;
            }
            data.putString(TAG_OWNER, scanner.ownerName());
            data.putLong(TAG_LEARNED, scanner.knownItemCount(owner(accessor, scanner)));
        }

        /** 计数要把绑定玩家自己扫过的物品也算进来，所以得先按 UUID 找到他（离线就按本机名单算）。 */
        private static @Nullable ServerPlayer owner(BlockAccessor accessor, BlockEntityNetworkScanner scanner) {
            UUID id = scanner.ownerId();
            if (id == null || !(accessor.getLevel() instanceof ServerLevel level)) {
                return null;
            }
            return level.getServer().getPlayerList().getPlayer(id);
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    /** 两行固定顺序：第一行绑定玩家，第二行已了解知识物品数。 */
    private static final class ScannerBodyProvider implements IBlockComponentProvider {

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            String owner = data.getString(TAG_OWNER);
            Component ownerText = owner.isEmpty()
                    ? Component.translatable("gui.thaumicenergistics_modern.network_scanner.jade.unbound")
                    : Component.literal(owner);
            tooltip.add(Component.translatable(
                    "gui.thaumicenergistics_modern.network_scanner.jade.owner", ownerText));
            tooltip.add(Component.translatable(
                    "gui.thaumicenergistics_modern.network_scanner.jade.learned", data.getLong(TAG_LEARNED)));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
