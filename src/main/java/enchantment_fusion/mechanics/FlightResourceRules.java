package enchantment_fusion.mechanics;

/** Necessary arithmetic and outcome checks, not a substitute for scoped event provenance. */
public final class FlightResourceRules {
    private FlightResourceRules() {}
    public static boolean acceptedKill(boolean completed, boolean accepted, boolean ambiguous,
                                       int damageCalls, int deathCalls, float actualLoss) {
        return completed && accepted && !ambiguous && damageCalls == 1 && deathCalls == 1
            && Float.isFinite(actualLoss) && actualLoss > 0;
    }
    public static boolean boundedAward(long captured, int awarded) {
        return awarded > 0 && captured > 0 && captured <= awarded;
    }
}
