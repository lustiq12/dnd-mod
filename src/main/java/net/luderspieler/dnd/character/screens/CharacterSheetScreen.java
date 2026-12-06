package net.luderspieler.dnd.character.screens;

import net.luderspieler.dnd.character.AttributeHandler;
import net.luderspieler.dnd.character.definition.ClassDefinition;
import net.luderspieler.dnd.character.registrys.ClassRegistry;
import net.luderspieler.dnd.character.definition.RaceDefinition;
import net.luderspieler.dnd.character.registrys.RaceRegistry;
import net.luderspieler.dnd.character.definition.SubraceDefinition;
import net.luderspieler.dnd.character.choices.LevelingChoiceScreen;
import net.luderspieler.dnd.generalConfigs;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.rests.BeginShortRestPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Map;

public class CharacterSheetScreen extends Screen {

    private static final int ICON_SIZE = 32;
    // Space reserved at the bottom for the Back button
    private static final int FOOTER_H = 36;
    // Below this width the top-right button would overlap the header, so both buttons move to the bottom row
    private static final int NARROW_WIDTH = 520;

    private Player player;
    private RaceDefinition race;
    private SubraceDefinition subrace;
    private ClassDefinition cls;
    private DndModVariables.PlayerVariables vars;

    private int scroll = 0;
    private int contentHeight = 0;

    // Mapping der Stats auf die D&D Modifier IDs
    private static final Map<Holder<Attribute>, ResourceLocation[]> DND_MODIFIERS = Map.of(
            Attributes.MAX_HEALTH, new ResourceLocation[]{ResourceLocation.parse("dnd:species_max_health"), ResourceLocation.parse("dnd:class_max_health")},
            Attributes.ATTACK_DAMAGE, new ResourceLocation[]{ResourceLocation.parse("dnd:species_attack_damage"), ResourceLocation.parse("dnd:class_attack_damage")},
            Attributes.ARMOR, new ResourceLocation[]{ResourceLocation.parse("dnd:species_armor"), ResourceLocation.parse("dnd:class_armor")},
            Attributes.MOVEMENT_SPEED, new ResourceLocation[]{ResourceLocation.parse("dnd:species_movement_speed"), ResourceLocation.parse("dnd:class_movement_speed")},
            Attributes.ATTACK_SPEED, new ResourceLocation[]{ResourceLocation.parse("dnd:species_attack_speed"), ResourceLocation.parse("dnd:class_attack_speed")},
            Attributes.LUCK, new ResourceLocation[]{ResourceLocation.parse("dnd:species_luck"), ResourceLocation.parse("dnd:class_luck")}
    );

