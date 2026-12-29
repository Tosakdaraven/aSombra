package com.tosak.sombra;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(SombraMod.ID)
public class SombraMod {
    public static final String ID = "sombra";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> PEITORAL = ITEMS.register("peitoral", PeitoralItem::new);

    public SombraMod() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(PEITORAL);
        });
        Rede.registrar();
        MinecraftForge.EVENT_BUS.register(Poderes.class);
        MinecraftForge.EVENT_BUS.addListener((LivingFallEvent e) -> {
            if (usando(e.getEntity())) e.setCanceled(true);
        });
    }

    public static boolean usando(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.CHEST).is(PEITORAL.get());
    }
}
