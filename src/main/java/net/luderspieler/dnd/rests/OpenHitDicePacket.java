package net.luderspieler.dnd.rests;

import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client. Opens the hit dice screen after a finished short rest. */
public record OpenHitDicePacket(int dice, int healPerDie) implements CustomPacketPayload {

    public static final Type<OpenHitDicePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("dnd", "open_hit_dice"));

    public static final StreamCodec<FriendlyByteBuf, OpenHitDicePacket> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, OpenHitDicePacket::dice,
                    ByteBufCodecs.INT, OpenHitDicePacket::healPerDie,
                    OpenHitDicePacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(OpenHitDicePacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() ->
                Minecraft.getInstance().setScreen(new HitDiceScreen(pkt.dice(), pkt.healPerDie())));
    }
}