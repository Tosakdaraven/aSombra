package com.tosak.sombra.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tosak.sombra.SombraMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

public class ArmaduraLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    static final ModelLayerLocation LOCAL = new ModelLayerLocation(Registro.id("armadura"), "main");
    private final HumanoidModel<AbstractClientPlayer> modelo;

    ArmaduraLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> pai, ModelPart raiz) {
        super(pai);
        modelo = new HumanoidModel<>(raiz);
    }

    private static void peca(PartDefinition pai, String nome, float x, float y, float z, int w, int h, int d, int u, int v) {
        pai.addOrReplaceChild(nome, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.ZERO);
    }

    static LayerDefinition criar() {
        MeshDefinition malha = HumanoidModel.createMesh(new CubeDeformation(0.45F), 0);
        PartDefinition raiz = malha.getRoot();
        PartDefinition corpo = raiz.getChild("body");
        peca(corpo, "placa", -4, 0.5F, -3.6F, 8, 5, 1, 0, 32);
        peca(corpo, "nucleo", -1, 2, -4.2F, 2, 2, 1, 56, 48);
        peca(corpo, "cinto", -4.5F, 9.5F, -3, 9, 2, 6, 0, 40);
        peca(corpo, "costas", -3, 1, 2.3F, 6, 7, 1, 24, 32);
        for (boolean direito : new boolean[]{true, false}) {
            String lado = direito ? "right" : "left";
            PartDefinition braco = raiz.getChild(lado + "_arm");
            float x = direito ? -4 : -2;
            peca(braco, "ombreira", x, -3.2F, -3, 6, 3, 6, 32, 40);
            peca(braco, "espinho", direito ? -3.5F : 1.5F, -6, -1, 2, 3, 2, 0, 50);
            peca(braco, "manopla", direito ? -3.6F : -1.4F, 5.5F, -2.6F, 5, 4, 5, 10, 50);
            PartDefinition perna = raiz.getChild(lado + "_leg");
            peca(perna, "joelheira", -1.5F, 4, -3.2F, 3, 3, 1, 32, 50);
            peca(perna, "bota", -2.5F, 8, -3, 5, 4, 6, 32, 54);
        }
        return LayerDefinition.create(malha, 64, 64);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int luz, AbstractClientPlayer p,
                       float a, float b, float parcial, float c, float d, float e) {
        if (!SombraMod.usando(p) || p.isInvisible()) return;
        getParentModel().copyPropertiesTo(modelo);
        modelo.head.visible = false;
        modelo.hat.visible = false;
        modelo.renderToBuffer(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(Registro.id("textures/armor/sombra.png"))),
                luz, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
    }
}
