package net.luderspieler.dnd.quickwheel;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.character.AbilitysAndFeats.ActivateAbilityPacket;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.Ability;
import net.luderspieler.dnd.config.DndClientConfig;
import net.luderspieler.dnd.generalConfigs;
import net.luderspieler.dnd.init.DndModKeyMappings;
import net.luderspieler.dnd.knockout.KnockoutManager;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.resources.ResourceManager;
import net.luderspieler.dnd.spells.CastSpellPacket;
import net.luderspieler.dnd.spells.targeting.TargetingClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Quick spell and quick ability wheels: HUD rings, key-held scrolling and click activation. */
@EventBusSubscriber(modid = "dnd", value = Dist.CLIENT)
public class QuickWheelClient {

    private static final int MARGIN = 5;
    private static final int RING_GAP = 4;
    private static final int INFO_ROW_H = 10;

    // Highlighted slot per ring, client only
    private static int spellIndex = 0;
    private static int abilityIndex = 0;

    private record Eval(String name, String state, boolean stale, boolean depleted) {}

    // ── INPUT ─────────────────────────────────────────────────────────

    /** Ring whose key is currently held, or null. Spell ring wins if both are held. */
    private static String activeRing(Minecraft mc) {
        if (mc.screen != null || mc.player == null) return null;
        var vars = mc.player.getData(DndModVariables.PLAYER_VARIABLES);
        if (!vars.FinishedCharacterCreation) return null;
        boolean knocked = KnockoutManager.isKnocked(mc.player);
        if (!knocked && vars.CanUseMagic && DndModKeyMappings.QUICK_SPELL.isDown()) return QuickWheelData.RING_SPELL;
        if (DndModKeyMappings.QUICK_ABILITY.isDown()) return QuickWheelData.RING_ABILITY;
        return null;
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        String ring = activeRing(Minecraft.getInstance());
        if (ring == null) return;

        double delta = event.getScrollDeltaY();
        if (delta == 0) return;
        int step = delta > 0 ? -1 : 1;

        if (QuickWheelData.RING_SPELL.equals(ring)) {
            spellIndex = Math.floorMod(spellIndex + step, QuickWheelData.SLOT_COUNT);
        } else {
            abilityIndex = Math.floorMod(abilityIndex + step, QuickWheelData.SLOT_COUNT);
        }
        // Keeps the hotbar from scrolling while a wheel key is held
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        String ring = activeRing(mc);
        if (ring == null) return;

        if (TargetingClient.latchAttack()) activate(mc, ring);
        event.setCanceled(true);
        event.setSwingHand(false);
        activate(mc, ring);
    }

