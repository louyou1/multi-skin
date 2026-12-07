package net.multiskin.neoforge;

import net.multiskin.MultiSkinMod;
import net.multiskin.MultiSkinModClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod("multi_skin")
public final class MultiSkinNeoForge {
    public MultiSkinNeoForge() {
        MultiSkinMod.initialize();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            MultiSkinModClient.initialize();
        }
    }
}
