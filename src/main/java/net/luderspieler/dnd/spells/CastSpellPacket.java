package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.Utils.AbilityUtils;
import net.luderspieler.dnd.Utils.GeneralDataUtils;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.Ability;
import net.luderspieler.dnd.character.registrys.SubclassSpellRegistry;
import net.luderspieler.dnd.knockout.KnockoutManager;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.resources.ResourceManager;
import net.luderspieler.dnd.spells.targeting.SpellCasterHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CastSpellPacket(String spellId, int level, String choice, boolean quick) implements CustomPacketPayload {

    public static final Type<CastSpellPacket> TYPE =
            new Type<>(ResourceLocation.parse("dnd:cast_spell"));

    public static final StreamCodec<FriendlyByteBuf, CastSpellPacket> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, CastSpellPacket::spellId,
                    ByteBufCodecs.INT,         CastSpellPacket::level,
                    ByteBufCodecs.STRING_UTF8, CastSpellPacket::choice,
                    ByteBufCodecs.BOOL,        CastSpellPacket::quick,
                    CastSpellPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(String spell, int grade, String choice) {
        ClientPacketDistributor.sendToServer(new CastSpellPacket(spell, grade, choice, false));
    }

    public static void sendQuick(String spell, int grade, String choice) {
        ClientPacketDistributor.sendToServer(new CastSpellPacket(spell, grade, choice, true));
    }

    public static void handle(CastSpellPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (KnockoutManager.isKnocked(player)) return;

            DndModVariables.PlayerVariables vars = player.getData(DndModVariables.PLAYER_VARIABLES);
            int level = pkt.level();

            String prepared = level == 0 ? vars.PreparedCantrips : levelVar(vars, level);
            if (prepared == null || !prepared.contains(pkt.spellId())) return;

            // A new cast replaces one that is still being aimed
            if (vars.TargetingMode) SpellCasterHelper.resetTargeting(player);

            boolean psionic = level > 0 && AbilityUtils.hasAbility(player, Ability.PSIONIC_SORCERY)
                    && AbilityDataUtils.getBool(vars, "PSIONIC_SORCERY_on")
                    && SubclassSpellRegistry.isAlwaysPrepared(vars, pkt.spellId());
            if (!SpellCost.prepare(player, level, psionic)) return;

            String choice = SpellChoices.resolve(pkt.spellId(), pkt.choice());
            if (choice.isEmpty()) GeneralDataUtils.remove(vars, SpellChoices.DATA_KEY);
            else GeneralDataUtils.set(vars, SpellChoices.DATA_KEY, choice);
            vars.markSyncDirty();

            SpellRegistry.start(player, pkt.spellId(), pkt.quick());
        });
    }

    private static String levelVar(DndModVariables.PlayerVariables v, int level) {
        return switch (level) {
            case 1 -> v.PreparedSpellsLVL1; case 2 -> v.PreparedSpellsLVL2;
            case 3 -> v.PreparedSpellsLVL3; case 4 -> v.PreparedSpellsLVL4;
            case 5 -> v.PreparedSpellsLVL5; case 6 -> v.PreparedSpellsLVL6;
            case 7 -> v.PreparedSpellsLVL7; case 8 -> v.PreparedSpellsLVL8;
            case 9 -> v.PreparedSpellsLVL9; default -> "";
        };
    }
}