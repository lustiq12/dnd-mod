package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.resources.ResourceManager;
import net.luderspieler.dnd.spells.targeting.SpellCasterHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The cost of a spell is checked when the cast starts and paid when the spell actually fires. */
public final class SpellCost {

    private static final String KEY = "PENDING_CAST";

    private SpellCost() {
    }

    public static boolean prepare(ServerPlayer player, int level, boolean psionic) {
        if (!charge(player, level, psionic, false)) return false;
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.set(vars, KEY, level + ":" + (psionic ? "P" : "S"));
        vars.markSyncDirty();
        return true;
    }

    public static void run(ServerPlayer player, Runnable cast) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        String[] pending = AbilityDataUtils.get(vars, KEY, "").split(":");
        if (pending.length != 2) return;
        discard(vars);

        int level = Integer.parseInt(pending[0]);
        if (!charge(player, level, pending[1].equals("P"), true)) return;

        boolean tides = WildMagic.consumeTides(player, level);
        cast.run();
        WildMagic.onSpellCast(player, level, tides);
        SpellCasterHelper.clearRemainingMetamagicFlags(player);
    }

    public static void discard(DndModVariables.PlayerVariables vars) {
        AbilityDataUtils.remove(vars, KEY);
        vars.markSyncDirty();
    }

    private static boolean charge(ServerPlayer player, int level, boolean psionic, boolean pay) {
        if (level <= 0 || player.isCreative()) return true;
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);

        if (psionic) {
            var pool = ResourceManager.ResourcePool.SORCERY_POINTS;
            boolean enough = pay ? ResourceManager.spend(player, pool, level)
                    : ResourceManager.getCurrent(player, pool) >= level;
            if (!enough) player.displayClientMessage(Component.literal("§cNot enough Sorcery Points!"), true);
            return enough;
        }

        String slots = vars.Spellslots != null ? vars.Spellslots.replace("\"", "") : "";
        int index = level - 1;
        int count = slots.length() > index ? slots.charAt(index) - '0' : 0;
        if (count < 1) {
            player.displayClientMessage(Component.literal("§cNo Grade " + level + " spell slots left!"), true);
            return false;
        }
        if (pay) {
            char[] arr = slots.toCharArray();
            arr[index] = (char) ('0' + (count - 1));
            vars.Spellslots = new String(arr);
            vars.markSyncDirty();
        }
        return true;
    }
}