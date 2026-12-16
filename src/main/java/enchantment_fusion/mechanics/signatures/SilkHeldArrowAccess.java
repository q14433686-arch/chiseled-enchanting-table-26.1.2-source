package enchantment_fusion.mechanics.signatures;

/** Synced, transient presentation flag; the server's identity-bound hold is authoritative. */
public interface SilkHeldArrowAccess {
    boolean ef$isSilkHeld();
    void ef$setSilkHeld(boolean value);
}
