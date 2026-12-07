package net.multiskin.item;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.multiskin.MultiSkinMod;
import net.minecraft.item.Item;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class ModItems {
    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create("multi_skin", RegistryKeys.ITEM);

    public static final RegistrySupplier<Item> CRUTCH =
            ITEMS.register(Identifier.of(MultiSkinMod.MOD_ID, "crutch"),
                    () -> new Item(new Item.Settings().maxCount(1)));

    public static void registerModItems() {
        ITEMS.register();
        MultiSkinMod.LOGGER.info("Registering Mod Items For " + MultiSkinMod.MOD_ID);
    }
}