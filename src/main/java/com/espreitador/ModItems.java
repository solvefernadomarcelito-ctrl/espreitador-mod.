package com.espreitador;

import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, Espreitador.MODID);

    public static final RegistryObject<Item> ESPREITADOR_SPAWN_EGG = ITEMS.register("espreitador_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ESPREITADOR, 0x151515, 0x8B0000, new Item.Properties()));
}
