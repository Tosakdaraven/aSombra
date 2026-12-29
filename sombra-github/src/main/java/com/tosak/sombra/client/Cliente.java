package com.tosak.sombra.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.tosak.sombra.Rede;
import com.tosak.sombra.SombraMod;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.lwjgl.glfw.GLFW;

import java.util.*;

@Mod.EventBusSubscriber(modid = SombraMod.ID, value = Dist.CLIENT)
public class Cliente {
    private static final Set<Integer> VOANDO = new HashSet<>(), MOVENDO = new HashSet<>();
    private static final Map<Integer, Integer> LASER = new HashMap<>(); // id -> ticks restantes
    private static final Map<Integer, Integer> CORTES = new HashMap<>();
    private static final List<double[]> EFEITO_CORTE = new ArrayList<>(); // x,y,z,nascimento,semente
    private static int relogio;
    private static final Map<String, String> TOCANDO = new HashMap<>();
    private static boolean voo, pulava, segurava, turbo;
    private static int toque, passo, prazo;
    private static boolean wAntes, usoAntes;
    private static double velYAnterior;
    private static final Map<Integer, float[]> INCLINACAO = new HashMap<>();
    private static final Set<Integer> INCLINADOS = new HashSet<>();
    private static final Map<Integer, Integer> OCUPADO = new HashMap<>();

    public static void estado(int id, int tipo, double x, double y, double z) {
        switch (tipo) {
            case 0 -> VOANDO.remove(id);
            case 1 -> VOANDO.add(id);
            case 2 -> LASER.put(id, 60);
            case 3 -> MOVENDO.add(id);
            case 4 -> MOVENDO.remove(id);
            case 6 -> CORTES.put(id, 36);
            case 7 -> EFEITO_CORTE.add(new double[]{x, y, z, relogio, Math.random() * Math.PI * 2});
        }
    }

