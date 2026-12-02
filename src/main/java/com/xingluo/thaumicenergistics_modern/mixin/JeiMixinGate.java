package com.xingluo.thaumicenergistics_modern.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * JEI 是可选前置。缺 JEI 时上游 TECE 的转移处理器类仍能被定位，但它的接口签名含 JEI 类型，
 * 强行应用 mixin 会在准备阶段抛 {@code NoClassDefFoundError}。这里按锚点类资源探测，
 * 没装 JEI 就把整份配置跳过。
 */
public final class JeiMixinGate implements IMixinConfigPlugin {

    private static final String ANCHOR = "mezz.jei.api.recipe.transfer.IRecipeTransferHandler";

    private static boolean present;

    @Override
    public void onLoad(String mixinPackage) {
        present = JeiMixinGate.class.getClassLoader().getResource(ANCHOR.replace('.', '/') + ".class") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return present;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        // 不做跨配置目标聚合
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // 无需预处理
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // 无需后处理
    }
}
