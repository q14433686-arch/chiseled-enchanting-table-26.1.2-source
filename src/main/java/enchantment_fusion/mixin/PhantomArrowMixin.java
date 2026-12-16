package enchantment_fusion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import enchantment_fusion.mechanics.signatures.PhantomVolley;
import enchantment_fusion.mechanics.signatures.HeavyCrushSkill;
import enchantment_fusion.mechanics.signatures.RangedCadenceSkills;
import enchantment_fusion.mechanics.signatures.EchoPathSkills;
import enchantment_fusion.mechanics.signatures.PiercingChainSkills;
import enchantment_fusion.mechanics.signatures.ThermalProjectileSkills;
import enchantment_fusion.mechanics.signatures.GrapnelSkills;
import enchantment_fusion.mechanics.signatures.ConfirmedArrow;
import enchantment_fusion.mechanics.signatures.RangedWorkBlade;
import enchantment_fusion.mechanics.signatures.RangedWaterDrag;
import enchantment_fusion.mechanics.signatures.RangedTideTrail;
import enchantment_fusion.mechanics.signatures.RangedPrimary;
import enchantment_fusion.mechanics.signatures.RangedMendingSkills;
import enchantment_fusion.mechanics.signatures.RangedSilkSkills;
import enchantment_fusion.mechanics.signatures.RangedMendingCapture;
import enchantment_fusion.mechanics.signatures.GrapnelPiercing;
import enchantment_fusion.mechanics.signatures.MeleeSilkIntercept;
import enchantment_fusion.mechanics.signatures.SilkHeldArrowAccess;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Phantom steering, protected collisions and an exact main-arrow damage reservation. */
@Mixin(AbstractArrow.class)
public abstract class PhantomArrowMixin implements SilkHeldArrowAccess {
    @Unique private static final EntityDataAccessor<Boolean> ef$SILK_HELD =
        SynchedEntityData.defineId(AbstractArrow.class, EntityDataSerializers.BOOLEAN);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void ef$defineSilkHeld(SynchedEntityData.Builder builder, CallbackInfo ci) { builder.define(ef$SILK_HELD, false); }
    @Override public boolean ef$isSilkHeld() { return ((AbstractArrow) (Object) this).getEntityData().get(ef$SILK_HELD); }
    @Override public void ef$setSilkHeld(boolean value) { ((AbstractArrow) (Object) this).getEntityData().set(ef$SILK_HELD, value); }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void ef$tickPhantom(CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (MeleeSilkIntercept.freeze(arrow)) { ci.cancel(); return; }
        EchoPathSkills.sample(arrow);
        ConfirmedArrow.sample(arrow);
        ThermalProjectileSkills.tickArrow(arrow);
        if (!PhantomVolley.tick(arrow)) ci.cancel();
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;getWaterInertia()F"))
    private float ef$waterInertia(AbstractArrow arrow, Operation<Float> original) {
        return RangedWaterDrag.inertia(arrow, original.call(arrow));
    }

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void ef$preventHeldPickup(Player player, CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (arrow.level() instanceof ServerLevel && MeleeSilkIntercept.blocksPickup(arrow)) ci.cancel();
    }

    // Vanilla normally excludes players when PvP is disabled. Ghosts must still physically
    // see such protected players and vanish instead of passing through them to another target.
    @Inject(method = "canHitEntity", at = @At("HEAD"), cancellable = true)
    private void ef$seeProtectedEntity(Entity target, CallbackInfoReturnable<Boolean> cir) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (arrow.level() instanceof ServerLevel && MeleeSilkIntercept.reflected(arrow) && !MeleeSilkIntercept.mayHit(arrow, target)) {
            cir.setReturnValue(false); return;
        }
        if (arrow.level() instanceof ServerLevel && PhantomVolley.isGhost(arrow) && target != arrow.getOwner()
            && target.isAlive() && target.canBeHitByProjectile() && PhantomVolley.protectedCollision(arrow, target)) {
            cir.setReturnValue(true);
        }
    }

