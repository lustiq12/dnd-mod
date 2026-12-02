package net.luderspieler.dnd.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;

import net.luderspieler.dnd.DndMod;

@EventBusSubscriber
public record QuickSpellMessage(int eventType, int pressedms) implements CustomPacketPayload {
	public static final Type<QuickSpellMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(DndMod.MODID, "key_quick_spell"));
	public static final StreamCodec<RegistryFriendlyByteBuf, QuickSpellMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, QuickSpellMessage message) -> {
		buffer.writeInt(message.eventType);
		buffer.writeInt(message.pressedms);
	}, (RegistryFriendlyByteBuf buffer) -> new QuickSpellMessage(buffer.readInt(), buffer.readInt()));

	@Override
	public Type<QuickSpellMessage> type() {
		return TYPE;
	}

	public static void handleData(final QuickSpellMessage message, final IPayloadContext context) {
		if (context.flow() == PacketFlow.SERVERBOUND) {
			context.enqueueWork(() -> {
			}).exceptionally(e -> {
				context.connection().disconnect(Component.literal(e.getMessage()));
				return null;
			});
		}
	}

	@SubscribeEvent
	public static void registerMessage(FMLCommonSetupEvent event) {
		DndMod.addNetworkMessage(QuickSpellMessage.TYPE, QuickSpellMessage.STREAM_CODEC, QuickSpellMessage::handleData);
	}
}