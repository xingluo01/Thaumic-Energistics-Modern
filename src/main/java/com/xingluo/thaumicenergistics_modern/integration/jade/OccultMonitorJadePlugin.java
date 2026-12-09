package com.xingluo.thaumicenergistics_modern.integration.jade;

import com.beiwu.thaumicenergistics_ce.block.BlockOccultMonitor;
import com.beiwu.thaumicenergistics_ce.blockentity.occultmonitor.BlockEntityOccultMonitor;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import com.xingluo.thaumicenergistics_modern.addons.infusion.AutoInfusionController;
import com.xingluo.thaumicenergistics_modern.addons.infusion.AutoInfusionHost;
import java.util.Locale;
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
 * 蕴魔观测器的 Jade 读数：自动注魔现在停在哪种状态。
 *
 * <p>观测器没有 GUI，开关与失败原因只显示在动作条那一下，之后就看不见了。这里把服务端算出的
 * {@link AutoInfusionController.Status} 挂到 Jade 上，静止时也能看出是「等源质」「发起者离线」
 * 还是「未开启」。</p>
 *
 * <p>Jade 是可选依赖，本类只在 Jade 存在时被它的注解扫描加载。</p>
 */
@WailaPlugin
public final class OccultMonitorJadePlugin implements IWailaPlugin {

    private static final ResourceLocation UID = ThaumicEnergisticsModern.id("occult_monitor");

    private static final String TAG_ENABLED = "modern_auto_infusion_enabled";

    private static final String TAG_STATUS = "modern_auto_infusion_status";

    private static final String TAG_OWNER = "modern_auto_infusion_owner";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new StatusDataProvider(), BlockEntityOccultMonitor.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new StatusBodyProvider(), BlockOccultMonitor.class);
    }

    /** 服务端把开关与状态塞进 serverData，客户端只做排版。 */
    private static final class StatusDataProvider implements IServerDataProvider<BlockAccessor> {

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof BlockEntityOccultMonitor monitor)) {
                return;
            }
            boolean enabled = monitor instanceof AutoInfusionHost host && host.autoInfusionEnabled();
            data.putBoolean(TAG_ENABLED, enabled);
            data.putString(TAG_STATUS, AutoInfusionController.statusOf(monitor).name());
            data.putString(TAG_OWNER, ownerName(monitor, accessor));
        }

        /** 绑定玩家只在服务端解析：在线的直接用名字，离线的退回 UUID，免得每个 tick 去查档案库。 */
        private static String ownerName(BlockEntityOccultMonitor monitor, BlockAccessor accessor) {
            if (!(monitor instanceof AutoInfusionHost host)) {
                return "";
            }
            UUID owner = host.autoInfusionOwner();
            if (owner == null) {
                return "";
            }
            if (accessor.getLevel() instanceof ServerLevel level) {
                ServerPlayer online = level.getServer().getPlayerList().getPlayer(owner);
                if (online != null) {
                    return online.getGameProfile().getName();
                }
            }
            return owner.toString();
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    /** 一行状态文本；未开启也显示，方便玩家知道这里有开关。 */
    private static final class StatusBodyProvider implements IBlockComponentProvider {

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            String owner = data.getString(TAG_OWNER);
            tooltip.add(Component.translatable(
                    "gui.thaumicenergistics_modern.occult_monitor.jade.owner",
                    owner.isEmpty()
                            ? Component.translatable("gui.thaumicenergistics_modern.occult_monitor.jade.owner.none")
                            : Component.literal(owner)));
            if (!data.getBoolean(TAG_ENABLED)) {
                tooltip.add(Component.translatable(
                        "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.line",
                        Component.translatable(
                                "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.status.disabled")));
                tooltip.add(Component.translatable(
                        "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.hint"));
                return;
            }
            Component status = statusText(data.getString(TAG_STATUS));
            if (status == null) {
                return;
            }
            tooltip.add(Component.translatable(
                    "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.line", status));
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private static @Nullable Component statusText(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        return Component.translatable(
                "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.status."
                        + raw.toLowerCase(Locale.ROOT));
    }
}
