/*
 * Dependency-free checks for the pure GenBucket rules.
 *
 *   pwsh -File tools/self-check.ps1
 *
 * Covers the parts of the plugin that were changed and can be proven without a
 * running server: claim/permission verdicts (fail closed, SafeZone/WarZone,
 * roles, wilderness policy) and the charge/refund ordering.
 */
import com.reliableplugins.genbucket.policy.PlacementPolicy;
import com.reliableplugins.genbucket.policy.Purchase;

public final class SelfCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        claims();
        money();
        System.out.println(failures == 0 ? "SelfCheck: PASS" : "SelfCheck: FAIL (" + failures + ")");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void claims() {
        // No protection integration -> deny (fail closed).
        expect("no claim data", PlacementPolicy.Denial.NO_CLAIM_DATA, PlacementPolicy.Inputs.unknown());

        // Sanity: own faction claim, everything else fine.
        PlacementPolicy.Inputs own = ownClaim();
        expect("own faction claim", PlacementPolicy.Denial.NONE, own);

        // SafeZone and WarZone are never buildable, even for the owner.
        PlacementPolicy.Inputs safe = ownClaim();
        safe.safeZone = true;
        expect("safezone blocked", PlacementPolicy.Denial.SAFE_ZONE, safe);

        PlacementPolicy.Inputs war = ownClaim();
        war.warZone = true;
        expect("warzone blocked", PlacementPolicy.Denial.WAR_ZONE, war);

        // Wildcard: war zone wins over an otherwise allowed claim.
        PlacementPolicy.Inputs warOwn = ownClaim();
        warOwn.warZone = true;
        warOwn.sameFaction = true;
        expect("warzone beats own claim", PlacementPolicy.Denial.WAR_ZONE, warOwn);

        // Claim that changed hands mid-generation.
        PlacementPolicy.Inputs foreign = ownClaim();
        foreign.sameFaction = false;
        expect("other faction", PlacementPolicy.Denial.OTHER_FACTION, foreign);

        // Wilderness is opt-in.
        PlacementPolicy.Inputs wilderness = PlacementPolicy.Inputs.known();
        wilderness.wilderness = true;
        wilderness.sameFaction = false;
        expect("wilderness blocked by default", PlacementPolicy.Denial.WILDERNESS, wilderness);

        PlacementPolicy.Inputs wildernessAllowed = PlacementPolicy.Inputs.known();
        wildernessAllowed.wilderness = true;
        wildernessAllowed.sameFaction = false;
        wildernessAllowed.allowWildernessGen = true;
        wildernessAllowed.sameFactionOnlyGen = false;
        expect("wilderness allowed when configured", PlacementPolicy.Denial.NONE, wildernessAllowed);

        // A factionless player can carry the wilderness faction's id, so
        // "same faction" must not override own-faction-only mode.
        PlacementPolicy.Inputs wildernessSameFaction = PlacementPolicy.Inputs.known();
        wildernessSameFaction.wilderness = true;
        wildernessSameFaction.sameFaction = true;
        wildernessSameFaction.allowWildernessGen = true;
        wildernessSameFaction.sameFactionOnlyGen = true;
        expect("wilderness denied even when same-faction",
                PlacementPolicy.Denial.OTHER_FACTION, wildernessSameFaction);

        // Faction role / permission denial.
        PlacementPolicy.Inputs noRole = ownClaim();
        noRole.roleAllowsBuild = false;
        expect("role denied", PlacementPolicy.Denial.ROLE, noRole);

        // Operator blacklist.
        PlacementPolicy.Inputs blocked = ownClaim();
        blocked.blockedFaction = true;
        expect("blocked faction", PlacementPolicy.Denial.BLOCKED_FACTION, blocked);

        // World border.
        PlacementPolicy.Inputs outside = ownClaim();
        outside.insideWorldBorder = false;
        expect("outside world border", PlacementPolicy.Denial.WORLD_BORDER, outside);

        // Null input must not allow.
        expect("null inputs", PlacementPolicy.Denial.NO_CLAIM_DATA, null);
    }

    private static PlacementPolicy.Inputs ownClaim() {
        PlacementPolicy.Inputs in = PlacementPolicy.Inputs.known();
        in.sameFaction = true;
        in.wilderness = false;
        in.allowWildernessGen = false;
        in.sameFactionOnlyGen = true;
        return in;
    }

    private static void money() {
        // No economy provider: a paid bucket must not become free.
        check("no economy -> refused", Purchase.charge(null, 200) == Purchase.Outcome.ECONOMY_UNAVAILABLE);
        // A zero-cost bucket needs no provider.
        check("free bucket without economy", Purchase.charge(null, 0) == Purchase.Outcome.FREE);

        FakeMoney rich = new FakeMoney(1000);
        check("charge debits", Purchase.charge(rich, 200) == Purchase.Outcome.CHARGED && rich.balance == 800);

        // Exact balance: 200 in the account, 200 cost.
        FakeMoney exact = new FakeMoney(200);
        check("exact balance succeeds",
                Purchase.charge(exact, 200) == Purchase.Outcome.CHARGED && exact.balance == 0);

        FakeMoney poor = new FakeMoney(199.99);
        check("insufficient funds uncharged",
                Purchase.charge(poor, 200) == Purchase.Outcome.INSUFFICIENT_FUNDS && poor.balance == 199.99);

        FakeMoney broken = new FakeMoney(1000, true);
        check("failed withdraw uncharged",
                Purchase.charge(broken, 200) == Purchase.Outcome.WITHDRAW_FAILED && broken.balance == 1000);

        // Refund path for a cancelled placement.
        FakeMoney refunded = new FakeMoney(1000);
        Purchase.charge(refunded, 200);
        check("refund restores balance", Purchase.refund(refunded, 200) && refunded.balance == 1000);
        check("refund of free bucket is a no-op", Purchase.refund(null, 0));
    }

    private static void expect(String name, PlacementPolicy.Denial expected, PlacementPolicy.Inputs inputs) {
        PlacementPolicy.Denial actual = PlacementPolicy.evaluate(inputs);
        check(name + " (expected " + expected + ", got " + actual + ")", actual == expected);
    }

    private static void check(String name, boolean ok) {
        if (!ok) failures++;
        System.out.println((ok ? "  ok   " : "  FAIL ") + name);
    }

    private static final class FakeMoney implements Purchase.Money {
        private double balance;
        private final boolean alwaysFail;

        private FakeMoney(double balance) {
            this(balance, false);
        }

        private FakeMoney(double balance, boolean alwaysFail) {
            this.balance = balance;
            this.alwaysFail = alwaysFail;
        }

        @Override
        public boolean has(double amount) {
            return balance >= amount;
        }

        @Override
        public boolean withdraw(double amount) {
            if (alwaysFail || balance < amount) return false;
            balance -= amount;
            return true;
        }

        @Override
        public boolean deposit(double amount) {
            balance += amount;
            return true;
        }
    }
}
