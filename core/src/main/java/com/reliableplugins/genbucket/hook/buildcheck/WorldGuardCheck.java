package com.reliableplugins.genbucket.hook.buildcheck;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * WorldGuard adapter, resolved reflectively so the build carries no WorldGuard
 * or WorldEdit dependency. Only instantiated when WorldGuard is installed.
 *
 * Uses WorldGuardPlugin#canBuild(Player, Location), which honours region
 * membership, the BUILD flag and player bypass. If that method is unavailable
 * the region cannot be evaluated, so the check reports "unknown" and the
 * placement is refused (fail closed) rather than allowed.
 */
public class WorldGuardCheck implements ClaimProtection {

    private final Object worldGuardPlugin;
    private final Method canBuild;

    public WorldGuardCheck(GenBucket plugin) {
        Plugin worldGuard = plugin.getServer().getPluginManager().getPlugin("WorldGuard");
        if (worldGuard == null) {
            throw new IllegalStateException("WorldGuard plugin is not available");
        }
        this.worldGuardPlugin = worldGuard;
        try {
            this.canBuild = worldGuard.getClass().getMethod("canBuild", Player.class, Location.class);
        } catch (NoSuchMethodException error) {
            throw new IllegalStateException("WorldGuard API not supported: canBuild(Player, Location) is missing", error);
        }
    }

    @Override
    public PlacementPolicy.Inputs inspect(Player player, Location location) {
        PlacementPolicy.Inputs inputs = PlacementPolicy.Inputs.known();
        // A region check has no opinion on factions/wilderness.
        inputs.classifiesClaim = false;
        try {
            inputs.roleAllowsBuild = (boolean) canBuild.invoke(worldGuardPlugin, player, location);
            return inputs;
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException error) {
            inputs.claimKnown = false;
            return inputs;
        }
    }
}
