package enchantment_fusion.smoke;

import static enchantment_fusion.smoke.SharedMeleeFixture.require;

import enchantment_fusion.mechanics.FlyingBladeManager;
import enchantment_fusion.mechanics.MatrixEffectExecutor;
import enchantment_fusion.mechanics.ProjectilePathTracker;
import enchantment_fusion.mechanics.signatures.ExperienceOrbCountAccess;
import enchantment_fusion.mechanics.transmute.DroppedItemOwnerAccess;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Real blade damage, death loot and XP in a disposable world; movement and cancellation are prepared. */
final class FlightResourceProbe {
    private FlightResourceProbe() {}
    private static final class Nested {
        final Zombie outer, other; final ServerLevel level; final ServerPlayer owner; boolean called;
        Nested(Zombie outer, Zombie other, ServerLevel level, ServerPlayer owner) {
            this.outer = outer; this.other = other; this.level = level; this.owner = owner;
        }
    }
    private static final class RejectingZombie extends Zombie {
        RejectingZombie(ServerLevel level) { super(EntityType.ZOMBIE, level); }
        @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
            super.hurtServer(level, source, damage); return false;
        }
    }
    static void exercise(ServerPlayer player, BlockPos origin) throws Exception {
        ServerLevel level = player.level(); AABB area = new AABB(origin).inflate(16);
        List<ItemEntity> oldItems = new ArrayList<>(level.getEntitiesOfClass(ItemEntity.class, area));
        List<ExperienceOrb> oldOrbs = new ArrayList<>(level.getEntitiesOfClass(ExperienceOrb.class, area));
        Set<UUID> denied = new HashSet<>(); Nested[] nested = {null};
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            Nested reentry = nested[0];
            if (reentry != null && !reentry.called && victim == reentry.outer) {
                reentry.called = true;
                reentry.other.hurtServer(reentry.level, reentry.level.damageSources().playerAttack(reentry.owner), 100);
            }
            return !denied.contains(victim.getUUID());
        });
        var border = level.getWorldBorder(); double borderX = border.getCenterX(), borderZ = border.getCenterZ(), borderSize = border.getSize();
        try (SharedMeleeFixture f = new SharedMeleeFixture(player, origin)) {
            reset(player); player.setYRot(-90); player.setXRot(0);
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD); player.setItemSlot(EquipmentSlot.MAINHAND, sword);
            UUID otherOwner = UUID.randomUUID();
            ItemEntity foreign = new ItemEntity(level, player.getX() + 1, player.getY() + .2D, player.getZ() + .6D, new ItemStack(Items.DIAMOND));
            foreign.setTarget(otherOwner); foreign.setDefaultPickUpDelay(); foreign.setDeltaMovement(Vec3.ZERO);
            ExperienceOrb foreignXp = new ExperienceOrb(level, player.getX() - .5D, player.getY(), player.getZ() + .6D, 11);
            foreignXp.setDeltaMovement(Vec3.ZERO);
            require(level.addFreshEntity(foreign) && level.addFreshEntity(foreignXp), "Foreign control resources must enter the world");
            Vec3 oldForeign = foreign.position(), oldForeignXp = foreignXp.position();
            Zombie victim = spawn(f, new Zombie(EntityType.ZOMBIE, level), 2.2D, 0);
            Villager villager = f.spawn(new Villager(EntityType.VILLAGER, level), 1.5D, .2D);
            float villagerHealth = villager.getHealth();
            launch(player, sword);
            require(victim.isDeadOrDying() && villager.getHealth() == villagerHealth,
                "The real flight must kill its hostile target without harming the villager");
            var itemRoutes = RecallProbeAccess.routes("EventDropRecall"); var orbRoutes = RecallProbeAccess.routes("EventOrbRecall");
            require(itemRoutes.size() == 1 && orbRoutes.size() == 1, "The exact death's one loot item and XP orb must be routed");
            ItemEntity loot = (ItemEntity) itemRoutes.keySet().iterator().next();
            ExperienceOrb orb = (ExperienceOrb) orbRoutes.keySet().iterator().next();
            require(loot.getItem().is(Items.IRON_INGOT) && loot.hasPickUpDelay() && orb.getValue() == 3
                && ((ExperienceOrbCountAccess) (Object) orb).ef$pickupCount() == 1,
                "Routes must reference the real loot and a fresh, unmerged death award");
            require(foreign.position().equals(oldForeign) && foreignXp.position().equals(oldForeignXp)
                && foreign.hasPickUpDelay() && otherOwner.equals(((DroppedItemOwnerAccess) (Object) foreign).ef$pickupTarget()),
                "A flight cannot seize an old item or XP in its path");
            loot.setNoPickUpDelay(); loot.setDeltaMovement(Vec3.ZERO); orb.setDeltaMovement(Vec3.ZERO);
            Vec3 itemPos = loot.position(), xpPos = orb.position();
            RecallProbeAccess.tick("EventDropRecall", level.getServer()); RecallProbeAccess.tick("EventOrbRecall", level.getServer());
            require(loot.position().equals(itemPos) && orb.position().equals(xpPos)
                && loot.getDeltaMovement().length() > 0 && loot.getDeltaMovement().length() <= .35D + 1e-6
                && orb.getDeltaMovement().length() > 0 && orb.getDeltaMovement().length() <= .35D + 1e-6,
                "Both routes move the original entities physically, without teleporting");
            ExperienceOrb extra = new ExperienceOrb(level, orb.getX(), orb.getY(), orb.getZ(), orb.getValue());
            require(level.addFreshEntity(extra), "Merge control orb must enter the world");
            Method merge = ExperienceOrb.class.getDeclaredMethod("merge", ExperienceOrb.class); merge.setAccessible(true); merge.invoke(orb, extra);
            require(((ExperienceOrbCountAccess) (Object) orb).ef$pickupCount() == 2, "Vanilla merge must be real");
            RecallProbeAccess.tick("EventOrbRecall", level.getServer());
            require(!orbRoutes.containsKey(orb) && orb.isAlive(), "A merged orb loses routing instead of moving someone else's XP");
            reset(player); loot.discard(); orb.discard(); villager.discard(); victim.discard();

            victim = spawn(f, new Zombie(EntityType.ZOMBIE, level), 2.2D, 0); denied.add(victim.getUUID());
            launch(player, sword); denied.clear();
            require(victim.isAlive() && RecallProbeAccess.routes("EventDropRecall").isEmpty()
                && RecallProbeAccess.routes("EventOrbRecall").isEmpty(), "Cancelled damage cannot claim resources");
            victim.discard(); reset(player);

            RejectingZombie rejected = spawn(f, new RejectingZombie(level), 2.2D, 0);
            launch(player, sword);
            require(rejected.isDeadOrDying() && RecallProbeAccess.routes("EventDropRecall").isEmpty()
                && RecallProbeAccess.routes("EventOrbRecall").isEmpty(),
                "A death inside a subclass whose outer damage call rejects must not publish a route");
            rejected.discard(); reset(player); cleanNew(level, area, oldItems, oldOrbs, foreign, foreignXp);

            Zombie outer = spawn(f, new Zombie(EntityType.ZOMBIE, level), 2.2D, 0);
            Zombie inner = spawn(f, new Zombie(EntityType.ZOMBIE, level), 0, 7);
            Nested reentry = new Nested(outer, inner, level, player); nested[0] = reentry;
            try { launch(player, sword); } finally { nested[0] = null; }
            require(reentry.called && outer.isDeadOrDying() && inner.isDeadOrDying()
                && RecallProbeAccess.routes("EventDropRecall").isEmpty() && RecallProbeAccess.routes("EventOrbRecall").isEmpty(),
                "A nested foreign damage/death must invalidate the enclosing resource claim");
            outer.discard(); inner.discard(); reset(player); cleanNew(level, area, oldItems, oldOrbs, foreign, foreignXp);

            victim = spawn(f, new Zombie(EntityType.ZOMBIE, level), 2.2D, 0);
            border.setCenter(origin.getX() + 100, origin.getZ() + 100); border.setSize(2);
            launch(player, sword);
            require(victim.isAlive(), "The direct blade hit must not cross a denied world border");
            border.setCenter(borderX, borderZ); border.setSize(borderSize); victim.discard();
            require(foreign.position().equals(oldForeign) && foreignXp.position().equals(oldForeignXp),
                "Unrelated controls remain in place throughout the sequence");
        } finally {
            denied.clear(); nested[0] = null; border.setCenter(borderX, borderZ); border.setSize(borderSize); reset(player);
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) if (!oldItems.contains(item)) item.discard();
            for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, area)) if (!oldOrbs.contains(orb)) orb.discard();
        }
    }
    private static <T extends Zombie> T spawn(SharedMeleeFixture f, T zombie, double dx, double dz) throws Exception {
        f.spawn(zombie, dx, dz); zombie.setHealth(1);
        Field table = Mob.class.getDeclaredField("lootTable"); table.setAccessible(true);
        table.set(zombie, Optional.of(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("ef_client_smoke", "looting_no_bonus"))));
        Field xp = Mob.class.getDeclaredField("xpReward"); xp.setAccessible(true); xp.setInt(zombie, 3);
        return zombie;
    }
    private static void launch(ServerPlayer player, ItemStack sword) {
        require(FlyingBladeManager.launchReturningBlade(player.level(), player, InteractionHand.MAIN_HAND, sword, 1), "Real returning flight must launch");
        FlyingBladeManager.tickServer(player.level().getServer());
    }
    private static void reset(ServerPlayer player) throws Exception {
        FlyingBladeManager.flushAll(); ProjectilePathTracker.flushAll(); MatrixEffectExecutor.clearCooldowns();
        RecallProbeAccess.clear("EventDropRecall", player.getUUID()); RecallProbeAccess.clear("EventOrbRecall", player.getUUID());
    }
    private static void cleanNew(ServerLevel level, AABB area, List<ItemEntity> oldItems, List<ExperienceOrb> oldOrbs,
                                 ItemEntity foreign, ExperienceOrb foreignXp) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) if (!oldItems.contains(item) && item != foreign) item.discard();
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, area)) if (!oldOrbs.contains(orb) && orb != foreignXp) orb.discard();
    }
}
