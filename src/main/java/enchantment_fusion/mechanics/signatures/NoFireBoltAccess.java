package enchantment_fusion.mechanics.signatures;

/** Per-bolt flag attached by the LightningBolt mixin; ordinary lightning is not changed. */
public interface NoFireBoltAccess {
    void ef$preventBlockFire();
    boolean ef$preventsBlockFire();
}
