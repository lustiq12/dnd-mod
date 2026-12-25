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

public record CastSpellPacket(String spellId, int level, String choice) implements CustomPacketPayload {

    public static final Type<CastSpellPacket> TYPE =
            new Type<>(ResourceLocation.parse("dnd:cast_spell"));

    public static final StreamCodec<FriendlyByteBuf, CastSpellPacket> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, CastSpellPacket::spellId,
                    ByteBufCodecs.INT,         CastSpellPacket::level,
                    ByteBufCodecs.STRING_UTF8, CastSpellPacket::choice,
                    CastSpellPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void send(String spell, int grade) {
        send(spell, grade, "");
    }

    public static void send(String spell, int grade, String choice) {
        ClientPacketDistributor.sendToServer(new CastSpellPacket(spell, grade, choice));
    }

    /** Server-side handler */
    public static void handle(CastSpellPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            if (KnockoutManager.isKnocked(player)) return;

            DndModVariables.PlayerVariables vars = player.getData(DndModVariables.PLAYER_VARIABLES);
            int level = pkt.level();

            // 1. Validierung: Ist der Zauber vorbereitet?
            String prepared = level == 0 ? vars.PreparedCantrips : levelVar(vars, level);
            if (prepared == null || !prepared.contains(pkt.spellId())) return;

            // 2. Psionic Sorcery pays Sorcery Points instead of a slot; cantrips are free
            boolean psionic = level > 0 && AbilityUtils.hasAbility(player, Ability.PSIONIC_SORCERY)
                    && AbilityDataUtils.getBool(vars, "PSIONIC_SORCERY_on")
                    && SubclassSpellRegistry.isAlwaysPrepared(vars, pkt.spellId());
            if (psionic && !player.isCreative()) {
                if (!ResourceManager.spend(player, ResourceManager.ResourcePool.SORCERY_POINTS, level)) {
                    player.displayClientMessage(Component.literal("§cNot enough Sorcery Points!"), true);
                    return;
                }
            } else if (level > 0 && !player.isCreative()) {
                String slots = vars.Spellslots != null ? vars.Spellslots.replace("\"", "") : "000000000";
                int slotIndex = level - 1;
                int slotCount = slots.length() > slotIndex ? slots.charAt(slotIndex) - '0' : 0;
                if (slotCount < 1) {
                    player.displayClientMessage(Component.literal("§cNo Grade " + level + " spell slots left!"), true);
                    return;
                }
                char[] arr = slots.toCharArray();

                arr[slotIndex] = (char) ('0' + (slotCount - 1));
                vars.Spellslots = new String(arr);
                vars.markSyncDirty();
            }

            // Store the validated spell option for the cast methods to read
            String choice = SpellChoices.resolve(pkt.spellId(), pkt.choice());
            if (choice.isEmpty()) GeneralDataUtils.remove(vars, SpellChoices.DATA_KEY);
            else GeneralDataUtils.set(vars, SpellChoices.DATA_KEY, choice);
            vars.markSyncDirty();

            // 3. Ausführung - erst NACH erfolgreicher Validierung
            boolean tides = WildMagic.consumeTides(player, level);
            Vec3 origin = player.position();
            CastSpellProcedure.execute(player, pkt.spellId(), level);
            if (!vars.TargetingMode) SpellVisuals.onSelfCast(player, pkt.spellId(), origin);
            WildMagic.onSpellCast(player, level, tides);

            // Targeting spells finish on click; their metamagic flags are cleared in resetTargeting
            if (!vars.TargetingMode) SpellCasterHelper.clearRemainingMetamagicFlags(player);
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