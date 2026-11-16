package com.reliableplugins.genbucket.hook;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.hook.buildcheck.ClaimProtection;
import com.reliableplugins.genbucket.hook.buildcheck.FactionUUIDCheck;
import com.reliableplugins.genbucket.hook.buildcheck.ModernFactionsUUIDCheck;
import com.reliableplugins.genbucket.hook.buildcheck.WorldGuardCheck;
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import com.reliableplugins.genbucket.util.Message;
import com.reliableplugins.genbucket.util.Util;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Single entry point for "may this GenBucket change this block?".
 * Called on placement and again for every generated block, so a claim that
 * changes hands mid-generation stops the bucket instead of leaking blocks.
 */
public class BuildCheckHook implements PluginHook {

    private final List<ClaimProtection> protections = new ArrayList<>();
    private GenBucket plugin;
    private boolean factionsAvailable;

    @Override
    public BuildCheckHook setup(GenBucket plugin) {
        this.plugin = plugin;
        protections.clear();
        factionsAvailable = false;

        if (Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            try {
                protections.add(new WorldGuardCheck(plugin));
            } catch (LinkageError | RuntimeException error) {
                plugin.getLogger().log(Level.SEVERE,
                        "Unable to initialize the WorldGuard integration. GenBuckets will be refused.", error);
                factionsAvailable = false;
                return this;
            }
        }

        if (Bukkit.getPluginManager().isPluginEnabled("FactionsUUID")) {
            try {
                protections.add(new ModernFactionsUUIDCheck(plugin));
                factionsAvailable = true;
            } catch (LinkageError | RuntimeException error) {
                plugin.getLogger().log(Level.SEVERE,
                        "Unable to initialize the FactionsUUID integration. GenBuckets will be refused.", error);
            }
        } else if (Bukkit.getPluginManager().isPluginEnabled("Factions")) {
            try {
                protections.add(new FactionUUIDCheck(plugin));
                factionsAvailable = true;
            } catch (LinkageError | RuntimeException error) {
                plugin.getLogger().log(Level.SEVERE,
                        "Unable to initialize the SaberFactions integration. GenBuckets will be refused.", error);
            }
        }

        return this;
    }

    public boolean isProtectionAvailable() {
        return factionsAvailable;
    }

    /** True when the player may not generate here. */
    public boolean buildFailed(Player player, Location location) {
        return check(player, location) != PlacementPolicy.Denial.NONE;
    }

    /**
     * Verdict plus the reason, so callers can log or message precisely.
     * Never throws: a broken integration is a denial.
     */
    public PlacementPolicy.Denial check(Player player, Location location) {
        if (location == null || location.getWorld() == null) return PlacementPolicy.Denial.NO_CLAIM_DATA;
        if (player == null) return PlacementPolicy.Denial.NO_CLAIM_DATA;

        boolean allowWilderness = plugin.getConfig().getBoolean("settings.allow-wilderness-gen", false);
        boolean sameFactionOnly = plugin.getConfig().getBoolean("settings.same-faction-only-gen", true);

        // Fail closed: without a working protection integration there is no way
        // to honour claim restrictions, so every change is refused. Config
        // cannot substitute for a missing integration because only the
        // integration can report SafeZone/WarZone.
        if (!protectionAvailable()) {
            return PlacementPolicy.Denial.NO_CLAIM_DATA;
        }

        PlacementPolicy.Inputs inputs = new PlacementPolicy.Inputs();
        inputs.claimKnown = true;
        inputs.insideWorldBorder = insideWorldBorder(location);
        inputs.allowWildernessGen = allowWilderness;
        inputs.sameFactionOnlyGen = sameFactionOnly;
        inputs.wilderness = true;

        for (ClaimProtection protection : protections) {
            try {
                PlacementPolicy.Inputs found = protection.inspect(player, location);
                if (found == null) return PlacementPolicy.Denial.NO_CLAIM_DATA;
                inputs.claimKnown = inputs.claimKnown && found.claimKnown;
                if (found.classifiesClaim) {
                    // Only sources that really classify the claim may narrow
                    // the wilderness/same-faction facts; a region check has no
                    // opinion and must stay neutral.
                    inputs.wilderness = inputs.wilderness && found.wilderness;
                    inputs.sameFaction = inputs.sameFaction || found.sameFaction;
                }
                inputs.safeZone = inputs.safeZone || found.safeZone;
                inputs.warZone = inputs.warZone || found.warZone;
                inputs.blockedFaction = inputs.blockedFaction || found.blockedFaction;
                inputs.roleAllowsBuild = inputs.roleAllowsBuild && found.roleAllowsBuild;
            } catch (LinkageError | RuntimeException error) {
                plugin.getLogger().log(Level.SEVERE,
                        "Unable to verify GenBucket build permission; change blocked.", error);
                return PlacementPolicy.Denial.NO_CLAIM_DATA;
            }
        }

        return PlacementPolicy.evaluate(inputs);
    }

    private boolean protectionAvailable() {
        return !protections.isEmpty() && factionsAvailable;
    }

    /** Sends the configured message for a denial and returns whether it denied. */
    public boolean explain(Player player, PlacementPolicy.Denial denial) {
        if (denial == null || !denial.denied()) return false;
        if (player != null && denial.getMessageKey() != null) {
            player.sendMessage(Util.color(Message.byConfig(denial.getMessageKey(), Message.PLAYER_CANT_GEN_HERE.getMessage())));
        }
        return true;
    }

    private boolean insideWorldBorder(Location location) {
        WorldBorder border = location.getWorld().getWorldBorder();
        double size = border.getSize() / 2.0;
        double x = location.getX() - border.getCenter().getX();
        double z = location.getZ() - border.getCenter().getZ();
        return !(x >= size || -x > size || z >= size || -z > size);
    }

    @Override
    public String[] getPlugins() {
        return new String[]{"Factions", "FactionsUUID"};
    }

    @Override
    public String getName() {
        return "buildcheck";
    }
}
