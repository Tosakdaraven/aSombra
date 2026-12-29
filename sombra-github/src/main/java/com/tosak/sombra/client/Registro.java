package com.tosak.sombra.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.tosak.sombra.SombraMod;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = SombraMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class Registro {
    static final KeyMapping TELE = tecla("telecinesia", GLFW.GLFW_KEY_G);
    static final KeyMapping FURIA = tecla("furia", GLFW.GLFW_KEY_B);
    static final KeyMapping LASER = tecla("laser", GLFW.GLFW_KEY_H);
    static final ResourceLocation CONTORCER = id("contorcer"), VOO = id("voo"), ACAO = id("acao");

    static ResourceLocation id(String s) { return new ResourceLocation(SombraMod.ID, s); }

    private static KeyMapping tecla(String nome, int k) {
        return new KeyMapping("key.sombra." + nome, InputConstants.Type.KEYSYM, k, "key.categories.sombra");
    }

    @SubscribeEvent
    public static void teclas(RegisterKeyMappingsEvent e) { e.register(TELE); e.register(LASER); e.register(FURIA); }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            int prioridade = 1000;
            for (ResourceLocation camada : new ResourceLocation[]{CONTORCER, VOO, ACAO}) {
                PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(camada, prioridade, p -> new ModifierLayer<IAnimation>());
                prioridade += 100;
            }
        });
    }

    @SubscribeEvent
    public static void modelos(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(ArmaduraLayer.LOCAL, ArmaduraLayer::criar);
    }

    @SubscribeEvent
    public static void camadas(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            PlayerRenderer r = e.getSkin(skin);
            if (r != null) r.addLayer(new ArmaduraLayer(r, e.getEntityModels().bakeLayer(ArmaduraLayer.LOCAL)));
        }
    }
}
