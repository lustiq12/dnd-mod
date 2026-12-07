package net.luderspieler.dnd.rests;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.character.AttributeHandler;
import net.luderspieler.dnd.character.definition.ClassDefinition;
import net.luderspieler.dnd.character.registrys.ClassRegistry;
import net.luderspieler.dnd.network.DndModVariables;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Hit dice: one per level, each heals the class start HP (max roll, doubled for hearts). */
public final class HitDice {

    private static final String KEY = "HIT_DICE";

    private HitDice() {
    }

    public static int max(Player player) {
        return (int) player.getData(DndModVariables.PLAYER_VARIABLES).PlayerLevel;
    }

    public static int current(Player player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        int max = max(player);
        return Math.max(0, Math.min(max, AbilityDataUtils.getInt(vars, KEY, max)));
    }

    public static int healPerDie(Player player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        ClassDefinition cls = ClassRegistry.getClass(vars.PlayerClass);
        if (cls == null) return 0;
        int conMod = AttributeHandler.getAttributeBonus(player, "constitution");
        return Math.max(2, (cls.getStartHealth() + conMod) * 2);
    }

    public static void reset(ServerPlayer player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.set(vars, KEY, max(player));
        vars.markSyncDirty();
    }

    public static void spend(ServerPlayer player, int count) {
        int spent = Math.min(Math.max(0, count), current(player));
        if (spent == 0) return;

        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.set(vars, KEY, current(player) - spent);
        vars.markSyncDirty();

        int heal = spent * healPerDie(player);
        player.heal(heal);
        player.displayClientMessage(Component.literal(
                "§aHit Dice: " + spent + " spent, healed " + heal / 2 + " hearts."), false);
    }
}