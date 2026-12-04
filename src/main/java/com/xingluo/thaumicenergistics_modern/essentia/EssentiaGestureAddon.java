package com.xingluo.thaumicenergistics_modern.essentia;

import com.xingluo.thaumicenergistics_modern.essentia.network.EssentiaDepositRequest;
import com.xingluo.thaumicenergistics_modern.essentia.network.EssentiaFillRequest;
import com.xingluo.thaumicenergistics_modern.essentia.network.EssentiaTakePhialRequest;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * 源质公共手势的接线入口：只注册三个「任意终端都能收」的请求包。
 *
 * <p>客户端手势层（{@code EssentiaGestures}）按同一套键位发出这三个包；
 * 接收方只认 {@code MEStorageMenu} 且排除 TECE 自家的源质终端（它们走上游那套）。</p>
 */
public final class EssentiaGestureAddon {

    /** 与本模组其它网络包共用一条通道，版本号取同一个值。 */
    private static final String PAYLOAD_VERSION = "1";

    private EssentiaGestureAddon() {}

    public static void register(IEventBus bus) {
        bus.addListener(EssentiaGestureAddon::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PAYLOAD_VERSION);
        registrar.playToServer(EssentiaFillRequest.TYPE, EssentiaFillRequest.CODEC,
                (payload, context) -> payload.handle(context.player()));
        registrar.playToServer(EssentiaDepositRequest.TYPE, EssentiaDepositRequest.CODEC,
                (payload, context) -> payload.handle(context.player()));
        registrar.playToServer(EssentiaTakePhialRequest.TYPE, EssentiaTakePhialRequest.CODEC,
                (payload, context) -> payload.handle(context.player()));
    }
}
