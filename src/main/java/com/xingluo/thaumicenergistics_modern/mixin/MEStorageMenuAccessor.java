package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.api.networking.energy.IEnergySource;
import appeng.api.storage.MEStorage;
import appeng.menu.me.common.MEStorageMenu;
import appeng.menu.me.common.IncrementalUpdateHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * {@link MEStorageMenu} 把 {@code storage} 与 {@code energySource} 声明为 {@code protected final}，
 * 只有子类能直读。本仓需要从结果槽（非子类）拿到这两个值来驱动网络补货，
 * 因此生成一对公开读取器。
 */
@Mixin(value = MEStorageMenu.class, remap = false)
public interface MEStorageMenuAccessor {

    @Accessor("storage")
    MEStorage modern$storage();

    @Accessor("energySource")
    IEnergySource modern$energySource();

    /**
     * 增量更新器。奥术编码终端切模式会重建界面、换一个新的物品列表（{@code Repo}），
     * 而服务端只发增量，新列表永远收不到内容——需要拿它重置成「全量」再补一次。
     */
    @Accessor("updateHelper")
    IncrementalUpdateHelper modern$updateHelper();
}
