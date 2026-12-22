package net.luderspieler.dnd.character.registrys;

import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.quickwheel.QuickWheelData;
import net.luderspieler.dnd.spells.Spells;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Spells a subclass always has prepared; they do not count against the prepared limit. */
public final class SubclassSpellRegistry {

    private static final Map<String, Map<Integer, List<Enum<?>>>> SPELLS = new HashMap<>();

    static {
        SPELLS.put("aberrant_sorcery", new LinkedHashMap<>() {{
            put(3, List.of(Spells.Grade1.ARMS_OF_HADAR, Spells.Grade2.CALM_EMOTIONS, Spells.Grade2.DETECT_THOUGHTS,
                    Spells.Grade1.DISSONANT_WHISPERS, Spells.Cantrip.MIND_SLIVER));
            put(5, List.of(Spells.Grade3.HUNGER_OF_HADAR, Spells.Grade3.SENDING));
            put(7, List.of(Spells.Grade4.BLACK_TENTACLES, Spells.Grade4.SUMMON_ABERRATION));
            put(9, List.of(Spells.Grade5.TELEPATHIC_BOND, Spells.Grade5.TELEKINESIS));
        }});

        SPELLS.put("clockwork_sorcery", new LinkedHashMap<>() {{
            put(3, List.of(Spells.Grade2.AID, Spells.Grade1.ALARM, Spells.Grade2.LESSER_RESTORATION,
                    Spells.Grade1.PROTECTION_FROM_EVIL_AND_GOOD));
            put(5, List.of(Spells.Grade3.DISPEL_MAGIC, Spells.Grade3.PROTECTION_FROM_ENERGY));
            put(7, List.of(Spells.Grade4.FREEDOM_OF_MOVEMENT, Spells.Grade4.SUMMON_CONSTRUCT));
            put(9, List.of(Spells.Grade5.GREATER_RESTORATION, Spells.Grade5.WALL_OF_FORCE));
        }});
    }

    private SubclassSpellRegistry() {
    }

    /** Always prepared spells of the player's subclass at the player's level. */
    public static List<Enum<?>> getAlwaysPrepared(DndModVariables.PlayerVariables vars) {
        List<Enum<?>> result = new ArrayList<>();
        String subclassId = resolveSubclassId(vars.PlayerSubclass);
        if (subclassId == null) return result;
        int level = (int) vars.PlayerLevel;
        for (var entry : SPELLS.getOrDefault(subclassId, Map.of()).entrySet()) {
            if (entry.getKey() <= level) result.addAll(entry.getValue());
        }
        return result;
    }

    public static boolean isAlwaysPrepared(DndModVariables.PlayerVariables vars, String spellId) {
        for (Enum<?> spell : getAlwaysPrepared(vars)) {
            if (spell.name().equals(spellId)) return true;
        }
        return false;
    }

    /** Adds all always prepared spells to the prepared lists; safe to call repeatedly. */
    public static void merge(DndModVariables.PlayerVariables vars) {
        boolean changed = false;
        for (Enum<?> spell : getAlwaysPrepared(vars)) {
            int grade = gradeOf(spell);
            String csv = QuickWheelData.preparedCsv(vars, grade);
            List<String> list = new ArrayList<>();
            if (csv != null && !csv.isBlank() && !csv.equals("\"\"")) {
                for (String s : csv.split(",")) if (!s.isBlank()) list.add(s.trim());
            }
            if (list.contains(spell.name())) continue;
            list.add(spell.name());
            setPrepared(vars, grade, String.join(",", list));
            changed = true;
        }
        if (changed) vars.markSyncDirty();
    }

    /** The nested enum name encodes the grade: Cantrip is 0, Grade3 is 3. */
    private static int gradeOf(Enum<?> spell) {
        String name = spell.getDeclaringClass().getSimpleName();
        return name.startsWith("Grade") ? Integer.parseInt(name.substring(5)) : 0;
    }

    private static void setPrepared(DndModVariables.PlayerVariables v, int grade, String value) {
        switch (grade) {
            case 0 -> v.PreparedCantrips = value;
            case 1 -> v.PreparedSpellsLVL1 = value;
            case 2 -> v.PreparedSpellsLVL2 = value;
            case 3 -> v.PreparedSpellsLVL3 = value;
            case 4 -> v.PreparedSpellsLVL4 = value;
            case 5 -> v.PreparedSpellsLVL5 = value;
            case 6 -> v.PreparedSpellsLVL6 = value;
            case 7 -> v.PreparedSpellsLVL7 = value;
            case 8 -> v.PreparedSpellsLVL8 = value;
            case 9 -> v.PreparedSpellsLVL9 = value;
            default -> { }
        }
    }

    /** vars.PlayerSubclass stores the display name; the registry works with ids. */
    private static String resolveSubclassId(String displayName) {
        if (displayName == null || displayName.isBlank() || displayName.equals("\"\"")) return null;
        for (var sub : ClassRegistry.SUBCLASSES) {
            if (sub.getDisplayName().equals(displayName)) return sub.getId();
        }
        return null;
    }
}