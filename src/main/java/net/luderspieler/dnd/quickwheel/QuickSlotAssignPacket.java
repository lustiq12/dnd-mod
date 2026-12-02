package net.luderspieler.dnd.quickwheel;

import net.luderspieler.dnd.Utils.AbilityUtils;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.Ability;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.spells.SpellChoices;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server. Assigns a spell or ability to a quick slot; an empty id clears the slot. */
public record QuickSlotAssignPacket(String ring, int slot, String id, int grade, String extra) implements CustomPacketPayload {

    public static final Type<QuickSlotAssignPacket> TYPE =
            new Type<>(ResourceLocation.parse("dnd:quick_slot_assign"));

    public static final StreamCodec<FriendlyByteBuf, QuickSlotAssignPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, QuickSlotAssignPacket::ring,
            ByteBufCodecs.INT, QuickSlotAssignPacket::slot,
            ByteBufCodecs.STRING_UTF8, QuickSlotAssignPacket::id,
            ByteBufCodecs.INT, QuickSlotAssignPacket::grade,
            ByteBufCodecs.STRING_UTF8, QuickSlotAssignPacket::extra,
            QuickSlotAssignPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(String ring, int slot, String id, int grade, String extra) {
        ClientPacketDistributor.sendToServer(new QuickSlotAssignPacket(ring, slot, id, grade, extra));
    }

    public static void handle(QuickSlotAssignPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (pkt.slot() < 0 || pkt.slot() >= QuickWheelData.SLOT_COUNT) return;

            boolean spell = QuickWheelData.RING_SPELL.equals(pkt.ring());
            if (!spell && !QuickWheelData.RING_ABILITY.equals(pkt.ring())) return;

            DndModVariables.PlayerVariables vars = player.getData(DndModVariables.PLAYER_VARIABLES);

            QuickWheelData.Slot slot = QuickWheelData.EMPTY;
            if (!pkt.id().isEmpty()) {
                slot = spell ? validateSpell(vars, pkt) : validateAbility(player, pkt);
                if (slot == null) return;
            }

            if (spell) vars.QuickSpells = QuickWheelData.withSlot(vars.QuickSpells, pkt.slot(), slot);
            else vars.QuickAbilities = QuickWheelData.withSlot(vars.QuickAbilities, pkt.slot(), slot);
            vars.markSyncDirty();
        });
    }

    private static QuickWheelData.Slot validateSpell(DndModVariables.PlayerVariables vars, QuickSlotAssignPacket pkt) {
        if (!pkt.id().matches("[A-Z0-9_]{1,64}")) return null;
        if (pkt.grade() < 0 || pkt.grade() > 9) return null;
        if (!QuickWheelData.isPrepared(vars, pkt.id(), pkt.grade())) return null;
        return new QuickWheelData.Slot(pkt.id(), pkt.grade(), SpellChoices.resolve(pkt.id(), pkt.extra()));
    }

    private static QuickWheelData.Slot validateAbility(ServerPlayer player, QuickSlotAssignPacket pkt) {
        if (!pkt.id().matches("[A-Z0-9_]{1,64}") || !pkt.extra().matches("[A-Z0-9_]{0,48}")) return null;
        try {
            Ability ability = Ability.valueOf(pkt.id());
            if (!AbilityUtils.hasAbility(player, ability)) return null;
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new QuickWheelData.Slot(pkt.id(), 0, pkt.extra());
    }
}