package net.luderspieler.dnd.tutorial;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.Set;

/** /dnd info: read, reset or disable tutorial popups. Usable by every player. */
public final class InfoCommand {

    private static final SuggestionProvider<CommandSourceStack> TOPICS = (context, builder) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Tutorial.values()).map(t -> t.name().toLowerCase()), builder);

    private InfoCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("info")
                .executes(c -> list(c.getSource().getPlayerOrException()))
                .then(Commands.literal("show").then(topic()
                        .executes(c -> show(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "topic")))))
                .then(Commands.literal("reset")
                        .executes(c -> reset(c.getSource().getPlayerOrException(), null))
                        .then(topic().executes(c -> reset(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "topic")))))
                .then(Commands.literal("off").executes(c -> setEnabled(c.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("on").executes(c -> setEnabled(c.getSource().getPlayerOrException(), true)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> topic() {
        return Commands.argument("topic", StringArgumentType.word()).suggests(TOPICS);
    }

    private static int list(ServerPlayer player) {
        Set<String> seen = TutorialManager.seen(player);
        player.sendSystemMessage(Component.literal("§6Tips §7(/dnd info show <topic>, reset, off, on)"));
        for (Tutorial t : Tutorial.values()) {
            String mark = seen.contains(t.name()) ? "§a✔ " : "§8○ ";
            player.sendSystemMessage(Component.literal(mark + "§f" + t.name().toLowerCase() + " §7- " + t.title));
        }
        return 1;
    }

    private static int show(ServerPlayer player, String name) {
        Tutorial tutorial = Tutorial.fromName(name);
        if (tutorial == null) {
            player.sendSystemMessage(Component.literal("§cUnknown topic: " + name));
            return 0;
        }
        player.sendSystemMessage(Component.literal("§6" + tutorial.title + ": §f").append(tutorial.text()));
        return 1;
    }

    private static int reset(ServerPlayer player, String name) {
        Set<String> seen = TutorialManager.seen(player);
        if (name == null) {
            seen.clear();
        } else {
            Tutorial tutorial = Tutorial.fromName(name);
            if (tutorial == null) return 0;
            seen.remove(tutorial.name());
        }
        TutorialManager.save(player, seen);
        player.sendSystemMessage(Component.literal("§aTips reset."));
        return 1;
    }

    private static int setEnabled(ServerPlayer player, boolean enabled) {
        Set<String> seen = TutorialManager.seen(player);
        if (enabled) seen.remove(TutorialManager.OFF);
        else seen.add(TutorialManager.OFF);
        TutorialManager.save(player, seen);
        player.sendSystemMessage(Component.literal("§aTip popups " + (enabled ? "on." : "off.")));
        return 1;
    }
}