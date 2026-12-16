package enchantment_fusion.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import enchantment_fusion.mechanics.signatures.GrapnelLunge;
import enchantment_fusion.mechanics.signatures.MeleeSilkIntercept;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** One real multi-target spear attack; no synthetic strike or extra collision is introduced. */
@Mixin(PiercingWeapon.class)
public abstract class PiercingWeaponGrapnelMixin {
    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;onAttack()V"))
    private void ef$observeNativeSpearReset(LivingEntity attacker, Operation<Void> original) {
        MeleeSilkIntercept.SpearSwing reset = MeleeSilkIntercept.beginSpearReset(attacker);
        boolean completed = false;
        try { original.call(attacker); completed = true; }
        finally { MeleeSilkIntercept.endSpearReset(reset, attacker, completed); }
    }

    @WrapMethod(method = "attack")
    private void ef$scopeSpearAttack(LivingEntity attacker, EquipmentSlot slot, Operation<Void> original) {
        GrapnelLunge.Attack frame = GrapnelLunge.begin(attacker, slot, this);
        MeleeSilkIntercept.SpearSwing silk = MeleeSilkIntercept.beginSpear(attacker, slot, this);
        boolean completed = false;
        try { original.call(attacker, slot); completed = true; }
        finally {
            try { GrapnelLunge.end(frame, completed); }
            finally { MeleeSilkIntercept.endSpear(silk, completed); }
        }
    }
}
