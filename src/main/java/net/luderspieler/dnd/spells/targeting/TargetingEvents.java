package net.luderspieler.dnd.spells.targeting;

import net.luderspieler.dnd.character.AbilitysAndFeats.AbilityMethods_PlayerTriggered;
import net.luderspieler.dnd.knockout.KnockoutManager;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.spells.SpellCost;
import net.luderspieler.dnd.spells.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@EventBusSubscriber
public class TargetingEvents {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
            if (vars.TargetingMode && !"DIRECTION".equals(vars.TargetingModeType)) {
                SpellCasterHelper.renderPreview(player, vars.TargetingRange);
            }
        }
    }

    public static List<String> selectedIds(DndModVariables.PlayerVariables vars) {
        List<String> ids = new ArrayList<>();
        for (String s : vars.targetUUIDS.split(",")) {
            if (!s.isBlank() && !s.equals("\"\"")) ids.add(s);
        }
        return ids;
    }

    public static void handleInput(ServerPlayer player, boolean cancel) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        if (!vars.TargetingMode || KnockoutManager.isKnocked(player)) return;

        if (cancel) {
            SpellCasterHelper.resetTargeting(player);
            player.displayClientMessage(Component.literal("§7Spell cancelled."), true);
            return;
        }
        switch (vars.TargetingModeType) {
            case "ENTITY" -> pickEntity(player, vars);
            case "BLOCK" -> placeAtBlock(player, vars);
            default -> finish(player, vars, List.of());
        }
    }

    private static void pickEntity(ServerPlayer player, DndModVariables.PlayerVariables vars) {
        List<String> ids = selectedIds(vars);
        LivingEntity looked = player.isShiftKeyDown() && SpellRegistry.allowsSelf(vars.TargetingSpell)
                ? player : SpellCasterHelper.getLookingAtEntity(player, vars.TargetingRange);
        int max = Math.max(1, (int) vars.TargetingAmount);

        if (looked != null && !ids.contains(looked.getStringUUID())) {
            ids.add(looked.getStringUUID());
            vars.targetUUIDS = String.join(",", ids);
            vars.markSyncDirty();
            SpellCasterHelper.sendGlowPacket(player, looked, true);
            if (ids.size() >= max) castSelection(player, vars, ids);
            return;
        }
        // Clicking a selected creature again or past every creature casts with the current selection
        if (!ids.isEmpty()) castSelection(player, vars, ids);
    }

    private static void castSelection(ServerPlayer player, DndModVariables.PlayerVariables vars, List<String> ids) {
        List<LivingEntity> targets = new ArrayList<>();
        for (String id : ids) {
            if (player.level().getEntity(UUID.fromString(id)) instanceof LivingEntity living && living.isAlive()) {
                targets.add(living);
            }
        }
        finish(player, vars, targets);
    }

    private static void finish(ServerPlayer player, DndModVariables.PlayerVariables vars, List<LivingEntity> targets) {
        String spell = vars.TargetingSpell;
        double range = vars.TargetingRange;
        switch (spell) {
            // Abilities that use the targeting system
            case "RESTORE_BALANCE" -> targets.forEach(t -> AbilityMethods_PlayerTriggered.resolveRestoreBalance(player, t));
            case "BASTION_OF_LAW" -> targets.forEach(t -> AbilityMethods_PlayerTriggered.resolveBastionOfLaw(player, t));
            default -> SpellCost.run(player, () -> SpellRegistry.castAtTargets(player, spell, targets, range));
        }
        SpellCasterHelper.resetTargeting(player);
    }

    private static void placeAtBlock(ServerPlayer player, DndModVariables.PlayerVariables vars) {
        String spell = vars.TargetingSpell;
        BlockPos clicked;
        BlockPos adjacent;
        LivingEntity target = SpellCasterHelper.getLookingAtEntity(player, vars.TargetingRange);
        if (target != null) {
            clicked = target.blockPosition();
            adjacent = clicked;
        } else {
            HitResult hit = player.pick(vars.TargetingRange, 0.0f, false);
            if (hit.getType() != HitResult.Type.BLOCK) return;
            BlockHitResult blockHit = (BlockHitResult) hit;
            clicked = blockHit.getBlockPos();
            adjacent = clicked.relative(blockHit.getDirection());
        }
        SpellCost.run(player, () -> SpellRegistry.castAtBlock(player, spell, clicked, adjacent));
        SpellCasterHelper.resetTargeting(player);
    }

    public static void sendCastMessage(ServerPlayer player, String spellName, List<Entity> targets) {
        if (targets.isEmpty()) return;
        StringBuilder sb = new StringBuilder("§7You casted §6" + spellName + " §7on ");
        for (int i = 0; i < targets.size(); i++) {
            sb.append("§f").append(targets.get(i).getDisplayName().getString());
            if (i < targets.size() - 1) sb.append("§7, ");
        }
        player.displayClientMessage(Component.literal(sb.toString()), false);
    }
}