package com.xingluo.thaumicenergistics_modern.addons.alchemyprovider;

/**
 * 供应器的链路费用账本：退掉「已在取料时付过、却又要再付一次」的那部分。
 *
 * <p>ME 炼金无线连接器在 {@code takeForLink} 取料时按单位付费；机器拒收的余量进连接端缓冲，
 * 推回供应器时 {@code insertFromLink} 又按单位收一次。退的就是这一份。</p>
 */
public interface EssentiaLinkLedger {

    /** 退回 {@code units} 个单位对应的 AE；只补预留，不凭空造电。 */
    void modern$refundLink(int units);
}
