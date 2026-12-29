package com.tosak.sombra;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

public class Poderes {
    private static class Dados {
        Entity preso; double dist; int laser; long proximoLaser; boolean voando; long furiaAte, proximaFuria;
        double yAnterior = Double.NaN, dyAnterior; long pousouEm = -999, proximoImpacto;
        Vec3 posAnterior; double velocidade; int cortesRestantes, corteTimer; long proximoCortes; Entity alvoCorte; Vec3 pontoCorte;
    }
    private static final UUID FORCA = UUID.fromString("2f0f6c1e-9c1a-4d5b-8a2e-5b7d1c3e9a40");
    private static final Map<UUID, Dados> DADOS = new HashMap<>();

    static void acao(ServerPlayer p, int acao) {
        Dados d = DADOS.computeIfAbsent(p.getUUID(), k -> new Dados());
        if (acao == Rede.SOLTAR) { soltar(p, d, false); return; }
        if (acao == Rede.POUSAR) { pousar(p, d); return; }
        if (acao == Rede.IMPACTO) { impacto(p, d); return; }
        if (!SombraMod.usando(p) || p.isSpectator()) return;
        switch (acao) {
            case Rede.PEGAR -> pegar(p, d);
            case Rede.LANCAR -> soltar(p, d, true);
            case Rede.VOAR -> { d.voando = true; p.getAbilities().mayfly = true; Rede.avisar(p, 1); }
            case Rede.FURIA -> {
                long agora = p.level().getGameTime();
                if (agora < d.proximaFuria) { aviso(p, "Força sombria em " + ((d.proximaFuria - agora + 19) / 20) + "s"); return; }
                d.furiaAte = agora + 2400; // 2 min
                d.proximaFuria = d.furiaAte + 7200; // 6 min depois de acabar
                aviso(p, "Força sombria: +10 por 2 minutos");
                som(p, SoundEvents.WARDEN_ROAR);
            }
            case Rede.ROMPER -> romper(p, d);
            case Rede.CORTES -> cortes(p, d);
            case Rede.LASER -> {
                long agora = p.level().getGameTime();
                if (d.laser > 0) return;
                if (agora < d.proximoLaser) { aviso(p, "Laser em " + ((d.proximoLaser - agora + 19) / 20) + "s"); return; }
                d.proximoLaser = agora + 160;
                d.laser = 60; // 20 ticks canalizando + 40 de disparo
                som(p, SoundEvents.WARDEN_SONIC_CHARGE);
                Rede.avisar(p, 2);
            }
        }
    }

