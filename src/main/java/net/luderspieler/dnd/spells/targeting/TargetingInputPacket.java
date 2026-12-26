package net.luderspieler.dnd.spells.targeting;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: a click while a spell is waiting for its target. */
public record TargetingInputPacket(boolean cancel) implements CustomPacketPayload {

    public static final Type<TargetingInputPacket> TYPE =
            new Type<>(ResourceLocation.parse("dnd:targeting_input"));

    public static final StreamCodec<FriendlyByteBuf, TargetingInputPacket> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, TargetingInputPacket::cancel, TargetingInputPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(boolean cancel) {
        ClientPacketDistributor.sendToServer(new TargetingInputPacket(cancel));
    }

    public static void handle(TargetingInputPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) TargetingEvents.handleInput(player, pkt.cancel());
        });
    }
}