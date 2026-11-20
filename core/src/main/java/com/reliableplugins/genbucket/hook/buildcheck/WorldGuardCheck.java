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
 * Two APIs are tried in order:
 *  - WorldGuard 6: WorldGuardPlugin#canBuild(Player, Location).
 *  - WorldGuard 7: WorldGuard#getInstance().getPlatform().getRegionContainer()
 *    .createQuery().testBuild(Location, RegionAssociable), with the player
 *    wrapped by WorldGuardPlugin#wrapPlayer(Player).
 *
 * If neither resolves, the region cannot be evaluated, so the check reports
 * "unknown" and the placement is refused (fail closed) rather than allowed.
 */
public class WorldGuardCheck implements ClaimProtection {

    private final Object worldGuardPlugin;

    // WorldGuard 6 path.
    private final Method canBuild;

    // WorldGuard 7 path.
    private final Object regionQuery;
    private final Method testBuild;
    private final Method wrapPlayer;

    public WorldGuardCheck(GenBucket plugin) {
        Plugin worldGuard = plugin.getServer().getPluginManager().getPlugin("WorldGuard");
        if (worldGuard == null) {
            throw new IllegalStateException("WorldGuard plugin is not available");
        }
        this.worldGuardPlugin = worldGuard;

        Method legacy = null;
        try {
            legacy = worldGuard.getClass().getMethod("canBuild", Player.class, Location.class);
        } catch (NoSuchMethodException ignored) {
            // WorldGuard 7 dropped it; use the region query below.
        }
        this.canBuild = legacy;

        if (legacy == null) {
            try {
                Class<?> worldGuardClass = Class.forName("com.sk89q.worldguard.WorldGuard", true,
                        worldGuard.getClass().getClassLoader());
                Object instance = worldGuardClass.getMethod("getInstance").invoke(null);
                Object platform = worldGuardClass.getMethod("getPlatform").invoke(instance);
                Object container = platform.getClass().getMethod("getRegionContainer").invoke(platform);
                Object query = container.getClass().getMethod("createQuery").invoke(container);
                this.regionQuery = query;
                this.testBuild = findTestBuild(query.getClass());
                this.wrapPlayer = worldGuard.getClass().getMethod("wrapPlayer", Player.class);
            } catch (ReflectiveOperationException | RuntimeException error) {
                throw new IllegalStateException(
                        "WorldGuard API not supported: canBuild(Player, Location) and testBuild(Location, RegionAssociable) are missing",
                        error);
            }
        } else {
            this.regionQuery = null;
            this.testBuild = null;
            this.wrapPlayer = null;
        }
    }

    private static Method findTestBuild(Class<?> queryClass) throws NoSuchMethodException {
        for (Method method : queryClass.getMethods()) {
            if (!method.getName().equals("testBuild")) continue;
            Class<?>[] params = method.getParameterTypes();
            if (params.length == 2 && params[0].isAssignableFrom(Location.class)) {
                return method;
            }
        }
        throw new NoSuchMethodException("testBuild(Location, RegionAssociable)");
    }

    @Override
    public PlacementPolicy.Inputs inspect(Player player, Location location) {
        PlacementPolicy.Inputs inputs = PlacementPolicy.Inputs.known();
        // A region check has no opinion on factions/wilderness.
        inputs.classifiesClaim = false;
        try {
            if (canBuild != null) {
                inputs.roleAllowsBuild = (boolean) canBuild.invoke(worldGuardPlugin, player, location);
            } else {
                Object associable = wrapPlayer.invoke(worldGuardPlugin, player);
                inputs.roleAllowsBuild = (boolean) testBuild.invoke(regionQuery, location, associable);
            }
            return inputs;
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException error) {
            inputs.claimKnown = false;
            return inputs;
        }
    }
}
