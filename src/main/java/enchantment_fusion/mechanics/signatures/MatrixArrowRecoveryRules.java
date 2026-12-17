package enchantment_fusion.mechanics.signatures;

/** Small, independently testable guardrails; none of these predicates prove a launch. */
public final class MatrixArrowRecoveryRules {
    public static final long MAX_WAIT_TICKS = 100L;
    private MatrixArrowRecoveryRules() {}

    public static boolean eligible(boolean supportedVanillaArrow, boolean allowedPickup, boolean noPhysics,
                                   boolean intangible, int pickupCount) {
        return supportedVanillaArrow && allowedPickup && !noPhysics && !intangible && pickupCount == 1;
    }

    /** Reject clock reversal and arithmetic overflow as well as expired offers. */
    public static boolean withinWindow(long born, long now) {
        if (born < 0 || now < born) return false;
        long age = now - born;
        return age >= 0 && age < MAX_WAIT_TICKS;
    }

    public static boolean vanillaReady(boolean grounded, int shakeTicks) {
        return grounded && shakeTicks <= 0;
    }
}
