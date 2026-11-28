package com.xingluo.thaumicenergistics_modern.integration.jei;

import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JEI 集成的安全入口。主模组可以无条件调用 {@link #init()}。
 *
 * <p>本类刻意不出现任何 JEI 类型（方法签名、字段、继承关系里都没有），
 * 因为 JEI 是可选前置，专用服务端或没装 JEI 的客户端仍能加载本类。
 * 只有确认 JEI 已安装，才会触碰带 JEI 类型的类。
 *
 * <p>真正的配方转移处理器注册由 JEI 自己扫描 {@code @JeiPlugin} 的
 * {@link ArcaneEncodingJeiPlugin} 完成；本方法只负责安全门与预热。
 */
public final class ModernJeiPlugin {

    private static final Logger LOG = LoggerFactory.getLogger("thaumicenergistics_modern.jei");
    private static final String JEI_MOD_ID = "jei";

    private ModernJeiPlugin() {}

    /**
     * 初始化 JEI 集成。无 JEI 时直接返回，不加载任何 JEI 类型。
     *
     * <p>调用方式：在主模组构造器（或通用初始化阶段）里调用一次即可，
     * 例如 {@code ModernJeiPlugin.init();}。
     */
    public static void init() {
        if (!ModList.get().isLoaded(JEI_MOD_ID)) {
            LOG.info("JEI 未安装，跳过奥术编码配方转移集成。");
            return;
        }

        // 走到这里 JEI 一定在，才允许解析带 JEI 类型的类。
        // 预热奥术工作台配方类型并打印 UID，便于确认和 Thaumaturge 的分类一致。
        LOG.info("JEI 已安装，奥术编码配方转移可用：{}", ArcaneJeiRecipeType.arcane().getUid());
    }
}
