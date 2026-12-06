package net.luderspieler.dnd.rests;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server. Sent by the "Short Rest" button on the character sheet. */
public record BeginShortRestPacket() implements CustomPacketPayload {

    public static final Type<BeginShortRestPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("dnd", "begin_short_rest"));

    public static final StreamCodec<FriendlyByteBuf, BeginShortRestPacket> CODEC =
            StreamCodec.unit(new BeginShortRestPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send() {
        ClientPacketDistributor.sendToServer(new BeginShortRestPacket());
    }

    public static void handle(BeginShortRestPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) ShortRestManager.start(player);
        });
    }
}