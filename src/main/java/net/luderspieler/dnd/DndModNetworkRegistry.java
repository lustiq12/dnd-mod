package net.luderspieler.dnd;

import net.luderspieler.dnd.character.AbilitysAndFeats.ActivateAbilityPacket;
import net.luderspieler.dnd.character.network.CharacterCreationPacket;
import net.luderspieler.dnd.character.network.KeepCharacterPacket;
import net.luderspieler.dnd.character.network.OpenCreationGuiPacket;
import net.luderspieler.dnd.character.choices.ExecuteChoicePacket;
import net.luderspieler.dnd.network.CoinBagScrollPacket;
import net.luderspieler.dnd.npc.network.ChooseNpcDialogOptionPacket;
import net.luderspieler.dnd.npc.network.CloseNpcDialogPacket;
import net.luderspieler.dnd.npc.network.EndNpcDialogPacket;
import net.luderspieler.dnd.npc.network.OpenNpcDialogPacket;
import net.luderspieler.dnd.quickwheel.QuickSlotAssignPacket;
import net.luderspieler.dnd.rests.*;
import net.luderspieler.dnd.spells.CastSpellPacket;
import net.luderspieler.dnd.spells.PrepareSpellsPacket;
import net.luderspieler.dnd.spells.targeting.TargetingInputPacket;
import net.luderspieler.dnd.tutorial.ShowTutorialPacket;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Call DndModNetworkRegistry.register(modEventBus) from your main mod constructor.
 *
 * ProficiencyCheckProcedure is annotated with @EventBusSubscriber so it
 * registers itself automatically — do NOT add it here.
 */
public class DndModNetworkRegistry {

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(DndModNetworkRegistry::onRegisterPayloads);
    }

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("1");

        // ── Client → Server ───────────────────────────────────────────────────
        reg.playToServer(
                CharacterCreationPacket.TYPE,
                CharacterCreationPacket.CODEC,
                CharacterCreationPacket::handle);

        reg.playToServer(
                KeepCharacterPacket.TYPE,
                KeepCharacterPacket.CODEC,
                KeepCharacterPacket::handle);

        reg.playToServer(
                CastSpellPacket.TYPE,
                CastSpellPacket.CODEC,
                CastSpellPacket::handle);

        reg.playToServer(
                PrepareSpellsPacket.TYPE,
                PrepareSpellsPacket.CODEC,
                PrepareSpellsPacket::handle);

        reg.playToServer(
                TargetingInputPacket.TYPE,
                TargetingInputPacket.CODEC,
                TargetingInputPacket::handle);

        reg.playToServer(
                ExecuteChoicePacket.TYPE,
                ExecuteChoicePacket.CODEC,
                ExecuteChoicePacket::handle);

        reg.playToServer(
                ActivateAbilityPacket.TYPE,
                ActivateAbilityPacket.CODEC,
                ActivateAbilityPacket::handle);
        reg.playToServer(
                ChooseNpcDialogOptionPacket.TYPE,
                ChooseNpcDialogOptionPacket.CODEC,
                ChooseNpcDialogOptionPacket::handle);

        reg.playToServer(
                CloseNpcDialogPacket.TYPE,
                CloseNpcDialogPacket.CODEC,
                CloseNpcDialogPacket::handle);

        // Long Rest — Client → Server
        reg.playToServer(
                BeginRestPacket.TYPE,
                BeginRestPacket.CODEC,
                BeginRestPacket::handle);

        reg.playToServer(
                ApplyLongRestPacket.TYPE,
                ApplyLongRestPacket.CODEC,
                ApplyLongRestPacket::handle);

        reg.playToServer(
                BeginShortRestPacket.TYPE,
                BeginShortRestPacket.CODEC,
                BeginShortRestPacket::handle);

        reg.playToServer(
                SpendHitDicePacket.TYPE,
                SpendHitDicePacket.CODEC,
                SpendHitDicePacket::handle);

        reg.playToServer(
                CoinBagScrollPacket.TYPE,
                CoinBagScrollPacket.CODEC,
                CoinBagScrollPacket::handle);

        reg.playToServer(
                QuickSlotAssignPacket.TYPE,
                QuickSlotAssignPacket.CODEC,
                QuickSlotAssignPacket::handle);

        // ── Server → Client ───────────────────────────────────────────────────
        reg.playToClient(
                OpenCreationGuiPacket.TYPE,
                OpenCreationGuiPacket.CODEC,
                OpenCreationGuiPacket::handle);

        // Long Rest — Server → Client
        reg.playToClient(
                OpenLongRestManagementPacket.TYPE,
                OpenLongRestManagementPacket.CODEC,
                OpenLongRestManagementPacket::handle);

        reg.playToClient(
                OpenHitDicePacket.TYPE,
                OpenHitDicePacket.CODEC,
                OpenHitDicePacket::handle);

        reg.playToClient(
                OpenNpcDialogPacket.TYPE,
                OpenNpcDialogPacket.CODEC,
                OpenNpcDialogPacket::handle);

        reg.playToClient(
                EndNpcDialogPacket.TYPE,
                EndNpcDialogPacket.CODEC,
                EndNpcDialogPacket::handle);

        reg.playToClient(
                ShowTutorialPacket.TYPE,
                ShowTutorialPacket.CODEC,
                ShowTutorialPacket::handle);
    }
}