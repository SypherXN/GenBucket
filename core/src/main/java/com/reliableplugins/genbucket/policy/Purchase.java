package com.reliableplugins.genbucket.policy;

/**
 * Charge/refund sequencing for a GenBucket placement.
 *
 * Pure so the ordering can be checked without a running server
 * (see tools/SelfCheck.java). Rules:
 *  - no economy provider at all is a hard failure for a paid bucket (fail closed)
 *  - affordability is checked before withdrawing, so a failed purchase never
 *    debits the account and an exact balance (balance == cost) succeeds
 *  - a placement that is abandoned after charging must be refunded exactly once
 */
public final class Purchase {

    public interface Money {
        boolean has(double amount);

        boolean withdraw(double amount);

        boolean deposit(double amount);
    }

    public enum Outcome {
        CHARGED,
        FREE,
        ECONOMY_UNAVAILABLE,
        INSUFFICIENT_FUNDS,
        WITHDRAW_FAILED;

        public boolean charged() {
            return this == CHARGED || this == FREE;
        }
    }

    private Purchase() {
    }

    public static Outcome charge(Money money, double cost) {
        if (cost <= 0) return Outcome.FREE;
        if (money == null) return Outcome.ECONOMY_UNAVAILABLE;
        if (!money.has(cost)) return Outcome.INSUFFICIENT_FUNDS;
        return money.withdraw(cost) ? Outcome.CHARGED : Outcome.WITHDRAW_FAILED;
    }

    /** Returns true when the money is back where it came from. */
    public static boolean refund(Money money, double cost) {
        if (cost <= 0) return true;
        return money != null && money.deposit(cost);
    }
}
