package com.reliableplugins.genbucket.generator.impl;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.api.GenBucketPlaceEvent;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.hook.VaultHook;
import com.reliableplugins.genbucket.hook.combat.CombatLogXHook;
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import com.reliableplugins.genbucket.util.BlockUtil;
import com.reliableplugins.genbucket.util.CompatUtils;
import com.reliableplugins.genbucket.util.Message;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;

public class Vertical extends Generator {

    private final Set<String> validMaterials = new HashSet<>();
    private boolean patch = false;
    private boolean bypassLavaWater = false;

    public Vertical(GenBucket plugin) {
        super(plugin);
        validMaterials.add("AIR");
        validMaterials.add("CAVE_AIR");
        validMaterials.add("VOID_AIR");
    }

    @Override
    public boolean onPlace(GeneratorData data, Player player, Location location) {
        CombatLogXHook combatLogHook = getPlugin().getHookManager().getCombat();
        if (combatLogHook != null && combatLogHook.isInCombat(player)) {
            player.sendMessage(Message.PLAYER_CANT_GEN_IN_COMBAT.getMessage());
            return false;
        }

        // Permission first, money last: nothing may be charged for a placement
        // that the claim rules are going to refuse.
        PlacementPolicy.Denial denial = getPlugin().getHookManager().getBuildChecks().check(player, location);
        if (getPlugin().getHookManager().getBuildChecks().explain(player, denial)) {
            return false;
        }

        VaultHook vault = getPlugin().getHookManager().getVault();

        // Validate everything that can fail before any money moves.
        Material material = getXMaterial();
        Block firstBlock = location.getBlock();
        if (material == null || !material.isBlock() || !BlockUtil.isReplaceable(firstBlock)) {
            player.sendMessage(Message.PLAYER_CANT_GEN_HERE.getMessage());
            return false;
        }

        if (!chargePlacement(player, vault)) {
            return false;
        }

        GenBucketPlaceEvent event = new GenBucketPlaceEvent(player, material, getGeneratorType());
        getPlugin().getServer().getPluginManager().callEvent(event);

        // Listeners can cancel, move the claim or disconnect the owner, so the
        // verdict is recomputed before anything is written.
        if (event.isCancelled() || !player.isOnline()
                || getPlugin().getHookManager().getBuildChecks().buildFailed(player, location)
                || !BlockUtil.set(firstBlock.getWorld(), firstBlock.getX(), firstBlock.getY(), firstBlock.getZ(), material)) {
            refund(player, vault);
            return false;
        }
        return true;
    }

    @Override
    public void onTick(GeneratorData data) {
        World world = getPlugin().getServer().getWorld(data.getWorld());
        if (world == null) return;

        Player player = data.getPlayer();
        if (player == null) {
            // Owner offline: hold position rather than generate without checks.
            return;
        }

        int nextIndex = data.getIndex() + 1;
        int x = data.getX();
        int z = data.getZ();
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return;
        int y = data.getY() - nextIndex;
        if (y <= CompatUtils.getMinHeight(world)) {
            data.setIndex(getMaxBlocks());
            return;
        }

        Block block = world.getBlockAt(x, y, z);
        if (!validMaterials.contains(block.getType().name())) {
            data.setIndex(getMaxBlocks());
            return;
        }

        generateBlock(data, player, block, nextIndex);
    }

    public void setPatch(boolean patch) {
        if (patch && getXMaterial() != null) {
            validMaterials.add(getXMaterial().name());
            this.patch = true;
        }
    }

    public void setBypassLavaWater(boolean bypass) {
        if (bypass) {
            validMaterials.add(Material.WATER.name());
            validMaterials.add(Material.LAVA.name());
            validMaterials.add("STATIONARY_WATER");
            validMaterials.add("STATIONARY_LAVA");
            this.bypassLavaWater = true;
        }
    }
}