    @SuppressWarnings("unchecked")
    private static void tocar(AbstractClientPlayer p, ResourceLocation camada, String nome) {
        String chave = p.getUUID() + camada.getPath();
        var dados = PlayerAnimationAccess.getPlayerAssociatedData(p);
        var c = (ModifierLayer<IAnimation>) dados.get(camada);
        if (c == null) return;
        if (Objects.equals(TOCANDO.get(chave), nome) && (nome == null || c.getAnimation() != null)) return;
        if (nome == null) { c.setAnimation(null); TOCANDO.remove(chave); return; }
        var anim = PlayerAnimationRegistry.getAnimation(Registro.id(nome));
        if (anim != null) { c.setAnimation(new KeyframeAnimationPlayer(anim)); TOCANDO.put(chave, nome); }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer eu = mc.player;
        if (eu == null || mc.level == null) {
            VOANDO.clear(); MOVENDO.clear(); LASER.clear(); CORTES.clear(); EFEITO_CORTE.clear(); TOCANDO.clear(); voo = false; segurava = false;
            return;
        }
        if (mc.isPaused()) return;
        relogio++;
        boolean veste = SombraMod.usando(eu);

        // telecinesia e laser
        boolean segura = veste && mc.screen == null && Registro.TELE.isDown();
        if (segura != segurava) Rede.enviar(segura ? Rede.PEGAR : Rede.SOLTAR);
        segurava = segura;
        while (Registro.LASER.consumeClick()) if (veste) Rede.enviar(Rede.LASER);

        // código: W, botão direito, B (até 2 s entre cada)
        boolean w = mc.screen == null && mc.options.keyUp.isDown(), uso = mc.screen == null && mc.options.keyUse.isDown();
        long janela = mc.getWindow().getWindow();
        boolean ctrl = InputConstants.isKeyDown(janela, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputConstants.isKeyDown(janela, GLFW.GLFW_KEY_RIGHT_CONTROL);
        if (veste && !voo && ctrl && uso && !usoAntes) Rede.enviar(Rede.CORTES);
        boolean b = false;
        while (Registro.FURIA.consumeClick()) b = true;
        if (prazo > 0 && --prazo == 0) passo = 0;
        if (passo == 2 && b) { if (veste) Rede.enviar(Rede.FURIA); passo = 0; }
        else if (passo == 1 && uso && !usoAntes) { passo = 2; prazo = 40; }
        else if (w && !wAntes && passo < 2) { passo = 1; prazo = 40; }
        wAntes = w;
        usoAntes = uso;

        // voo: espaço duas vezes liga e desliga
        boolean pula = mc.screen == null && eu.input.jumping;
        if (toque > 0) toque--;
        if (veste && pula && !pulava) {
            if (toque > 0) {
                voo = !voo;
                Rede.enviar(voo ? Rede.VOAR : Rede.POUSAR);
                if (voo) eu.setDeltaMovement(0, 0.6, 0);
                toque = 0;
            } else toque = 8;
        }
        pulava = pula;
        boolean sonico = voo && eu.input.forwardImpulse > 0
                && (mc.options.keySprint.isDown() || eu.isSprinting());
        if (voo && eu.onGround() && velYAnterior < -0.45) Rede.enviar(Rede.IMPACTO);
        if (voo && (!veste || !eu.isAlive() || (eu.onGround() && !pula && !sonico))) {
            voo = false;
            Rede.enviar(Rede.POUSAR);
        }
        if (voo) {
            if (eu.getAbilities().flying) { eu.getAbilities().flying = false; eu.onUpdateAbilities(); }
            boolean anda = eu.input.forwardImpulse > 0;
            boolean rapido = anda && (mc.options.keySprint.isDown() || eu.isSprinting());
            Vec3 alvo = anda ? eu.getLookAngle().scale(rapido ? 2.6 : 0.8) : new Vec3(0, pula ? 0.35 : eu.isShiftKeyDown() ? -0.35 : 0, 0);
            boolean fluido = eu.isInWater() || eu.isInLava();
            eu.setDeltaMovement(eu.getDeltaMovement().lerp(alvo, fluido ? 0.65 : 0.3));
            if (rapido) eu.setOnGround(false); // na velocidade sonica nao pousa nem anda no chao
            if (rapido && !turbo) { // barreira do som
                eu.playSound(SoundEvents.GENERIC_EXPLODE, 2F, 1.4F);
                eu.playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 1.2F);
                Vec3 frente = eu.getEyePosition().subtract(eu.getLookAngle().scale(2.5));
                mc.level.addParticle(ParticleTypes.SONIC_BOOM, frente.x, frente.y, frente.z, 0, 0, 0);
                Vec3 v = eu.getLookAngle(), x = v.cross(new Vec3(0, 1, 0)).normalize(), y = x.cross(v);
                for (int i = 0; i < 48; i++) {
                    double a = Math.PI * 2 * i / 48;
                    Vec3 dir = x.scale(Math.cos(a)).add(y.scale(Math.sin(a)));
                    mc.level.addParticle(ParticleTypes.CLOUD, frente.x + dir.x * 2, frente.y + dir.y * 2, frente.z + dir.z * 2,
                            dir.x * 0.6, dir.y * 0.6, dir.z * 0.6);
                }
            }
            boolean rompendo = rapido && mc.screen == null && mc.options.keyUse.isDown();
            if (rompendo) Rede.enviar(Rede.ROMPER);
            eu.noPhysics = rompendo;
            turbo = rapido;
            if (turbo) mc.level.addParticle(ParticleTypes.CLOUD, eu.getX(), eu.getY() + 0.5, eu.getZ(), 0, 0, 0);
        } else { turbo = false; eu.noPhysics = false; }

        for (AbstractClientPlayer p : mc.level.players()) {
            boolean usa = SombraMod.usando(p);
            boolean voa = usa && VOANDO.contains(p.getId());
            boolean rapido = Math.abs(p.getX() - p.xo) + Math.abs(p.getZ() - p.zo) > 0.25;
            int laser = LASER.getOrDefault(p.getId(), 0);
            if (p.swinging || p.isUsingItem()) OCUPADO.put(p.getId(), 8);
            else OCUPADO.computeIfPresent(p.getId(), (k, t) -> t > 1 ? t - 1 : null);
            boolean ocupado = OCUPADO.containsKey(p.getId());
            boolean andando = Math.abs(p.getX() - p.xo) + Math.abs(p.getZ() - p.zo) > 0.01;
            String voando = p == eu ? (turbo ? "turbo" : eu.input.forwardImpulse > 0 ? "voar" : "pairar")
                    : rapido ? "voar" : "pairar";
            // corpo acompanha o olhar: olhando pra cima sobe de pe, pra baixo mergulha de cabeca
            float[] inc = INCLINACAO.computeIfAbsent(p.getId(), k -> new float[2]);
            inc[0] = inc[1];
            boolean avancando = p == eu ? (voo && eu.input.forwardImpulse > 0)
                    : voa && Math.abs(p.getX() - p.xo) + Math.abs(p.getZ() - p.zo) + Math.abs(p.getY() - p.yo) > 0.25;
            float alvoInc = voa && avancando ? Mth.clamp(p.getXRot(), -90, 90) : 0;
            inc[1] += (alvoInc - inc[1]) * 0.25F;
            tocar(p, Registro.CONTORCER, usa && !voa ? (ocupado || andando ? "contorcer_livre" : "contorcer") : null);
            tocar(p, Registro.VOO, voa ? (ocupado ? voando + "_livre" : voando) : null);
            tocar(p, Registro.ACAO, laser > 0 ? "laser" : CORTES.containsKey(p.getId()) || MOVENDO.contains(p.getId()) ? "mover" : null);
            if (usa && !p.isInvisible() && !(p == eu && mc.options.getCameraType().isFirstPerson())) {
                var r = p.getRandom();
                for (int i = 0; i < 2; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    mc.level.addParticle(i == 0 ? ParticleTypes.SMOKE : ParticleTypes.SQUID_INK,
                            p.getX() + Math.cos(a) * 0.6, p.getY() + r.nextDouble() * 1.6, p.getZ() + Math.sin(a) * 0.6, 0, 0.03, 0);
                }
            }
        }
        velYAnterior = eu.getDeltaMovement().y;
        LASER.replaceAll((id, t) -> t - 1);
        LASER.values().removeIf(t -> t <= 0);
        CORTES.replaceAll((id, t) -> t - 1);
        CORTES.values().removeIf(t -> t <= 0);
        EFEITO_CORTE.removeIf(e -> relogio - e[3] > 9);
    }

