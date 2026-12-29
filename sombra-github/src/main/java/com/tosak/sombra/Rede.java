package com.tosak.sombra;

import com.tosak.sombra.client.Cliente;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class Rede {
    public static final int PEGAR = 0, SOLTAR = 1, LANCAR = 2, LASER = 3, VOAR = 4, POUSAR = 5, FURIA = 6, IMPACTO = 7;
    private static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SombraMod.ID, "rede"), () -> "1", "1"::equals, "1"::equals);

    public record Acao(int acao) {}
    public record Estado(int id, int tipo) {}

    static void registrar() {
        CANAL.registerMessage(0, Acao.class, (m, b) -> b.writeByte(m.acao()), b -> new Acao(b.readByte()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null) Poderes.acao(p, m.acao());
            });
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CANAL.registerMessage(1, Estado.class, (m, b) -> { b.writeVarInt(m.id()); b.writeByte(m.tipo()); },
                b -> new Estado(b.readVarInt(), b.readByte()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Cliente.estado(m.id(), m.tipo())));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void enviar(int acao) { CANAL.sendToServer(new Acao(acao)); }

    static void avisar(ServerPlayer p, int tipo) {
        CANAL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new Estado(p.getId(), tipo));
    }
}
