package com.reliableplugins.genbucket.command.impl;

import com.reliableplugins.genbucket.command.AbstractCommand;
import com.reliableplugins.genbucket.command.CommandBuilder;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.util.Util;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

@CommandBuilder(label = "give", alias = "g", permission = "genbucket.give")
public class CommandGive extends AbstractCommand {

    @Override
    public void execute(CommandSender sender, String[] args) {

        // [player] [type] [amount]

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "/genbucket give [player] [type] [amount]");
            return;
        }

        int amount = 1;
        if (args.length > 2) {
            try {
                amount = Math.min(2304, Math.max(1, Integer.parseInt(args[2])));
            } catch (NumberFormatException ignored) {
            }
        }

        Player target = plugin.getServer().getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(String.format(ChatColor.RED + "Could not find the player '%s'", args[0]));
            return;
        }

        Generator generator = plugin.getGeneratorMap().get(args[1].toLowerCase());
        if (generator == null) {
            sender.sendMessage(String.format(ChatColor.RED + "Could not find GenBucket type '%s' ", args[1]));
            return;
        }

        int undelivered = 0;
        for (int i = 0; i < amount; i++) {
            ItemStack itemStack = Util.setNameAndLore(new ItemStack(generator.getItemType()),
                    generator.getName(), generator.getLore());
            Util.tagBucket(itemStack, generator.getKey());
            if (generator.isGlow()) {
                Util.addGlow(itemStack);
            }
            for (ItemStack leftover : target.getInventory().addItem(itemStack).values()) {
                undelivered += leftover.getAmount();
            }
        }

        sender.sendMessage(String.format(ChatColor.GREEN + "Gave %d x %s to %s",
                amount - undelivered, generator.getName(), target.getName()));
        if (undelivered > 0) {
            sender.sendMessage(String.format(ChatColor.RED + "%d x %s did not fit in %s's inventory",
                    undelivered, generator.getName(), target.getName()));
        }
    }
}
