package enchantment_fusion.mechanics.signatures;

import enchantment_fusion.mechanics.FusionStationOperations;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.registry.FusionDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentTarget;
import org.jetbrains.annotations.Nullable;

/** Attribute only the selected 13 Channeling primary's actual summoned lightning; never scan nearby bolts. */
public final class NoFireLightning {
    public static final String CHANNELING = "minecraft:channeling", RIPTIDE = "minecraft:riptide", SIGNATURE = "clear_sky_thunder";
    private static final ThreadLocal<Scope> EFFECT = new ThreadLocal<>();
    private static final ThreadLocal<Summon> SUMMON = new ThreadLocal<>();
    public static final class Scope {
        final @Nullable Scope previous; final boolean enabled; final ServerLevel level;
        final EnchantedItemInUse item; final Entity affected;
        Scope(@Nullable Scope previous, boolean enabled, ServerLevel level, EnchantedItemInUse item, Entity affected) {
            this.previous = previous; this.enabled = enabled; this.level = level; this.item = item; this.affected = affected;
        }
    }
    public static final class Summon {
        final @Nullable Summon previous; final boolean enabled; final ServerLevel level; final BlockPos position;
        boolean marked;
        Summon(@Nullable Summon previous, boolean enabled, ServerLevel level, BlockPos position) {
            this.previous = previous; this.enabled = enabled; this.level = level; this.position = position.immutable();
        }
    }
    private NoFireLightning() {}
    public static boolean isSelected(@Nullable FusedPair pair) {
        return pair != null && CHANNELING.equals(pair.primaryId()) && RIPTIDE.equals(pair.secondaryId())
            && SignatureCatalog.resolve(pair).map(entry -> SIGNATURE.equals(entry.id())).orElse(false);
    }
    public static boolean selected(@Nullable ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getOrDefault(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY)
            .pairs().stream().anyMatch(NoFireLightning::isSelected);
    }
    /** Mark before registration so an ENTITY_LOAD listener cannot tick the bolt first. */
    public static void mark(LightningBolt bolt) {
        if ((Object) bolt instanceof NoFireBoltAccess access) access.ef$preventBlockFire();
    }
    private static boolean channeling(Enchantment enchantment, ServerLevel level) {
        return FusionStationOperations.lookupEnchantment(level.registryAccess(), CHANNELING)
            .map(holder -> holder.value() == enchantment).orElse(false);
    }
    private static @Nullable Scope push(boolean enabled, ServerLevel level, EnchantedItemInUse item, Entity affected) {
        Scope previous = EFFECT.get();
        if (!enabled && previous == null) return null;
        Scope scope = new Scope(previous, enabled, level, item, affected); EFFECT.set(scope); return scope;
    }
    public static @Nullable Scope beginPost(Enchantment enchantment, ServerLevel level, int rank, EnchantedItemInUse item,
                                             EnchantmentTarget side, Entity victim, DamageSource source) {
        boolean enabled = rank > 0 && side == EnchantmentTarget.ATTACKER && item.inSlot() == EquipmentSlot.MAINHAND
            && item.owner() instanceof ServerPlayer owner && owner.level() == level && selected(item.itemStack())
            && source != null && source.getEntity() == owner && source.getDirectEntity() instanceof ThrownTrident trident
            && trident.getOwner() == owner && trident.level() == level && trident.getWeaponItem() == item.itemStack()
            && channeling(enchantment, level);
        return push(enabled, level, item, victim);
    }
    public static @Nullable Scope beginBlock(Enchantment enchantment, ServerLevel level, int rank, EnchantedItemInUse item,
                                              Entity projectile) {
        boolean enabled = rank > 0 && item.inSlot() == null && item.owner() instanceof ServerPlayer owner
            && owner.level() == level && selected(item.itemStack()) && projectile instanceof ThrownTrident trident
            && trident.level() == level && trident.getOwner() == owner && trident.getWeaponItem() == item.itemStack()
            && channeling(enchantment, level);
        return push(enabled, level, item, projectile);
    }
    public static void end(@Nullable Scope scope) {
        if (scope == null) return;
        if (EFFECT.get() != scope) { EFFECT.remove(); return; }
        if (scope.previous == null) EFFECT.remove(); else EFFECT.set(scope.previous);
    }
    /** Enter only the exact summon operation within the selected Channeling effect. */
    public static @Nullable Summon beginSummon(EntityType<?> type, ServerLevel level, BlockPos position,
                                                EnchantedItemInUse item, Entity affected) {
        Summon previous = SUMMON.get(); Scope scope = EFFECT.get();
        boolean enabled = type == EntityType.LIGHTNING_BOLT && scope != null && scope.enabled && scope.level == level
            && scope.item.itemStack() == item.itemStack() && scope.item.owner() == item.owner() && scope.affected == affected;
        if (!enabled && previous == null) return null;
        Summon summon = new Summon(previous, enabled, level, position); SUMMON.set(summon); return summon;
    }
    public static void endSummon(@Nullable Summon summon) {
        if (summon == null) return;
        if (SUMMON.get() != summon) { SUMMON.remove(); return; }
        if (summon.previous == null) SUMMON.remove(); else SUMMON.set(summon.previous);
    }
    public static void beforeAdd(ServerLevel level, Entity entity) {
        Summon summon = SUMMON.get();
        if (summon == null || !summon.enabled || summon.marked || summon.level != level
            || !(entity instanceof LightningBolt bolt) || !bolt.blockPosition().equals(summon.position)) return;
        summon.marked = true; mark(bolt);
    }
    public static void clearServer() { EFFECT.remove(); SUMMON.remove(); }
}