    public CharacterSheetScreen() {
        super(Component.literal("Character Sheet"));
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - (this.height - FOOTER_H));
    }

    @Override
    protected void init() {
        super.init();
        if (this.minecraft == null || this.minecraft.player == null) return;

        player = this.minecraft.player;
        vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        race = RaceRegistry.getRace(vars.PlayerRace);
        subrace = RaceRegistry.getSubrace(vars.PlayerSubrace);
        cls = ClassRegistry.getClass(vars.PlayerClass);

        int centerX = this.width / 2;

        if (this.width < NARROW_WIDTH) {
            this.addRenderableWidget(Button.builder(Component.literal("Character Advancement"),
                            btn -> Minecraft.getInstance().setScreen(new LevelingChoiceScreen(this)))
                    .bounds(this.width - 170, this.height - 30, 160, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Back"), btn -> this.onClose())
                    .bounds(10, this.height - 30, 80, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal("Short Rest"),
                            btn -> { BeginShortRestPacket.send(); this.onClose(); })
                    .bounds(95, this.height - 30, 70, 20).build());
        } else {
            // Button oben rechts
            this.addRenderableWidget(Button.builder(Component.literal("Character Advancement"),
                            btn -> Minecraft.getInstance().setScreen(new LevelingChoiceScreen(this))) // 'this' übergeben!
                    .bounds(this.width - 170, 10, 160, 20).build());

            // Back Button unten Mitte
            this.addRenderableWidget(Button.builder(Component.literal("Back"), btn -> this.onClose())
                    .bounds(centerX - 40, this.height - 30, 80, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal("Short Rest"),
                            btn -> { BeginShortRestPacket.send(); this.onClose(); })
                    .bounds(10, 10, 100, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // 1. Hintergrund-Overlay (Dunkler Gradient aus der Config)
        g.fillGradient(0, 0, this.width, this.height,
                generalConfigs.COLOR_DEATH_OVERLAY_TOP,
                generalConfigs.COLOR_DEATH_OVERLAY_BOTTOM);

        super.render(g, mouseX, mouseY, partial);

        int centerX = this.width / 2;
        int originY = 20 - scroll;
        int currentY = originY;

        // Scrollable content stays above the footer buttons
        g.enableScissor(0, 0, this.width, this.height - FOOTER_H);

        // 2. HEADER (Icons, Name, Klasse - nutzt intern bereits die Config)
        renderCenteredHeader(g, centerX, currentY);
        currentY += 85;

        int lineAlpha = 0x44000000;
        int lineColor = (generalConfigs.TEXT_DARK_GRAY & 0x00FFFFFF) | lineAlpha;

        g.fill(centerX - 100, currentY, centerX + 100, currentY + 1, lineColor);
        currentY += 15;

        // 4. STATS & ATTRIBUTE (Nutzt intern bereits die Config)
        int endY = renderCentralStats(g, centerX, currentY);

        g.disableScissor();

        contentHeight = endY - originY + 20 + 10;
        scroll = Math.min(scroll, maxScroll());

        if (maxScroll() > 0) {
            int trackH = this.height - FOOTER_H - 6;
            int thumbH = Math.max(10, trackH * trackH / contentHeight);
            int thumbY = 3 + (trackH - thumbH) * scroll / maxScroll();
            g.fill(this.width - 4, 3, this.width - 2, 3 + trackH, 0x33FFFFFF);
            g.fill(this.width - 4, thumbY, this.width - 2, thumbY + thumbH, 0xAAFFFFFF);
        }
    }

    private void renderCenteredHeader(GuiGraphics g, int centerX, int y) {
        // 1. Icons zentrieren
        int totalIconWidth = (ICON_SIZE * 2) + 10;
        int iconX = centerX - (totalIconWidth / 2);

        if (race != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, (subrace != null ? subrace.getIcon() : race.getIcon()),
                    iconX, y, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        }
        if (cls != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, cls.getIcon(),
                    iconX + ICON_SIZE + 10, y, 0, 0, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
        }

        int textY = y + ICON_SIZE + 10;

        // 2. Name (Nutzt jetzt COLOR_ACCENT_GOLD statt §l§6)
        String name = (vars.PlayerName == null || vars.PlayerName.isEmpty()) ? "Unnamed Adventurer" : vars.PlayerName;
        g.drawCenteredString(this.font, name, centerX, textY, generalConfigs.COLOR_ACCENT_GOLD);

        java.util.function.Function<String, String> toCamelCase = (str) -> {
            if (str == null || str.isBlank()) return "";
            String cleanStr = str.replace("\"", "");
            String[] words = cleanStr.split("[_\\s]+");
            StringBuilder sb = new StringBuilder();
            for (String word : words) {
                if (!word.isEmpty()) {
                    sb.append(Character.toUpperCase(word.charAt(0)))
                            .append(word.substring(1).toLowerCase())
                            .append(" ");
                }
            }
            return sb.toString().trim();
        };

        String cleanRace = toCamelCase.apply(vars.PlayerRace);
        String cleanSubRace = toCamelCase.apply(vars.PlayerSubrace);
        String cleanClass = toCamelCase.apply(vars.PlayerClass);
        String cleanSubclass = toCamelCase.apply(vars.PlayerSubclass);

        boolean hasSubclass = vars.PlayerSubclass != null
                && !vars.PlayerSubclass.isBlank()
                && !vars.PlayerSubclass.equals("\"\"");
        String subclassStr = hasSubclass ? " (" + cleanSubclass + ")" : "";

        boolean hasSubRace = vars.PlayerSubrace != null
                && !vars.PlayerSubrace.isBlank()
                && !vars.PlayerSubrace.equals("\"\"");

        String raceDisplay;
        if (hasSubRace) {
            raceDisplay = cleanSubRace + " (" + cleanRace + ")";
        } else {
            raceDisplay = cleanRace;
        }

        String info = raceDisplay + " | " + cleanClass + subclassStr + " | Lvl " + (int) vars.PlayerLevel;

        g.drawCenteredString(this.font, info, centerX, textY + 12, generalConfigs.TEXT_GRAY);
    }

    /** Draws the stat block and returns the y coordinate below its last line. */
    private int renderCentralStats(GuiGraphics g, int centerX, int y) {
        // ── D&D ATTRIBUTES ──
        // Statt §l§e (Bold Yellow) nutzen wir COLOR_ACCENT_GOLD
        g.drawCenteredString(this.font, "Attributes", centerX, y, generalConfigs.COLOR_ACCENT_GOLD);
        y += 18;

        // Die renderStatLine Methode (die du bereits hast) nutzt intern ebenfalls generalConfigs
        renderStatLine(g, centerX, y, "Strength");
        y += 11;
        renderStatLine(g, centerX, y, "Dexterity");
        y += 11;
        renderStatLine(g, centerX, y, "Constitution");
        y += 11;
        renderStatLine(g, centerX, y, "Intelligence");
        y += 11;
        renderStatLine(g, centerX, y, "Wisdom");
        y += 11;
        renderStatLine(g, centerX, y, "Charisma");

        y += 15;

        // ── PROFICIENCIES ──
        g.drawCenteredString(this.font, "Proficiencies", centerX, y, generalConfigs.COLOR_ACCENT_GOLD);
        y += 12;

        String profs = (vars.Proficiencys == null || vars.Proficiencys.isEmpty()) ? "None" : vars.Proficiencys.replace("_", " ").replace(",", ", ");

        // Statt §7 (Grau) nutzen wir TEXT_GRAY
        // Hinweis: renderWrappedText muss die Farbe als int akzeptieren, damit das §-Zeichen verschwindet
        y = renderWrappedText(g, profs, centerX, y, 220, generalConfigs.TEXT_GRAY);

        y += 10;

        // ── PERSONALITY ──
        // Statt §l§b (Bold Aqua) nehmen wir hier ebenfalls einen Akzent (oder Gold für Konsistenz)
        g.drawCenteredString(this.font, "Personality", centerX, y, generalConfigs.COLOR_ACCENT_GOLD);
        y += 12;
        String personality = (vars.PlayerPersonality == null || vars.PlayerPersonality.isEmpty()) ? "No personality traits defined." : vars.PlayerPersonality;
        y = renderWrappedText(g, personality, centerX, y, 220, generalConfigs.TEXT_WHITE);

        y += 10;

        // ── BACKSTORY ──
        g.drawCenteredString(this.font, "Backstory", centerX, y, generalConfigs.COLOR_ACCENT_GOLD);
        y += 12;
        String story = (vars.PlayerStory == null || vars.PlayerStory.isEmpty()) ? "This adventurer's past is shrouded in mystery..." : vars.PlayerStory;

        // Statt §o§7 (Italic Gray) nutzen wir TEXT_GRAY
        return renderWrappedText(g, story, centerX, y, 240, generalConfigs.TEXT_GRAY);
    }

    // Helper Methode um Text mit Zeilenumbruch zentriert zu rendern
    private int renderWrappedText(GuiGraphics g, String text, int centerX, int y, int width, int color) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), width);
        for (FormattedCharSequence line : lines) {
            g.drawCenteredString(this.font, line, centerX, y, color);
            y += 10;
        }
        return y;
    }

    private void renderStatLine(GuiGraphics g, int centerX, int y, String label) {
        if (vars == null) return;

        double value = switch (label) {
            case "Strength" -> AttributeHandler.getAttribute(player, "Strength");
            case "Dexterity" -> AttributeHandler.getAttribute(player, "Dexterity");
            case "Constitution" -> AttributeHandler.getAttribute(player, "Constitution");
            case "Intelligence" -> AttributeHandler.getAttribute(player, "Intelligence");
            case "Wisdom" -> AttributeHandler.getAttribute(player, "Wisdom");
            case "Charisma" -> AttributeHandler.getAttribute(player, "Charisma");
            default -> throw new IllegalStateException("Unknown Attribute: " + label);
        };

        int total = (int) value;
        int modifier = Math.floorDiv(total - 10, 2);
        String bonusStr = (modifier >= 0 ? "+" : "") + modifier;
        int statX = centerX + 8;
        String namePart = label + ": ";
        String valuePart = total + " (" + bonusStr + ")";

        // Set the gap between the label's end and the value's start
        int gap = 0;

        // Draw label ending at (centerX - gap)
        int labelWidth = this.font.width(namePart);
        g.drawString(this.font, namePart, statX - labelWidth - gap, y, generalConfigs.TEXT_WHITE, false);

        // Draw values starting at (centerX + gap)
        g.drawString(this.font, valuePart, statX + gap, y, generalConfigs.COLOR_STATUS_SUCCESS, false);
    }

    private String formatVal(String label, double val) {
        if (label.contains("Speed")) return String.format("%.0f%%", val * 100);
        return String.format("%.1f", val);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) (scrollY * 12)));
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() { return true; }
}