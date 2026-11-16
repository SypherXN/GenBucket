package com.reliableplugins.genbucket.generator.impl;

import com.reliableplugins.genbucket.GenBucket;
import com.reliableplugins.genbucket.api.GenBucketGenerateEvent;
import com.reliableplugins.genbucket.api.GenBucketPlaceEvent;
import com.reliableplugins.genbucket.generator.Generator;
import com.reliableplugins.genbucket.generator.data.GeneratorData;
import com.reliableplugins.genbucket.hook.VaultHook;
import com.reliableplugins.genbucket.hook.combat.CombatLogXHook;
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import com.reliableplugins.genbucket.policy.Purchase;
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

        Purchase.Outcome outcome = vault == null ? Purchase.charge(null, getCost()) : vault.charge(player, getCost());
        if (!outcome.charged()) {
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
        if (world == null) {
            data.setIndex(getMaxBlocks());
            return;
        }

        Player player = data.getPlayer();
        if (player == null) {
            // Owner offline: hold position rather than generate without checks.
            return;
        }

        int y = data.getY() - data.getIndex();
        Block block = world.getBlockAt(data.getX(), y, data.getZ());

        if (y <= CompatUtils.getMinHeight(world) || !validMaterials.contains(block.getType().name())) {
            data.setIndex(getMaxBlocks());
            return;
        }

        // Claims can change mid-generation; re-check every block we touch.
        if (getPlugin().getHookManager().getBuildChecks().buildFailed(player, block.getLocation())) {
            data.setIndex(getMaxBlocks());
            return;
        }

        GenBucketGenerateEvent event = new GenBucketGenerateEvent(player, getXMaterial(), data.getIndex(),
                getGeneratorType());
        getPlugin().getServer().getPluginManager().callEvent(event);
        if (event.isCancelled() || !player.isOnline()) {
            data.setIndex(getMaxBlocks());
            return;
        }

        BlockUtil.set(world, block.getX(), block.getY(), block.getZ(), getXMaterial());
    }

    private void refund(Player player, VaultHook vault) {
        if (vault == null || getCost() <= 0) return;
        if (vault.refund(player, getCost())) {
            player.sendMessage(Message.GEN_REPAID.getMessage());
        } else {
            getPlugin().getLogger().severe(String.format(
                    "Could not refund %d to %s for an abandoned GenBucket - refund manually.",
                    getCost(), player.getName()));
            player.sendMessage(Message.GEN_REFUND_FAILED.getMessage());
        }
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
