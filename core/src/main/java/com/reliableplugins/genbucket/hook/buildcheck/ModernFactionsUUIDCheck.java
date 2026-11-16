package com.reliableplugins.genbucket.hook.buildcheck;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * FactionsUUID 4.x adapter, isolated from the legacy Saber/Factions API.
 * Reports facts only; {@link PlacementPolicy} decides.
 */
public final class ModernFactionsUUIDCheck implements ClaimProtection {
    private final GenBucket plugin;
    private final Object factions;
    private final Object players;
    private final Object buildAction;
    private final Method getAt;
    private final Method getPlayer;
    private final Method playerFaction;
    private final Method factionId;
    private final Method factionTag;
    private final Method isWilderness;
    private final Method denyBuild;

    public ModernFactionsUUIDCheck(GenBucket plugin) {
        this.plugin = plugin;
        // Resolve once at startup so older Factions servers need no modern API classes.
        try {
            ClassLoader loader = plugin.getServer().getPluginManager().getPlugin("FactionsUUID")
                    .getClass().getClassLoader();
            Class<?> factionsType = loader.loadClass("dev.kitteh.factions.Factions");
            Class<?> playersType = loader.loadClass("dev.kitteh.factions.FPlayers");
            Class<?> playerType = loader.loadClass("dev.kitteh.factions.FPlayer");
            Class<?> factionType = loader.loadClass("dev.kitteh.factions.Faction");
            Class<?> actionType = loader.loadClass("dev.kitteh.factions.permissible.PermissibleAction");
            factions = factionsType.getMethod("factions").invoke(null);
            players = playersType.getMethod("fPlayers").invoke(null);
            if (factions == null || players == null) {
                throw new IllegalStateException("FactionsUUID API is not initialized");
            }
            getAt = factionsType.getMethod("getAt", Location.class);
            getPlayer = playersType.getMethod("get", UUID.class);
            playerFaction = playerType.getMethod("faction");
            factionId = factionType.getMethod("id");
            factionTag = factionType.getMethod("tag");
            isWilderness = factionType.getMethod("isWilderness");
            buildAction = loader.loadClass("dev.kitteh.factions.permissible.PermissibleActions")
                    .getField("BUILD").get(null);
            denyBuild = loader.loadClass("dev.kitteh.factions.protection.Protection")
                    .getMethod("denyBuildOrDestroyBlock", Player.class, Location.class, actionType, boolean.class);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Unable to resolve FactionsUUID 4.x API", error);
        }
    }

    @Override
    public PlacementPolicy.Inputs inspect(Player player, Location location) {
        PlacementPolicy.Inputs inputs = PlacementPolicy.Inputs.known();
        try {
            Object faction = getAt.invoke(factions, location);
            if (faction == null) {
                inputs.claimKnown = false;
                return inputs;
            }

            inputs.wilderness = (boolean) isWilderness.invoke(faction);
            inputs.blockedFaction = plugin.getConfig().getStringList("settings.blocked-factions")
                    .contains(factionTag.invoke(faction));

            Object ownFaction = playerFaction.invoke(getPlayer.invoke(players, player.getUniqueId()));
            inputs.sameFaction = ownFaction != null
                    && factionId.invoke(faction).equals(factionId.invoke(ownFaction));

            inputs.roleAllowsBuild = !(boolean) denyBuild.invoke(null, player, location, buildAction, true);
            return inputs;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Unable to check FactionsUUID build permission", error);
        }
    }
}