    private static void activate(Minecraft mc, String ring) {
        var vars = mc.player.getData(DndModVariables.PLAYER_VARIABLES);
        // Targeting has to finish first
        if (vars.TargetingMode) return;

        boolean spell = QuickWheelData.RING_SPELL.equals(ring);
        QuickWheelData.Slot slot = QuickWheelData.parse(spell ? vars.QuickSpells : vars.QuickAbilities)[spell ? spellIndex : abilityIndex];
        if (slot.isEmpty()) return;

        CastSpellPacket.sendQuick(slot.id(), slot.grade(), slot.extra());
        if (spell) {
            CastSpellPacket.send(slot.id(), slot.grade(), slot.extra());
        } else {
            try {
                Ability ability = Ability.valueOf(slot.id());
                if (KnockoutManager.isKnocked(mc.player) && !KnockoutManager.canUseWhileKnocked(ability)) return;
                ActivateAbilityPacket.send(ability, slot.extra());
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    // ── HUD ───────────────────────────────────────────────────────────

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.screen != null) return;

        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        if (!vars.FinishedCharacterCreation) return;

        GuiGraphics g = event.getGuiGraphics();
        Font font = mc.font;

        int size = DndClientConfig.QUICK_WHEEL_SIZE.get();
        int outer = size / 2;
        int inner = Math.max(3, outer / 3);

        int cy = g.guiHeight() - MARGIN - outer;
        int abilityCx = g.guiWidth() - MARGIN - outer;
        int spellCx = abilityCx - size - RING_GAP;

        String held = activeRing(mc);

        // Info texts: abilities directly above their ring, spells stacked above that
        int abilityStateY = cy - outer - INFO_ROW_H - 2;
        int abilityNameY = abilityStateY - INFO_ROW_H;
        int spellStateY = abilityNameY - INFO_ROW_H - 2;
        int spellNameY = spellStateY - INFO_ROW_H;

        drawRing(g, font, player, vars, QuickWheelData.RING_ABILITY, abilityCx, cy, inner, outer,
                abilityIndex, QuickWheelData.RING_ABILITY.equals(held), abilityCx + outer, abilityNameY, abilityStateY);

        if (vars.CanUseMagic) {
            drawRing(g, font, player, vars, QuickWheelData.RING_SPELL, spellCx, cy, inner, outer,
                    spellIndex, QuickWheelData.RING_SPELL.equals(held), spellCx + outer, spellNameY, spellStateY);
        }
    }

    private static void drawRing(GuiGraphics g, Font font, Player player, DndModVariables.PlayerVariables vars,
                                 String ring, int cx, int cy, int inner, int outer, int highlight, boolean active,
                                 int textRightEdge, int nameY, int stateY) {
        boolean spell = QuickWheelData.RING_SPELL.equals(ring);
        QuickWheelData.Slot[] slots = QuickWheelData.parse(spell ? vars.QuickSpells : vars.QuickAbilities);
        double slice = (2 * Math.PI) / QuickWheelData.SLOT_COUNT;

        for (int i = 0; i < QuickWheelData.SLOT_COUNT; i++) {
            double start = -Math.PI / 2 + i * slice;
            double end = start + slice;
            boolean hl = i == highlight;
            Eval ev = slots[i].isEmpty() ? null : evaluate(player, vars, ring, slots[i]);

            int color;
            if (hl) color = active ? generalConfigs.COLOR_ACCENT_GOLD : generalConfigs.COLOR_STATUS_SUCCESS;
            else if (ev == null) color = generalConfigs.HUD_BACKGROUND;
            else if (ev.stale()) color = generalConfigs.COLOR_ROW_DANGER;
            else if (ev.depleted()) color = generalConfigs.COLOR_ROW_FULL;
            else color = generalConfigs.HUD_PIP_EMPTY;

            fillSector(g, cx, cy, inner, hl ? outer + 2 : outer, start, end, color, 1);

            if (ev != null && !ev.name().isEmpty()) {
                double mid = (start + end) / 2;
                float lx = (float) (cx + (inner + outer) / 2.0 * Math.cos(mid));
                float ly = (float) (cy + (inner + outer) / 2.0 * Math.sin(mid));
                String initial = ev.name().substring(0, 1);
                g.pose().pushMatrix();
                g.pose().translate(lx, ly);
                g.pose().scale(0.6f, 0.6f);
                g.drawString(font, initial, -font.width(initial) / 2, -4, generalConfigs.TEXT_WHITE, false);
                g.pose().popMatrix();
            }
        }

        if (slots[highlight].isEmpty()) return;
        Eval ev = evaluate(player, vars, ring, slots[highlight]);

        String name = ev.name();
        g.drawString(font, name, textRightEdge - font.width(name), nameY,
                active ? generalConfigs.COLOR_ACCENT_GOLD : generalConfigs.TEXT_WHITE, true);
        if (!ev.state().isEmpty()) {
            int stateColor = (ev.stale() || ev.depleted()) ? generalConfigs.COLOR_STATUS_DANGER : generalConfigs.TEXT_GRAY;
            g.drawString(font, ev.state(), textRightEdge - font.width(ev.state()), stateY, stateColor, true);
        }
    }

    private static Eval evaluate(Player player, DndModVariables.PlayerVariables vars, String ring, QuickWheelData.Slot slot) {
        if (QuickWheelData.RING_SPELL.equals(ring)) {
            String name = QuickWheelData.label(ring, slot);
            if (!QuickWheelData.isPrepared(vars, slot.id(), slot.grade())) {
                return new Eval(name, "Not prepared", true, false);
            }
            if (slot.grade() == 0) return new Eval(name, "Cantrip", false, false);
            int left = slotsLeft(vars, slot.grade());
            return new Eval(name, "Grade " + slot.grade() + ": " + left + " left", false, left <= 0);
        }

        String name = QuickWheelData.label(ring, slot);
        if (!hasAbility(vars, slot.id())) return new Eval(name, "Not available", true, false);

        ResourceManager.ResourcePool pool = switch (slot.id()) {
            case "FOCUS_POINTS" -> ResourceManager.ResourcePool.FOCUS_POINTS;
            case "FONT_OF_MAGIC", "METAMAGIC" -> ResourceManager.ResourcePool.SORCERY_POINTS;
            default -> null;
        };
        if (pool != null) {
            int current = ResourceManager.getCurrent(player, pool);
            return new Eval(name, pool.displayName + ": " + current, false, current <= 0);
        }

        Map<String, String> data = AbilityDataUtils.parse(vars.AbilityData);
        String usesKey = slot.id() + "_uses";
        if (data.containsKey(usesKey)) {
            try {
                int uses = Integer.parseInt(data.get(usesKey));
                return new Eval(name, uses + " left", false, uses <= 0);
            } catch (NumberFormatException ignored) {
            }
        }
        return new Eval(name, "", false, false);
    }

    private static int slotsLeft(DndModVariables.PlayerVariables vars, int grade) {
        String raw = vars.Spellslots == null ? "" : vars.Spellslots.replace("\"", "");
        if (raw.length() < grade) return 0;
        char c = raw.charAt(grade - 1);
        return Character.isDigit(c) ? c - '0' : 0;
    }

    private static boolean hasAbility(DndModVariables.PlayerVariables vars, String id) {
        if (vars.Abilities == null || vars.Abilities.isBlank()) return false;
        Set<String> set = new HashSet<>();
        Arrays.stream(vars.Abilities.split(",")).forEach(s -> set.add(s.trim()));
        return set.contains(id);
    }

    /** Scanline pie-slice fill, same approach as the wheel screens; gapPx carves a slit between slices. */
    private static void fillSector(GuiGraphics g, int ox, int oy, int innerR, int outerR,
                                   double startAngle, double endAngle, int color, int gapPx) {
        if (outerR <= innerR) return;

        double start = startAngle;
        double end = endAngle;
        while (end < start) end += Math.PI * 2;

        double sinStart = Math.sin(start);
        double cosStart = Math.cos(start);
        double sinEnd = Math.sin(end);
        double cosEnd = Math.cos(end);
        double halfGap = gapPx / 2.0;

        int left = ox - outerR - 1;
        int right = ox + outerR + 1;
        int top = oy - outerR - 1;
        int bottom = oy + outerR + 1;

        for (int y = top; y <= bottom; y++) {
            double dy = y + 0.5 - oy;
            int spanStart = Integer.MIN_VALUE;

            for (int x = left; x <= right; x++) {
                double dx = x + 0.5 - ox;
                double distSq = dx * dx + dy * dy;

                boolean inside = distSq >= (double) innerR * innerR && distSq <= (double) outerR * outerR;

                if (inside) {
                    double ang = Math.atan2(dy, dx);
                    while (ang < start) ang += Math.PI * 2;

                    if (ang > end) {
                        inside = false;
                    } else if (halfGap > 0) {
                        double distToStart = Math.abs(dx * sinStart - dy * cosStart);
                        double distToEnd = Math.abs(dx * sinEnd - dy * cosEnd);
                        if (distToStart < halfGap || distToEnd < halfGap) inside = false;
                    }
                }

                if (inside) {
                    if (spanStart == Integer.MIN_VALUE) spanStart = x;
                } else if (spanStart != Integer.MIN_VALUE) {
                    g.fill(spanStart, y, x, y + 1, color);
                    spanStart = Integer.MIN_VALUE;
                }
            }
            if (spanStart != Integer.MIN_VALUE) {
                g.fill(spanStart, y, right + 1, y + 1, color);
            }
        }
    }
}