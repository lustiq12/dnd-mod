package net.luderspieler.dnd.tutorial;

import net.luderspieler.dnd.character.AbilitysAndFeats.management.Ability;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.AbilityCategory;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.AbilityDefinitionRegistry;
import net.luderspieler.dnd.character.ProficiencyCheckProcedure;
import net.luderspieler.dnd.combat.CombatState;
import net.luderspieler.dnd.knockout.KnockoutManager;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.quickwheel.QuickWheelData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Predicate;

/** All tutorial popups. Order is priority; urgent ones ignore the pause between popups. */
public enum Tutorial {
    KNOCKED(true, "Unconscious",
            "Wait for another player to revive you. Damage shortens your time, a huge hit kills you.",
            KnockoutManager::isKnocked),
    REVIVE(true, "Fallen ally",
            "Right click an unconscious player and stay close to revive them (Wisdom 5). Sneak + right click loots them.",
            Tutorial::allyKnockedNearby),
    WELCOME(false, "Welcome, adventurer",
            "Press {key.dnd.character_sheet} to open your character sheet. Type /dnd info to read any tip again.",
            p -> true),
    LEVEL_CHOICE(false, "Open choice",
            "Press {key.dnd.character_sheet} and click Character Advancement.",
            p -> !blank(vars(p).ChoicesNeeded)),
    SPELL_PREP(false, "Prepare spells",
            "Use a bed to take a Long Rest, then click Change Spells.",
            p -> vars(p).CanUseMagic && !hasPreparedSpells(p)),
    SPELL_WHEEL(false, "Casting spells",
            "Press {key.dnd.cast_spell} to open the spell wheel. Right click casts, left click cancels.",
            Tutorial::hasPreparedSpells),
    QUICK_SPELL(false, "Quick casting",
            "Shift + click a spell in the wheel to save it. Then hold {key.dnd.quick_spell}, scroll and left click.",
            Tutorial::hasPreparedSpells),
    ABILITIES(false, "Abilities",
            "Press {key.dnd.abilities} to use abilities. Shift + click saves one to the quick wheel ({key.dnd.quick_ability}).",
            Tutorial::hasActiveAbility),
    COMBAT(false, "In combat",
            "Combat ends 30 seconds after the last hit. You can't rest while fighting.",
            CombatState::isInCombat),
    HEALING(false, "Healing",
            "Health does not regenerate. Take a Short Rest on your character sheet or a Long Rest in a bed.",
            p -> p.getHealth() < p.getMaxHealth() && !CombatState.isInCombat(p)),
    PROFICIENCY(false, "Not proficient",
            "You hold or wear something you are not proficient with. It slows you down.",
            Tutorial::lacksProficiency);

    public final boolean urgent;
    public final String title;
    private final String text;
    private final Predicate<ServerPlayer> condition;

    Tutorial(boolean urgent, String title, String text, Predicate<ServerPlayer> condition) {
        this.urgent = urgent;
        this.title = title;
        this.text = text;
        this.condition = condition;
    }

    public boolean applies(ServerPlayer player) {
        return condition.test(player);
    }

    /** Text with {key.id} placeholders turned into the player's bound keys. */
    public MutableComponent text() {
        MutableComponent out = Component.empty();
        String[] parts = text.split("[{}]");
        for (int i = 0; i < parts.length; i++) {
            out.append(i % 2 == 0 ? Component.literal(parts[i]) : Component.keybind(parts[i]));
        }
        return out;
    }

    public static Tutorial fromName(String name) {
        for (Tutorial t : values()) if (t.name().equalsIgnoreCase(name)) return t;
        return null;
    }

    private static DndModVariables.PlayerVariables vars(ServerPlayer p) {
        return p.getData(DndModVariables.PLAYER_VARIABLES);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank() || s.equals("\"\"");
    }

    private static boolean hasPreparedSpells(ServerPlayer p) {
        for (int grade = 0; grade <= 9; grade++) {
            if (!blank(QuickWheelData.preparedCsv(vars(p), grade))) return true;
        }
        return false;
    }

    private static boolean hasActiveAbility(ServerPlayer p) {
        String raw = vars(p).Abilities;
        if (blank(raw)) return false;
        for (String name : raw.split(",")) {
            try {
                Ability ability = Ability.valueOf(name.trim());
                if (AbilityDefinitionRegistry.getCategory(ability) == AbilityCategory.PLAYER_TRIGGERED) return true;
            } catch (IllegalArgumentException ignored) {
            }
        }
        return false;
    }

    private static boolean allyKnockedNearby(ServerPlayer p) {
        return p.level().players().stream()
                .anyMatch(o -> o != p && p.distanceToSqr(o) <= 36 && KnockoutManager.isKnocked(o));
    }

    private static boolean lacksProficiency(ServerPlayer p) {
        for (int slot = 36; slot <= 39; slot++) {
            if (!ProficiencyCheckProcedure.isProficient(p, p.getInventory().getItem(slot))) return true;
        }
        return !ProficiencyCheckProcedure.isProficient(p, p.getMainHandItem())
                || !ProficiencyCheckProcedure.isProficient(p, p.getOffhandItem());
    }
}