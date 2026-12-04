package com.xingluo.thaumicenergistics_modern.essentia;

/**
 * 源质手势与普通物品点击的分界。
 *
 * <p>空罐子、空安瓿还没有源质，按普通物品走 AE2 的存取；只有装着源质的容器
 * 才需要「右键存放」约定，避免整叠满安瓿被左键或 shift+滚轮当普通物品塞进网络。
 * 本模组的手势层与上游源质终端的接管判据共用这一条规则。
 */
public final class EssentiaGesturePolicy {

    private EssentiaGesturePolicy() {}

    /** @return true 表示这次点击由源质手势接走，不放给 AE2 的普通物品路径。 */
    public static boolean interceptsPlainItemClick(boolean supportedContainer, boolean hasEssentia) {
        return supportedContainer && hasEssentia;
    }

    /**
     * 容器还能不能装下这一味源质。
     *
     * <p>{@code capacity} 取容器自己的容量上限：安瓿是整瓶 10，其余容器由能力报告。
     * {@code compatible} 为 false 表示容器装着别的要素或过滤器不收这一味，此时不能再灌。</p>
     */
    public static boolean canFill(int capacity, int stored, boolean compatible) {
        return capacity > 0 && compatible && stored < capacity;
    }
}