    @WrapMethod(method = "stepMoveAndHit")
    private void ef$observeContinuousPiercing(BlockHitResult block, Operation<Void> original) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (!(arrow.level() instanceof ServerLevel)) { original.call(block); return; }
        GrapnelPiercing.Step step = GrapnelPiercing.begin(arrow, block);
        RangedWorkBlade.Step blade = RangedWorkBlade.begin(arrow, block);
        RangedTideTrail.Step tide = RangedTideTrail.begin(arrow, block); boolean completed = false;
        try { original.call(block); completed = true; }
        finally {
            try { GrapnelPiercing.end(step, completed); }
            finally {
                try { RangedWorkBlade.end(blade, completed); }
                finally { RangedTideTrail.end(tide, completed); }
            }
        }
    }

    // The entity list and block hit were computed for the incoming ray.  A redirected
    // arrow must not hit any remaining entities on that stale ray in the same tick.
    @WrapOperation(method = "hitTargetsOrDeflectSelf", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;hitTargetOrDeflectSelf(Lnet/minecraft/world/phys/HitResult;)Lnet/minecraft/world/entity/projectile/ProjectileDeflection;"))
    private ProjectileDeflection ef$endOldRayAfterRedirect(AbstractArrow arrow, HitResult hit,
                                                           Operation<ProjectileDeflection> original) {
        ProjectileDeflection result = original.call(arrow, hit);
        if (result != ProjectileDeflection.NONE) ConfirmedArrow.impact(arrow, hit);
        boolean stop = PiercingChainSkills.consumeRedirectStop(arrow);
        // This return only ends AbstractArrow's current collision batch; it does not
        // invoke Projectile.deflect or alter owner/velocity.
        return stop && result == ProjectileDeflection.NONE ? ProjectileDeflection.REVERSE : result;
    }

    @WrapOperation(method = "doKnockback", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;modifyKnockback(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F"))
    private float ef$nonNativePunchPrimary(ServerLevel level, ItemStack weapon, Entity target, DamageSource source,
                                           float base, Operation<Float> original) {
        float result = original.call(level, weapon, target, source, base);
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        return RangedSilkSkills.bonusKnockback(arrow, target, source,
            RangedMendingSkills.bonusKnockback(arrow, target, source,
                RangedPrimary.knockback(level, weapon, target, source, result)));
    }

    @WrapOperation(method = "doKnockback", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private void ef$trackActualArrowPush(LivingEntity target, double x, double y, double z, Operation<Void> original) {
        Vec3 before = target.getDeltaMovement();
        original.call(target, x, y, z);
        ThermalProjectileSkills.knockedBack((AbstractArrow) (Object) this, target, before);
        GrapnelSkills.afterArrowPush((AbstractArrow) (Object) this, target, before);
    }

    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean ef$splitAfterActualHit(Entity target, DamageSource source, float amount, Operation<Boolean> original,
                                            EntityHitResult hit) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        boolean reserved = arrow.level() instanceof ServerLevel && PhantomVolley.reserveImpact(arrow);
        HeavyCrushSkill.Hit heavyHit = HeavyCrushSkill.beginProjectile(arrow, target, source);
        PiercingChainSkills.Impact chainHit = PiercingChainSkills.beginImpact(arrow, target, hit.getLocation());
        GrapnelSkills.ArrowHit grapnelHit = GrapnelSkills.beforeArrowHit(arrow, target, source, hit.getLocation());
        ConfirmedArrow.Damage confirmed = ConfirmedArrow.beforeDamage(arrow, target, source, hit.getLocation());
        RangedMendingCapture.Frame mending = RangedMendingCapture.begin(confirmed, source);
        boolean succeeded = false;
        try {
            boolean completed = false;
            try {
                succeeded = original.call(target, source, RangedSilkSkills.bonusDamage(confirmed, RangedMendingSkills.bonusDamage(confirmed, amount)));
                completed = true;
            } finally { RangedMendingCapture.end(mending, completed, succeeded); }
            GrapnelSkills.afterArrowHit(grapnelHit, succeeded);
            ConfirmedArrow.afterDamage(confirmed, succeeded);
            return succeeded;
        } finally {
            try {
                HeavyCrushSkill.endHit(heavyHit, succeeded);
                RangedCadenceSkills.finishBowHit(arrow, target, succeeded);
                EchoPathSkills.hit(arrow, target, hit.getLocation(), amount, succeeded);
            } finally {
                try {
                    PiercingChainSkills.finishImpact(chainHit, succeeded);
                } finally {
                    if (reserved) PhantomVolley.finishImpact(arrow, target, hit.getLocation(), succeeded);
                }
            }
        }
    }
}
