package net.luderspieler.dnd.rests;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server. Only accepted once after a finished short rest. */
public record SpendHitDicePacket(int count) implements CustomPacketPayload {

    public static final Type<SpendHitDicePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("dnd", "spend_hit_dice"));

    public static final StreamCodec<FriendlyByteBuf, SpendHitDicePacket> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, SpendHitDicePacket::count,
                    SpendHitDicePacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(int count) {
        ClientPacketDistributor.sendToServer(new SpendHitDicePacket(count));
    }

    public static void handle(SpendHitDicePacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (!ShortRestManager.consumeHitDicePending(player)) return;
            HitDice.spend(player, pkt.count());
        });
    }
}