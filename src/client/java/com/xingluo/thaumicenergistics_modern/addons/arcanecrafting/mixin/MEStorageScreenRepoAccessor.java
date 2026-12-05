package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting.mixin;

import appeng.client.gui.me.common.MEStorageScreen;
import appeng.client.gui.me.common.Repo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读终端自己那份网络清单，用来统计网络里存了多少 {@code VisKey}。
 *
 * <p>{@code repo} 是 {@link MEStorageScreen} 的 protected final 字段，AE2 没有给公开读法，
 * 只能开访问器；数据是终端本来就在收的客户端同步量，不额外发包。</p>
 */
@Mixin(MEStorageScreen.class)
public interface MEStorageScreenRepoAccessor {

    @Accessor("repo")
    Repo modern$repo();
}
