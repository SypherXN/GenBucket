package com.reliableplugins.genbucket.hook.buildcheck;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * WorldGuard adapter, resolved reflectively so the build carries no WorldGuard
 * or WorldEdit dependency. Only instantiated when WorldGuard is installed.
 *
 * Two APIs are tried in order:
 *  - WorldGuard 6: WorldGuardPlugin#canBuild(Player, Location).
 *  - WorldGuard 7: WorldGuard#getInstance().getPlatform().getRegionContainer()
 *    .createQuery().testBuild(com.sk89q.worldedit.util.Location,
 *    RegionAssociable, StateFlag...), with the Bukkit location adapted through
 *    BukkitAdapter#adapt(Location) and the player wrapped by
 *    WorldGuardPlugin#wrapPlayer(Player).
 *
 * WorldGuard 7's query location is a WorldEdit Location, so a plain
 * {@code org.bukkit.Location} argument never matches the signature and cannot
 * be passed directly; both are resolved by name because those classes are not
 * on this plugin's compile classpath.
 *
 * If neither resolves, the region cannot be evaluated, so the check reports
 * "unknown" and the placement is refused (fail closed) rather than allowed.
 */
public class WorldGuardCheck implements ClaimProtection {

    private static final String WE_LOCATION = "com.sk89q.worldedit.util.Location";
    private static final String REGION_ASSOCIABLE = "com.sk89q.worldguard.protection.association.RegionAssociable";
    private static final String STATE_FLAG = "com.sk89q.worldguard.protection.flags.StateFlag";

    private final Object worldGuardPlugin;

    // WorldGuard 6 path.
    private final Method canBuild;

    // WorldGuard 7 path.
    private final Object regionQuery;
    private final Method testBuild;
    private final boolean testBuildVarargs;
    private final Method wrapPlayer;
    private final Method adaptLocation;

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

        if (legacy != null) {
            this.regionQuery = null;
            this.testBuild = null;
            this.testBuildVarargs = false;
            this.wrapPlayer = null;
            this.adaptLocation = null;
            return;
        }

        try {
            ClassLoader loader = worldGuard.getClass().getClassLoader();
            Class<?> worldGuardClass = Class.forName("com.sk89q.worldguard.WorldGuard", true, loader);
            Object instance = worldGuardClass.getMethod("getInstance").invoke(null);
            Object platform = worldGuardClass.getMethod("getPlatform").invoke(instance);

            // The runtime impl classes are not public, so the methods looked up
            // on them must be unlocked before they can be invoked.
            Method getRegionContainer = platform.getClass().getMethod("getRegionContainer");
            getRegionContainer.trySetAccessible();
            Object container = getRegionContainer.invoke(platform);
            Method createQuery = container.getClass().getMethod("createQuery");
            createQuery.trySetAccessible();
            Object query = createQuery.invoke(container);

            Method found = findTestBuild(query.getClass());
            found.trySetAccessible();
            Class<?>[] params = found.getParameterTypes();

            Class<?> bukkitAdapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter", true, loader);

            this.regionQuery = query;
            this.testBuild = found;
            this.testBuildVarargs = params.length > 2 && params[params.length - 1].isArray();
            this.wrapPlayer = worldGuard.getClass().getMethod("wrapPlayer", Player.class);
            this.adaptLocation = bukkitAdapter.getMethod("adapt", Location.class);
        } catch (ReflectiveOperationException | RuntimeException error) {
            throw new IllegalStateException(
                    "WorldGuard API not supported: neither canBuild(Player, Location) (WG6) nor "
                            + "RegionQuery#testBuild(we Location, RegionAssociable, StateFlag...) (WG7) resolved",
                    error);
        }
    }

    private static Method findTestBuild(Class<?> queryClass) throws NoSuchMethodException {
        for (Method method : queryClass.getMethods()) {
            if (!method.getName().equals("testBuild")) continue;
            Class<?>[] params = method.getParameterTypes();
            if (params.length < 2) continue;
            if (!params[0].getName().equals(WE_LOCATION)) continue;
            if (!params[1].getName().equals(REGION_ASSOCIABLE)) continue;
            if (params.length == 2) return method;
            if (params.length == 3
                    && params[2].isArray()
                    && params[2].getComponentType().getName().equals(STATE_FLAG)) {
                return method;
            }
        }
        throw new NoSuchMethodException("testBuild(" + WE_LOCATION + ", " + REGION_ASSOCIABLE + ", StateFlag...)");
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
                Object adapted = adaptLocation.invoke(null, location);
                Object associable = wrapPlayer.invoke(worldGuardPlugin, player);
                if (testBuildVarargs) {
                    Class<?>[] params = testBuild.getParameterTypes();
                    Object flags = Array.newInstance(params[params.length - 1].getComponentType(), 0);
                    inputs.roleAllowsBuild = (boolean) testBuild.invoke(regionQuery, adapted, associable, flags);
                } else {
                    inputs.roleAllowsBuild = (boolean) testBuild.invoke(regionQuery, adapted, associable);
                }
            }
            return inputs;
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException error) {
            inputs.claimKnown = false;
            return inputs;
        }
    }
}
