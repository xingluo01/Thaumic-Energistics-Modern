package com.xingluo.thaumicenergistics_modern.mixin;

import appeng.client.gui.me.common.Repo;
import appeng.menu.me.common.GridInventoryEntry;
import com.google.common.collect.BiMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读取物品列表的全部条目。
 *
 * <p>奥术编码终端切模式会重建界面，而 {@code MEStorageScreen} 在构造器里新建一个 {@code Repo}，
 * 新列表在服务端补发全量之前是空的——那一帧物品会整体消失。重建时把旧列表的条目直接灌进新列表，
 * 就能把这一帧抹掉；服务端的全量随后到达会整体替换，不会重复。</p>
 */
@Mixin(Repo.class)
public interface RepoAccessor {

    @Accessor("entries")
    BiMap<Long, GridInventoryEntry> modern$entries();
}
