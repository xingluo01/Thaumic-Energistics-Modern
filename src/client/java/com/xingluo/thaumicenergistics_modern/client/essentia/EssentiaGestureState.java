package com.xingluo.thaumicenergistics_modern.client.essentia;

/**
 * 「这次点击已被源质手势吃掉」的界面级标记。
 *
 * <p>原版把一次点击拆成两段：光标为空时动作在 {@code mouseClicked} 里直接发出；
 * 光标非空时 {@code mouseClicked} 只进入「准备快速合成」状态，真正的
 * {@code slotClicked} 落在 {@code mouseReleased}。只拦按下那一段的话，
 * 源质手势发完包、手指抬起时 AE2 仍会把光标上的罐子当普通物品收进网络，
 * 表现为物品手势与源质手势同时生效。释放时要靠这个标记把后半段也吃掉。</p>
 */
public interface EssentiaGestureState {

    /** 源质手势已经处理过这次按下。 */
    void modern$markClickHandled();

    /** 每次按下先复位：上一次的标记只能活到那一次释放。 */
    void modern$resetClickHandled();

    /** 取走并清空标记：释放时只消费一次。 */
    boolean modern$takeClickHandled();
}
