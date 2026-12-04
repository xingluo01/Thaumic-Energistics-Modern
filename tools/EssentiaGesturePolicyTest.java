package com.xingluo.thaumicenergistics_modern.essentia;

/**
 * 源质手势拦截判据的真值表。用普通 Java 入口运行，避免给源集引入测试框架依赖。
 */
public final class EssentiaGesturePolicyTest {

    private EssentiaGesturePolicyTest() {}

    public static void main(String[] args) {
        check(true, true, true, "装着源质的容器仍应由手势接管");
        check(true, false, false, "空罐子/空安瓿按普通物品存取");
        check(false, true, false, "不支持的容器不应被接管");
        check(false, false, false, "空手不应被接管");
        checkFill(10, 0, true, true, "空安瓿可灌装");
        checkFill(10, 10, true, false, "满安瓿不可再灌");
        checkFill(250, 100, true, true, "半满罐子按剩余容量可灌");
        checkFill(250, 250, true, false, "满罐子不可再灌");
        checkFill(250, 0, false, false, "装着别味源质的容器不可混装");
        checkFill(0, 0, true, false, "容量为零的容器不可灌");
        System.out.println("EssentiaGesturePolicy truth table: PASS");
    }

    private static void check(boolean supported, boolean hasEssentia, boolean expected, String label) {
        boolean actual = EssentiaGesturePolicy.interceptsPlainItemClick(supported, hasEssentia);
        if (actual != expected) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void checkFill(int capacity, int stored, boolean compatible, boolean expected, String label) {
        boolean actual = EssentiaGesturePolicy.canFill(capacity, stored, compatible);
        if (actual != expected) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
