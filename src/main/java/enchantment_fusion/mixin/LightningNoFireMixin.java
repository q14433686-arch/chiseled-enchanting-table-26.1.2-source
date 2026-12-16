package enchantment_fusion.mixin;

import enchantment_fusion.mechanics.signatures.NoFireBoltAccess;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only explicitly attributed bolts skip vanilla's block-fire writes on every flash. */
@Mixin(LightningBolt.class)
public abstract class LightningNoFireMixin implements NoFireBoltAccess {
    @Unique private boolean ef$noBlockFire;
    @Override public void ef$preventBlockFire() { ef$noBlockFire = true; }
    @Override public boolean ef$preventsBlockFire() { return ef$noBlockFire; }
    @Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
    private void ef$skipAttributedFire(int sources, CallbackInfo ci) {
        if (ef$noBlockFire) ci.cancel();
    }
}
