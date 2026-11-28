package com.xingluo.thaumicenergistics_modern.addons.arcanecrafting;

/**
 * 奥术合成终端付费源的持久化落点。TECE 2.7.6 只把模式写进玩家 NBT，
 * 三个宿主（部件 / 独立无线 / AE2WTLib 无线）各自实现本接口后，
 * 模式跟随宿主而不是跟随玩家。缺省按法杖优先。
 */
public interface ArcanePaymentPreference {

    /** true = 先用水晶槽的整颗晶体；false = 让法杖要素按 2:1 顶。 */
    boolean crystalFirst();

    /** 翻转并持久化；菜单的 GUI 同步字段随后跟上。 */
    void setCrystalFirst(boolean value);
}
