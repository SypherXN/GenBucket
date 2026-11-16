package com.reliableplugins.genbucket.hook.buildcheck;

import com.reliableplugins.genbucket.policy.PlacementPolicy;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * One claim-protection source (SaberFactions, FactionsUUID...).
 * Implementations only gather facts; PlacementPolicy owns the verdict so that
 * placement and per-block generation cannot disagree.
 */
public interface ClaimProtection {

    /**
     * Describes the claim at this location for this player.
     * Implementations must throw (never silently allow) when the API is broken;
     * BuildCheckHook turns a throw into a denial.
     */
    PlacementPolicy.Inputs inspect(Player player, Location location);
}