    private static void pegar(ServerPlayer p, Dados d) {
        soltar(p, d, false);
        Vec3 olho = p.getEyePosition(), fim = olho.add(p.getLookAngle().scale(32));
        BlockHitResult bloco = p.level().clip(new ClipContext(olho, fim, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        Vec3 ate = bloco.getType() == HitResult.Type.MISS ? fim : bloco.getLocation();
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(p.level(), p, olho, ate,
                p.getBoundingBox().expandTowards(ate.subtract(olho)).inflate(1),
                e -> !e.isSpectator() && e.isPickable() && !(e instanceof ServerPlayer o && !p.canHarmPlayer(o)));
        if (ent != null) {
            d.preso = ent.getEntity();
            d.preso.stopRiding();
        } else if (bloco.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = bloco.getBlockPos();
            BlockState estado = p.level().getBlockState(pos);
            if (!p.mayBuild() || !p.level().mayInteract(p, pos) || estado.hasBlockEntity()
                    || estado.getDestroySpeed(p.level(), pos) < 0) return;
            FallingBlockEntity caindo = FallingBlockEntity.fall(p.serverLevel(), pos, estado);
            caindo.setNoGravity(true);
            d.preso = caindo;
        } else return;
        d.dist = Math.max(3, Math.min(16, p.distanceTo(d.preso)));
        Rede.avisar(p, 3);
    }

    private static void soltar(ServerPlayer p, Dados d, boolean lancar) {
        Entity e = d.preso;
        if (e == null) return;
        d.preso = null;
        e.setNoGravity(false);
        if (lancar) {
            e.setDeltaMovement(p.getLookAngle().scale(2.8));
            som(p, SoundEvents.WARDEN_ATTACK_IMPACT);
        } else e.setDeltaMovement(Vec3.ZERO);
        e.hurtMarked = true;
        Rede.avisar(p, 4);
    }

    private static void pousar(ServerPlayer p, Dados d) {
        if (!d.voando) return;
        d.voando = false;
        d.pousouEm = p.level().getGameTime();
        if (!p.isCreative() && !p.isSpectator()) p.getAbilities().mayfly = false;
        p.resetFallDistance();
        Rede.avisar(p, 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || !(ev.player instanceof ServerPlayer p)) return;
        Dados d = DADOS.get(p.getUUID());
        if (d == null) return;
        var ataque = p.getAttribute(Attributes.ATTACK_DAMAGE);
        boolean furia = SombraMod.usando(p) && p.level().getGameTime() < d.furiaAte;
        if (furia && ataque.getModifier(FORCA) == null)
            ataque.addTransientModifier(new AttributeModifier(FORCA, "Forca sombria", 10, AttributeModifier.Operation.ADDITION));
        else if (!furia && ataque.getModifier(FORCA) != null) ataque.removeModifier(FORCA);
        if (!SombraMod.usando(p) || !p.isAlive()) {
            soltar(p, d, false);
            pousar(p, d);
            d.laser = 0;
            return;
        }
        if (d.voando) p.resetFallDistance();
        if (!Double.isNaN(d.yAnterior)) d.dyAnterior = p.getY() - d.yAnterior;
        d.yAnterior = p.getY();
        if (d.posAnterior != null) d.velocidade = p.position().distanceTo(d.posAnterior);
        d.posAnterior = p.position();
        if (d.cortesRestantes > 0 && --d.corteTimer <= 0) {
            aplicarCorte(p, d);
            d.cortesRestantes--;
            d.corteTimer = 6;
        }

        if (d.preso != null) {
            if (!d.preso.isAlive() || d.preso.level() != p.level()) { d.preso = null; Rede.avisar(p, 4); }
            else {
                Vec3 alvo = p.getEyePosition().add(p.getLookAngle().scale(d.dist)).subtract(0, d.preso.getBbHeight() / 2, 0);
                d.preso.setDeltaMovement(alvo.subtract(d.preso.position()).scale(0.4));
                d.preso.hurtMarked = true;
                d.preso.resetFallDistance();
                if (d.preso instanceof FallingBlockEntity f) f.time = 1;
                p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, d.preso.getX(), d.preso.getY() + d.preso.getBbHeight() / 2,
                        d.preso.getZ(), 3, 0.4, 0.4, 0.4, 0.01);
            }
        }

        if (d.laser > 0) {
            d.laser--;
            if (d.laser == 39) som(p, SoundEvents.WARDEN_SONIC_BOOM);
            if (d.laser < 40) disparar(p, d.laser % 10 == 9); // 4 golpes de 5 = 20
        }
    }

    private static void disparar(ServerPlayer p, boolean golpe) {
        ServerLevel m = p.serverLevel();
        Vec3 olho = p.getEyePosition();
        Vec3 fim = m.clip(new ClipContext(olho, olho.add(p.getLookAngle().scale(48)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        m.sendParticles(ParticleTypes.SQUID_INK, fim.x, fim.y, fim.z, 8, 0.3, 0.3, 0.3, 0.05);
        if (!golpe) return;
        for (LivingEntity e : m.getEntitiesOfClass(LivingEntity.class, new AABB(olho, fim).inflate(1.5),
                e -> e != p && e.isAlive() && !p.isAlliedTo(e))) {
            if (e.getBoundingBox().inflate(0.7).clip(olho, fim).isPresent()) {
                e.invulnerableTime = 0;
                e.hurt(m.damageSources().indirectMagic(p, p), 5F);
            }
        }
    }

    /** Mergulho voando direto no chão: impacto que quebra blocos e empurra quem estiver perto. */
    private static void impacto(ServerPlayer p, Dados d) {
        long agora = p.level().getGameTime();
        if (agora < d.proximoImpacto) return;
        if (!d.voando && agora - d.pousouEm > 10) return;
        double queda = -d.dyAnterior;
        if (queda < 0.45) return;
        d.proximoImpacto = agora + 20;
        ServerLevel m = p.serverLevel();
        double forca = Math.min(2.6, queda);
        int raio = (int) Math.round(1.5 + forca * 1.4);
        BlockPos centro = p.blockPosition().below();
        if (p.mayBuild()) {
            for (BlockPos pos : BlockPos.betweenClosed(centro.offset(-raio, -2, -raio), centro.offset(raio, 0, raio))) {
                double dist = Math.sqrt(pos.distSqr(centro));
                if (dist > raio + 0.5) continue;
                BlockState estado = m.getBlockState(pos);
                if (estado.isAir() || estado.hasBlockEntity()) continue;
                float dureza = estado.getDestroySpeed(m, pos);
                if (dureza < 0 || dureza > 50) continue;
                m.destroyBlock(pos.immutable(), true, p);
            }
        }
        for (LivingEntity e : m.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(raio + 3),
                e -> e != p && e.isAlive())) {
            Vec3 empurrao = e.position().subtract(p.position());
            double dist = Math.max(0.5, empurrao.length());
            e.setDeltaMovement(empurrao.normalize().scale(forca * 3.5 / dist).add(0, 0.45, 0));
            e.hurtMarked = true;
            e.hurt(m.damageSources().playerAttack(p), (float) (4 + forca * 5));
        }
        m.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.3, p.getZ(), 3, 1, 0.3, 1, 0);
        m.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 0.5, p.getZ(), 60, raio * 0.6, 0.5, raio * 0.6, 0.12);
        som(p, SoundEvents.GENERIC_EXPLODE);
        som(p, SoundEvents.ANVIL_LAND);
        p.resetFallDistance();
    }

    /** Voando na velocidade do som segurando o botão direito: quebra tudo pela frente. */
    private static void romper(ServerPlayer p, Dados d) {
        if (!d.voando || d.velocidade < 1.2 || !p.mayBuild()) return;
        ServerLevel m = p.serverLevel();
        Vec3 centro = p.getEyePosition().add(p.getLookAngle().scale(2.6));
        BlockPos meio = BlockPos.containing(centro);
        int raio = 3;
        for (BlockPos pos : BlockPos.betweenClosed(meio.offset(-raio, -raio, -raio), meio.offset(raio, raio, raio))) {
            if (Vec3.atCenterOf(pos).distanceTo(centro) > 2.6) continue;
            BlockState estado = m.getBlockState(pos);
            if (estado.isAir() || estado.hasBlockEntity()) continue;
            float dureza = estado.getDestroySpeed(m, pos);
            if (dureza < 0) continue;
            m.destroyBlock(pos.immutable(), false, p);
        }
        m.sendParticles(ParticleTypes.SQUID_INK, centro.x, centro.y, centro.z, 6, 1, 1, 1, 0.05);
    }

    /** CTRL + botão direito sem voar: estende a mão e lança 5 cortes no ar no alvo mirado. */
    private static void cortes(ServerPlayer p, Dados d) {
        if (d.voando) return;
        long agora = p.level().getGameTime();
        if (agora < d.proximoCortes) { aviso(p, "Cortes em " + ((d.proximoCortes - agora + 19) / 20) + "s"); return; }
        d.proximoCortes = agora + 80;
        Vec3 olho = p.getEyePosition(), fim = olho.add(p.getLookAngle().scale(32));
        BlockHitResult bloco = p.level().clip(new ClipContext(olho, fim, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        Vec3 ate = bloco.getType() == HitResult.Type.MISS ? fim : bloco.getLocation();
        EntityHitResult ent = ProjectileUtil.getEntityHitResult(p.level(), p, olho, ate,
                p.getBoundingBox().expandTowards(ate.subtract(olho)).inflate(1),
                e -> !e.isSpectator() && e.isPickable() && !(e instanceof ServerPlayer o && !p.canHarmPlayer(o)));
        d.alvoCorte = ent != null ? ent.getEntity() : null;
        d.pontoCorte = ate;
        d.cortesRestantes = 5;
        d.corteTimer = 0;
        Rede.avisar(p, 6);
        som(p, SoundEvents.PLAYER_ATTACK_SWEEP);
    }

    private static void aplicarCorte(ServerPlayer p, Dados d) {
        ServerLevel m = p.serverLevel();
        Vec3 pos = d.alvoCorte != null && d.alvoCorte.isAlive()
                ? d.alvoCorte.position().add(0, d.alvoCorte.getBbHeight() / 2, 0) : d.pontoCorte;
        if (pos == null) return;
        if (d.alvoCorte instanceof LivingEntity alvo && alvo.isAlive()) {
            alvo.invulnerableTime = 0;
            alvo.hurt(m.damageSources().indirectMagic(p, p), 7F);
        } else {
            for (LivingEntity e : m.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(1.6),
                    e -> e != p && e.isAlive() && !p.isAlliedTo(e))) {
                e.invulnerableTime = 0;
                e.hurt(m.damageSources().indirectMagic(p, p), 7F);
            }
        }
        Rede.efeito(p, 7, pos);
        m.sendParticles(ParticleTypes.SQUID_INK, pos.x, pos.y, pos.z, 14, 0.7, 0.7, 0.7, 0.08);
        som(p, SoundEvents.PLAYER_ATTACK_SWEEP);
    }

    private static void aviso(ServerPlayer p, String s) { p.displayClientMessage(Component.literal(s), true); }

    private static void som(ServerPlayer p, SoundEvent s) {
        p.level().playSound(null, p.blockPosition(), s, SoundSource.PLAYERS, 1.5F, 0.7F);
    }

    @SubscribeEvent
    public static void parar(ServerStoppedEvent e) { DADOS.clear(); }
}
