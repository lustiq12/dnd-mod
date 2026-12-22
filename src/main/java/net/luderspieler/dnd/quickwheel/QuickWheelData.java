package net.luderspieler.dnd.quickwheel;

import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.spells.SpellChoices;

/**
 * Slot storage format for both rings: "id:grade:extra" per slot, slots joined by '|', empty slot = empty string.
 * Spells: extra = spell option id. Abilities: grade = 0, extra = sub action.
 */
public final class QuickWheelData {

    public static final int SLOT_COUNT = 10;
    public static final String RING_SPELL = "SPELL";
    public static final String RING_ABILITY = "ABILITY";

    public record Slot(String id, int grade, String extra) {
        public boolean isEmpty() {
            return id.isEmpty();
        }
    }

    public static final Slot EMPTY = new Slot("", 0, "");

    private QuickWheelData() {
    }

    public static Slot[] parse(String raw) {
        Slot[] slots = new Slot[SLOT_COUNT];
        String[] parts = (raw == null || raw.equals("\"\"")) ? new String[0] : raw.split("\\|", -1);
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots[i] = i < parts.length ? parseSlot(parts[i]) : EMPTY;
        }
        return slots;
    }

    private static Slot parseSlot(String s) {
        if (s == null || s.isBlank()) return EMPTY;
        String[] f = s.split(":", -1);
        int grade = 0;
        if (f.length > 1) {
            try {
                grade = Integer.parseInt(f[1]);
            } catch (NumberFormatException ignored) {
            }
        }
        return new Slot(f[0], grade, f.length > 2 ? f[2] : "");
    }

    public static String serialize(Slot[] slots) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (i > 0) sb.append('|');
            Slot s = slots[i];
            if (s != null && !s.isEmpty()) {
                sb.append(s.id()).append(':').append(s.grade()).append(':').append(s.extra());
            }
        }
        return sb.toString();
    }

    public static String withSlot(String raw, int index, Slot slot) {
        Slot[] slots = parse(raw);
        slots[index] = slot;
        return serialize(slots);
    }

    public static String preparedCsv(DndModVariables.PlayerVariables v, int grade) {
        return switch (grade) {
            case 0 -> v.PreparedCantrips;
            case 1 -> v.PreparedSpellsLVL1;
            case 2 -> v.PreparedSpellsLVL2;
            case 3 -> v.PreparedSpellsLVL3;
            case 4 -> v.PreparedSpellsLVL4;
            case 5 -> v.PreparedSpellsLVL5;
            case 6 -> v.PreparedSpellsLVL6;
            case 7 -> v.PreparedSpellsLVL7;
            case 8 -> v.PreparedSpellsLVL8;
            case 9 -> v.PreparedSpellsLVL9;
            default -> null;
        };
    }

    public static boolean isPrepared(DndModVariables.PlayerVariables vars, String id, int grade) {
        String csv = preparedCsv(vars, grade);
        if (csv == null) return false;
        for (String s : csv.split(",")) {
            if (s.trim().equals(id)) return true;
        }
        return false;
    }

    /** "FIRE_BOLT" becomes "Fire Bolt". */
    public static String pretty(String id) {
        if (id == null || id.isBlank()) return "";
        StringBuilder sb = new StringBuilder();
        for (String part : id.split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase());
        }
        return sb.toString();
    }

    /** Display text for a slot: spells show their chosen option, abilities their sub action. */
    public static String label(String ring, Slot slot) {
        if (RING_SPELL.equals(ring)) {
            String name = pretty(slot.id());
            SpellChoices.Choice choice = SpellChoices.get(slot.id());
            if (choice == null || slot.extra().isEmpty()) return name;
            for (SpellChoices.Option option : choice.options()) {
                if (option.id().equals(slot.extra())) return name + " (" + option.display() + ")";
            }
            return name;
        }
        if (slot.extra().isEmpty()) return pretty(slot.id());
        return switch (slot.id()) {
            case "RESTORE_BALANCE" -> "Restore Balance (" + ("BUFFS".equals(slot.extra()) ? "Strip" : "Cure") + ")";
            case "BASTION_OF_LAW" -> "Bastion of Law (" + slot.extra().replace("POINTS_", "") + " SP)";
            default -> pretty(slot.extra());
        };
    }
}