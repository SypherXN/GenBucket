package com.reliableplugins.genbucket.policy;

/**
 * Pure decision table for "may this GenBucket touch this location?".
 *
 * Kept free of Bukkit types so it can be unit checked without a server
 * (see tools/SelfCheck.java). Every adapter (SaberFactions, FactionsUUID,
 * WorldGuard, world border) gathers the inputs and delegates the verdict here,
 * so claim rules cannot drift between placement and per-block generation.
 *
 * Fail-closed rules:
 *  - unknown claim data denies (claimKnown == false)
 *  - SafeZone and WarZone always deny
 *  - a faction-role denial always denies
 */
public final class PlacementPolicy {

    public enum Denial {
        NONE(null),
        NO_CLAIM_DATA("player-cant-gen-here"),
        WORLD_BORDER("player-cant-gen-here"),
        WILDERNESS("gen-wilderness"),
        OTHER_FACTION("player-cant-gen-here"),
        SAFE_ZONE("player-cant-gen-here"),
        WAR_ZONE("player-cant-gen-here"),
        BLOCKED_FACTION("player-cant-gen-here"),
        ROLE("player-cant-gen-here");

        private final String messageKey;

        Denial(String messageKey) {
            this.messageKey = messageKey;
        }

        /** Config key under `messages:` used to explain the denial, null when allowed. */
        public String getMessageKey() {
            return messageKey;
        }

        public boolean denied() {
            return this != NONE;
        }
    }

    public static final class Inputs {
        /** False when the protection integration is missing or threw. */
        public boolean claimKnown;
        /** True when this source classifies the claim (factions do, regions do not). */
        public boolean classifiesClaim;
        public boolean insideWorldBorder = true;
        public boolean wilderness;
        public boolean sameFaction;
        public boolean safeZone;
        public boolean warZone;
        public boolean blockedFaction;
        public boolean roleAllowsBuild = true;
        public boolean allowWildernessGen;
        public boolean sameFactionOnlyGen = true;

        public static Inputs known() {
            Inputs inputs = new Inputs();
            inputs.claimKnown = true;
            inputs.classifiesClaim = true;
            return inputs;
        }

        public static Inputs unknown() {
            return new Inputs();
        }
    }

    private PlacementPolicy() {
    }

    public static Denial evaluate(Inputs in) {
        if (in == null || !in.claimKnown) return Denial.NO_CLAIM_DATA;
        if (!in.insideWorldBorder) return Denial.WORLD_BORDER;
        if (in.safeZone) return Denial.SAFE_ZONE;
        if (in.warZone) return Denial.WAR_ZONE;
        if (in.blockedFaction) return Denial.BLOCKED_FACTION;
        if (!in.roleAllowsBuild) return Denial.ROLE;
        if (in.wilderness && !in.allowWildernessGen) return Denial.WILDERNESS;
        // A factionless player can share the wilderness faction's id, so
        // "same faction" alone must never allow wilderness in this mode.
        if (in.sameFactionOnlyGen && (in.wilderness || !in.sameFaction)) return Denial.OTHER_FACTION;
        return Denial.NONE;
    }
}
