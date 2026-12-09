package com.xingluo.thaumicenergistics_modern.addons.infusion;

import com.beiwu.thaumicenergistics_ce.block.BlockOccultMonitor;
import com.beiwu.thaumicenergistics_ce.blockentity.occultmonitor.BlockEntityOccultMonitor;
import com.leclowndu93150.thaumaturge.api.casters.ICaster;
import com.xingluo.thaumicenergistics_modern.ThaumicEnergisticsModern;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * 蕴魔观测器：手持法杖右击切换自动注魔。
 *
 * <p>为什么不放在 {@code BlockOccultMonitor.useItemOn} 里：玩家手里拿着东西时，
 * {@code ItemStack.useOn} 先跑，法杖会把这一下当自己的施法吃掉，方块那一层根本轮不到。
 * 方块交互事件在两者之前触发，才是能拿到「手持法杖」的位置。</p>
 *
 * <p>只在服务端处理并取消事件：客户端不取消，否则原版客户端不会把这次右击发给服务端，
 * 开关永远切不动；服务端取消后法杖既不放焦点也不算施法。</p>
 */
@EventBusSubscriber(modid = ThaumicEnergisticsModern.MOD_ID)
public final class OccultMonitorInteractions {

    private OccultMonitorInteractions() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (level.isClientSide()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof ICaster)) {
            return;
        }
        if (!(level.getBlockState(event.getPos()).getBlock() instanceof BlockOccultMonitor)) {
            return;
        }
        if (!(level.getBlockEntity(event.getPos()) instanceof BlockEntityOccultMonitor monitor)
                || !(monitor instanceof AutoInfusionHost host)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Player player = event.getEntity();
        if (host.autoInfusionOwner() == null) {
            host.autoInfusionOwner(player.getUUID());
        }
        boolean enabled = !host.autoInfusionEnabled();
        host.autoInfusionEnabled(enabled);
        monitor.setChanged();
        player.displayClientMessage(Component.translatable(enabled
                ? "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.on"
                : "gui.thaumicenergistics_modern.occult_monitor.auto_infusion.off"), true);
    }
}
