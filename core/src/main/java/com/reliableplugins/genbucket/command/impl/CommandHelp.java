package com.reliableplugins.genbucket.command.impl;

import com.reliableplugins.genbucket.command.AbstractCommand;
import com.reliableplugins.genbucket.command.CommandBuilder;
import com.reliableplugins.genbucket.util.Util;
import org.bukkit.command.CommandSender;

@CommandBuilder(label = "help", alias = {"h"}, permission = "genbucket.help", description = "basic help command")
public class CommandHelp extends AbstractCommand {

    private final BaseCommand baseCommand;

    public CommandHelp(BaseCommand baseCommand) {
        this.baseCommand = baseCommand;
    }

    @Override
    public void execute(CommandSender sender, String[] args) {

        AbstractCommand[] commands = baseCommand.getCommands().toArray(new AbstractCommand[0]);

        int perPage = 5;
        int maxPage = (int) Math.ceil(commands.length / (double) perPage);
        int page = 0;
        if (args.length != 0) {
            try {
                page = Math.max(1, Math.min(maxPage, Integer.parseInt(args[0]))) - 1;
            } catch (NumberFormatException ignored) {
            }
        }

        String header = "&7&m----------&7[ &2GenBucket &a%d&7/&a%d &7]&m----------";
        sender.sendMessage(Util.color(String.format(header, page + 1, maxPage)));

        for (int i = page * perPage; i < (page * perPage) + perPage; i++) {
            if (i > commands.length - 1) continue;
            AbstractCommand command = commands[i];

            // Plain text instead of the legacy Bungee hover component, which is
            // not present on current Paper-based servers.
            String line = "&2/genbucket %s &a%s &7(%s)";
            sender.sendMessage(Util.color(String.format(line,
                    command.getLabel(), command.getDescription(), command.getPermission())));
        }
    }
}
