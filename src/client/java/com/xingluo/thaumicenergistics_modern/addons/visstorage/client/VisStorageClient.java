package com.xingluo.thaumicenergistics_modern.addons.visstorage.client;

import appeng.api.client.AEKeyRendering;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKey;
import com.xingluo.thaumicenergistics_modern.addons.visstorage.VisKeyType;

/** 灵气 Key 的客户端渲染注册。 */
public final class VisStorageClient {

    private VisStorageClient() {}

    public static void register() {
        AEKeyRendering.register(VisKeyType.INSTANCE, VisKey.class, new VisKeyRenderHandler());
    }
}
