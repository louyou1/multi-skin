package net.multiskin.fabric;

import net.fabricmc.api.ModInitializer;
import net.multiskin.MultiSkinMod;

public final class MultiSkinFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        MultiSkinMod.initialize();
    }
}
