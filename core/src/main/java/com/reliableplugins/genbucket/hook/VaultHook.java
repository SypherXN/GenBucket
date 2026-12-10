package com.reliableplugins.genbucket.hook;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.policy.Purchase;
import com.reliableplugins.genbucket.util.Message;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Economy bridge. Detection goes through the Bukkit services manager rather
 * than a plugin name, because the provider may be Vault, VaultUnlocked or
 * EssentialsX's own service registration. Absence of provider is not fatal for
 * free buckets, but it fails closed for any bucket with a cost.
 */
public class VaultHook implements PluginHook {

    private Economy economy;

    @Override
    public VaultHook setup(GenBucket plugin) {
        RegisteredServiceProvider<Economy> registration =
                plugin.getServer().getServicesManager().getRegistration(Economy.class);
        if (registration == null) {
            plugin.getLogger().warning("No Vault economy service found - paid GenBuckets will be refused until one registers.");
            return null;
        }
        economy = registration.getProvider();
        return economy == null ? null : this;
    }

    public boolean available() {
        return economy != null;
    }

    public Purchase.Outcome charge(Player player, double cost) {
        Purchase.Outcome outcome = Purchase.charge(money(player), cost);
        if (outcome == Purchase.Outcome.ECONOMY_UNAVAILABLE) {
            player.sendMessage(Message.ERROR_NO_ECONOMY.getMessage());
        } else if (outcome == Purchase.Outcome.WITHDRAW_FAILED) {
            player.sendMessage(Message.ERROR_WITHDRAW_FAILED.getMessage());
        } else if (outcome == Purchase.Outcome.INSUFFICIENT_FUNDS) {
            player.sendMessage(Message.NOT_ENOUGH_MONEY.getMessage());
        }
        return outcome;
    }

    public boolean refund(Player player, double cost) {
        return Purchase.refund(money(player), cost);
    }

    private Purchase.Money money(Player player) {
        if (economy == null) return null;
        return new Purchase.Money() {
            @Override
            public boolean has(double amount) {
                return economy.has(player, amount);
            }

            @Override
            public boolean withdraw(double amount) {
                return economy.withdrawPlayer(player, amount).transactionSuccess();
            }

            @Override
            public boolean deposit(double amount) {
                EconomyResponse response = economy.depositPlayer(player, amount);
                return response.transactionSuccess();
            }
        };
    }

    /** Empty: this hook is service based, HookManager calls setup() directly. */
    @Override
    public String[] getPlugins() {
        return new String[0];
    }

    @Override
    public String getName() {
        return "vault";
    }
}
