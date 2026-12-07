package net.multiskin;

import dev.architectury.registry.registries.DeferredRegister;
import net.minecraft.item.ItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.multiskin.item.ModItems;

public class ModGroups {
    private static final DeferredRegister<ItemGroup> ITEM_GROUPS =
            DeferredRegister.create("multi_skin", RegistryKeys.ITEM_GROUP);

    public static void registerGroups() {
        ITEM_GROUPS.register(Identifier.of(MultiSkinMod.MOD_ID, "multi_skin"), () -> FabricItemGroup.builder()
                .icon(() -> new ItemStack(ModItems.CRUTCH.get()))
                .displayName(Text.translatable("group.multi-skin.multiskin_mod"))
                .entries((displayContext, entries) -> entries.add(ModItems.CRUTCH.get()))
                .build());
        ITEM_GROUPS.register();
        MultiSkinMod.LOGGER.info("Registering Groups For " + MultiSkinMod.MOD_ID);
    }
}
