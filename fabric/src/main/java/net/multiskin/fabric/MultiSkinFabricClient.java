package net.multiskin.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.multiskin.MultiSkinModClient;

public final class MultiSkinFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MultiSkinModClient.initialize();
    }
}