    @SubscribeEvent
    public static void antesDeDesenhar(RenderPlayerEvent.Pre ev) {
        Player p = ev.getEntity();
        float[] inc = INCLINACAO.get(p.getId());
        if (inc == null) return;
        float ang = Mth.lerp(ev.getPartialTick(), inc[0], inc[1]);
        if (Math.abs(ang) < 1) return;
        float yaw = Mth.rotLerp(ev.getPartialTick(), p.yBodyRotO, p.yBodyRot);
        PoseStack pose = ev.getPoseStack();
        pose.pushPose();
        pose.translate(0, 0.9, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(ang));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -0.9, 0);
        INCLINADOS.add(p.getId());
    }

    @SubscribeEvent
    public static void depoisDeDesenhar(RenderPlayerEvent.Post ev) {
        if (INCLINADOS.remove(ev.getEntity().getId())) ev.getPoseStack().popPose();
    }

    // botão direito com a telecinesia ativa lança o que está preso
    @SubscribeEvent
    public static void clique(InputEvent.InteractionKeyMappingTriggered e) {
        LocalPlayer eu = Minecraft.getInstance().player;
        if (e.isUseItem() && eu != null && MOVENDO.contains(eu.getId())) {
            Rede.enviar(Rede.LANCAR);
            e.setSwingHand(false);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void desenhar(RenderLevelStageEvent ev) {
        if (ev.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || (LASER.isEmpty() && EFEITO_CORTE.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = ev.getPartialTick();
        Vec3 cam = ev.getCamera().getPosition();
        var buffer = mc.renderBuffers().bufferSource();
        RenderType tipo = RenderType.entityTranslucent(Registro.id("textures/armor/branco.png"));
        LASER.forEach((id, t) -> {
            if (!(mc.level.getEntity(id) instanceof AbstractClientPlayer p)) return;
            Vec3 olho = p.getEyePosition(pt), v = p.getViewVector(pt);
            Vec3 ini = olho.add(v.scale(0.9)).subtract(0, 0.35, 0);
            Vec3 fim = mc.level.clip(new ClipContext(olho, olho.add(v.scale(48)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            Vec3 d = fim.subtract(ini);
            PoseStack pose = ev.getPoseStack();
            pose.pushPose();
            pose.translate(ini.x - cam.x, ini.y - cam.y, ini.z - cam.z);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(d.x, d.z)));
            pose.mulPose(Axis.XP.rotation((float) -Math.atan2(d.y, Math.hypot(d.x, d.z))));
            VertexConsumer vc = buffer.getBuffer(tipo);
            if (t > 40) { // canalizando: esfera negra crescendo nas mãos
                float s = (60 - t) / 20F * 0.35F;
                caixa(vc, pose, s, -s, s, 0, 0, 0, 255);
            } else {
                float pulso = 1 + 0.12F * (float) Math.sin((t - pt) * 2);
                float len = (float) d.length();
                caixa(vc, pose, 0.42F * pulso, 0, len, 0, 0, 0, 110);
                caixa(vc, pose, 0.22F * pulso, 0, len, 0, 0, 0, 255);
            }
            pose.popPose();
        });
        // cortes no ar: laminas pretas no alvo
        VertexConsumer vc2 = buffer.getBuffer(tipo);
        for (double[] e : EFEITO_CORTE) {
            float idade = (relogio - (float) e[3] + pt) / 9F;
            if (idade < 0 || idade > 1) continue;
            float escala = (float) Math.sin(Math.PI * idade);
            int alfa = (int) (255 * (1 - idade * 0.6));
            PoseStack pose = ev.getPoseStack();
            pose.pushPose();
            pose.translate(e[0] - cam.x, e[1] - cam.y, e[2] - cam.z);
            pose.mulPose(Axis.YP.rotation((float) e[4]));
            pose.mulPose(Axis.ZP.rotationDegrees(-35));
            float comp = 1.5F * escala, larg = 0.16F * escala;
            quad(vc2, pose, -comp, 0, 0, -comp * 0.4F, larg, 0, comp * 0.4F, larg, 0, comp, 0, 0, 0, 0, 0, alfa);
            quad(vc2, pose, -comp, 0, 0, comp * 0.4F, larg, 0, -comp * 0.4F, larg, 0, comp, 0, 0, 0, 0, 0, alfa);
            pose.popPose();
        }
        buffer.endBatch(tipo);
    }

    private static void quad(VertexConsumer vc, PoseStack pose, float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4, int r, int g, int b, int a) {
        v(vc, pose, x1, y1, z1, r, g, b, a); v(vc, pose, x2, y2, z2, r, g, b, a);
        v(vc, pose, x3, y3, z3, r, g, b, a); v(vc, pose, x4, y4, z4, r, g, b, a);
    }

    /** Caixa ao longo do eixo Z, de z0 a z1, com meia largura s. */
    private static void caixa(VertexConsumer vc, PoseStack pose, float s, float z0, float z1, int r, int g, int b, int a) {
        float[][] c = {{-s, -s}, {s, -s}, {s, s}, {-s, s}};
        for (int i = 0; i < 4; i++) {
            float[] u = c[i], w = c[(i + 1) % 4];
            v(vc, pose, u[0], u[1], z0, r, g, b, a); v(vc, pose, w[0], w[1], z0, r, g, b, a);
            v(vc, pose, w[0], w[1], z1, r, g, b, a); v(vc, pose, u[0], u[1], z1, r, g, b, a);
            v(vc, pose, w[0], w[1], z0, r, g, b, a); v(vc, pose, u[0], u[1], z0, r, g, b, a);
            v(vc, pose, u[0], u[1], z1, r, g, b, a); v(vc, pose, w[0], w[1], z1, r, g, b, a);
        }
        for (float z : new float[]{z0, z1}) {
            for (float[] q : c) v(vc, pose, q[0], q[1], z, r, g, b, a);
            for (int i = 3; i >= 0; i--) v(vc, pose, c[i][0], c[i][1], z, r, g, b, a);
        }
    }

    private static void v(VertexConsumer vc, PoseStack pose, float x, float y, float z, int r, int g, int b, int a) {
        vc.vertex(pose.last().pose(), x, y, z).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(15728880).normal(pose.last().normal(), 0, 1, 0).endVertex();
    }
}
