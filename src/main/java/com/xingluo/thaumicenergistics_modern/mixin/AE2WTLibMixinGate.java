package com.xingluo.thaumicenergistics_modern.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * AE2WTLib 是可选依赖。缺失时它提供的父类不可解析，指向 TECE 无线终端宿主的 mixin
 * 若强行应用会因父类缺失而拖垮整个 mixin 阶段。
 *
 * <p>这里在配置装载阶段探测 ae2wtlib 的锚点类，探测不到就把整份配置的 mixin 全部跳过。
 * 用类文件资源判断而非 {@code Class.forName}：后者即使 {@code initialize=false} 也会解析父类，
 * 会让 {@code Item} 在 mixin 配置准备前被加载，导致 Architectury 的 Item mixin 崩溃。</p>
 */
public final class AE2WTLibMixinGate implements IMixinConfigPlugin {

    /** ae2wtlib 的 {@code ItemWT}：无线终端宿主链路的顶层锚点。 */
    private static final String ANCHOR = "de.mari_023.ae2wtlib.api.terminal.ItemWT";

    private static boolean present;

    @Override
    public void onLoad(String mixinPackage) {
        present = classPresent(ANCHOR);
    }

    private static boolean classPresent(String binaryName) {
        String resource = binaryName.replace('.', '/') + ".class";
        return AE2WTLibMixinGate.class.getClassLoader().getResource(resource) != null;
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
