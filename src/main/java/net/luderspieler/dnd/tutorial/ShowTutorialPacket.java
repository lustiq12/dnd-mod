package net.luderspieler.dnd.tutorial;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client. */
public record ShowTutorialPacket(String id) implements CustomPacketPayload {

    public static final Type<ShowTutorialPacket> TYPE =
            new Type<>(ResourceLocation.parse("dnd:show_tutorial"));

    public static final StreamCodec<FriendlyByteBuf, ShowTutorialPacket> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ShowTutorialPacket::id, ShowTutorialPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ShowTutorialPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Tutorial tutorial = Tutorial.fromName(pkt.id());
            if (tutorial != null) TutorialOverlay.show(tutorial);
        });
    }
}