package com.reliableplugins.genbucket.hook.buildcheck;

import com.massivecraft.factions.Board;
import com.massivecraft.factions.FLocation;
import com.massivecraft.factions.FPlayer;
import com.massivecraft.factions.FPlayers;
import com.massivecraft.factions.Faction;
import com.massivecraft.factions.listeners.FactionsBlockListener;
import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * SaberFactions adapter (plugin name "Factions", 4.2.5).
 *
 * The class keeps its historical name so existing configs/links still line up,
 * but it now only reports facts; {@link PlacementPolicy} decides.
 *
 * SafeZone/WarZone and faction role rules are read explicitly *and* the whole
 * thing is cross-checked against Saber's canonical
 * {@code playerCanBuildDestroyBlock}, so a future change on either side still
 * denies rather than allows.
 */
public class FactionUUIDCheck implements ClaimProtection {

    private final GenBucket plugin;

    public FactionUUIDCheck(GenBucket plugin) {
        this.plugin = plugin;
        if (Board.getInstance() == null || FPlayers.getInstance() == null) {
            throw new IllegalStateException("Factions API is not initialized");
        }
    }

    @Override
    public PlacementPolicy.Inputs inspect(Player player, Location location) {
        PlacementPolicy.Inputs inputs = PlacementPolicy.Inputs.known();

        Faction faction = Board.getInstance().getFactionAt(new FLocation(location));
        if (faction == null) {
            inputs.claimKnown = false;
            return inputs;
        }

        inputs.wilderness = faction.isWilderness();
        inputs.safeZone = faction.isSafeZone();
        inputs.warZone = faction.isWarZone();
        inputs.blockedFaction = plugin.getConfig().getStringList("settings.blocked-factions")
                .contains(faction.getTag());

        FPlayer fPlayer = FPlayers.getInstance().getByPlayer(player);
        String ownFactionId = fPlayer == null ? null : fPlayer.getFactionId();
        inputs.sameFaction = ownFactionId != null && ownFactionId.equals(faction.getId());

        // Canonical Saber check: honours roles, ownership, zones and bypasses.
        inputs.roleAllowsBuild = FactionsBlockListener.playerCanBuildDestroyBlock(player, location, "build", true);

        return inputs;
    }
}
