package net.luderspieler.dnd.character.AbilitysAndFeats.management;

import java.util.*;

/**
 * Ordnet jeder Subklasse (per ID aus ClassRegistry, z.B. "draconic_sorcery")
 * ihre level-gebundenen Abilities zu.
 *
 * IDs kommen aus SubclassDefinition.getId() — erster Parameter im Konstruktor.
 * vars.PlayerSubclass speichert den Display-Namen; resolveSubclassId() in
 * AbilityUtils macht die Übersetzung Display-Name → ID.
 *
 * Neue Ability-Enum-Werte die hier referenziert werden MÜSSEN in Ability.java
 * und AbilityDefinitionRegistry ergänzt werden — siehe Ability_SUBCLASS_ADDITIONS.java.
 */
public class SubclassAbilityRegistry {

    private static final Map<String, Map<Integer, List<Ability>>> SUBCLASS_ABILITIES
            = new HashMap<>();

    static {

        // ── SORCERER ─────────────────────────────────────────────────────────
        SUBCLASS_ABILITIES.put("draconic_sorcery", new LinkedHashMap<>() {{
            put(3,  List.of(Ability.DRACONIC_RESILIENCE));
            put(6,  List.of(Ability.ELEMENTAL_AFFINITY));
            put(14, List.of(Ability.DRAGON_WINGS));
            put(18, List.of(Ability.DRAGON_COMPANION));
        }});

        SUBCLASS_ABILITIES.put("wild_magic", new LinkedHashMap<>() {{
            put(3,  List.of(Ability.WILD_MAGIC_SURGE, Ability.TIDES_OF_CHAOS));
            put(6,  List.of(Ability.BEND_LUCK));
            put(14, List.of(Ability.CONTROLLED_CHAOS));
            put(18, List.of(Ability.TAMED_SURGE));
        }});

        SUBCLASS_ABILITIES.put("aberrant_sorcery", new LinkedHashMap<>() {{
            put(6,  List.of(Ability.PSYCHIC_DEFENSES, Ability.PSYCHIC_DAMAGE_RESISTANCE, Ability.PSIONIC_SORCERY));
            put(14, List.of(Ability.REVELATION_IN_FLESH));
            put(18, List.of(Ability.WARPING_IMPLOSION));
        }});

        SUBCLASS_ABILITIES.put("clockwork_sorcery", new LinkedHashMap<>() {{
            put(3,  List.of(Ability.RESTORE_BALANCE));
            put(6,  List.of(Ability.BASTION_OF_LAW));
            put(14, List.of(Ability.TRANCE_OF_ORDER));
        }});

        // ── FIGHTER ──────────────────────────────────────────────────────────
        SUBCLASS_ABILITIES.put("champion", new LinkedHashMap<>() {{
            put(3, List.of(Ability.IMPROVED_CRITICAL));
        }});

        SUBCLASS_ABILITIES.put("battle_master", new LinkedHashMap<>() {{
            put(3, List.of(Ability.BATTLE_MASTER));
        }});

        SUBCLASS_ABILITIES.put("eldritch_knight", new LinkedHashMap<>() {{
            put(3, List.of(Ability.ELDRITCH_KNIGHT_SPELLCASTING));
        }});

        // psi_warrior → TODO

        // ── BARBARIAN ────────────────────────────────────────────────────────
        SUBCLASS_ABILITIES.put("berserker", new LinkedHashMap<>() {{
            put(3, List.of(Ability.FRENZY));
        }});

        // wild_heart / world_tree / zealot → TODO

        // ── DRUID ────────────────────────────────────────────────────────────
        SUBCLASS_ABILITIES.put("circle_moon", new LinkedHashMap<>() {{
            put(3, List.of(Ability.CIRCLE_OF_THE_MOON));
        }});

        // circle_land / circle_sea / circle_stars → TODO

        // ── PALADIN ──────────────────────────────────────────────────────────
        SUBCLASS_ABILITIES.put("oath_devotion", new LinkedHashMap<>() {{
            put(3, List.of(Ability.SACRED_WEAPON, Ability.DIVINE_HEALTH));
        }});

        SUBCLASS_ABILITIES.put("oath_ancients", new LinkedHashMap<>() {{
            put(15, List.of(Ability.UNDYING_SENTINEL));
        }});

        // oath_glory / oath_ancients / oath_vengeance → TODO

        // ── WARLOCK ──────────────────────────────────────────────────────────
        SUBCLASS_ABILITIES.put("celestial_patron", new LinkedHashMap<>() {{
            put(14, List.of(Ability.SEARING_VENGEANCE));
        }});
        // ── BARD / CLERIC / MONK / RANGER / ROGUE / WARLOCK / WIZARD ─────────
    }

    /**
     * @param subclassId Die ID aus SubclassDefinition, z.B. "draconic_sorcery"
     *                   (NICHT der Display-Name "Draconic Sorcery").
     */
    public static Map<Integer, List<Ability>> getAbilities(String subclassId) {
        if (subclassId == null || subclassId.isBlank()) return Map.of();
        return SUBCLASS_ABILITIES.getOrDefault(subclassId, Map.of());
    }
}