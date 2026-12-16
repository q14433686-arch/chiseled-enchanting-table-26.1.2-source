package enchantment_fusion.mechanics.signatures;

/** Evidence for one native spear reset; call-site and actor identity remain the caller's responsibility. */
public final class SpearResetEvidence {
    private boolean expecting, completed, invalid;
    private int observations;

    public void begin() {
        if (expecting || completed) invalid = true;
        else expecting = true;
    }

    public void observe(boolean attackOnly) {
        if (attackOnly && expecting && !completed && observations == 0) observations++;
        else invalid = true;
    }

    public void end(boolean nativeCallCompleted) {
        if (!expecting) { invalid = true; return; }
        expecting = false;
        completed = true;
        if (!nativeCallCompleted || observations != 1) invalid = true;
    }

    public boolean isUnambiguous() {
        return completed && !expecting && !invalid && observations == 1;
    }
}
