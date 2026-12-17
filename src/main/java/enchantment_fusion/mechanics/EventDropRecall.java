package enchantment_fusion.mechanics;

import enchantment_fusion.mechanics.signatures.VirtualCombatSight;
import enchantment_fusion.mechanics.transmute.DroppedItemOwnerAccess;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Moves only exact, unchanged loot entities proven by a successful harvest or flight
 * damage/death scope. No proximity scan, teleport, delay reset, target reassignment,
 * stack insertion, or XP collection occurs here.
 */
final class EventDropRecall {
    private static final int MAX_ROUTES = 1024, MAX_PER_OWNER = 64;
    private static final Map<ItemEntity, Route> ROUTES = new IdentityHashMap<>();
    private record Drop(ItemEntity entity, ItemStack stack, ItemStack snapshot) {}
    private static final class Route {
        final UUID owner;
        final ResourceKey<Level> dimension;
        final BlockPos origin;
        final Drop drop;
        final @Nullable UUID thrower, target;
        final long born;
        Vec3 previous;
        Route(ServerPlayer player, BlockPos origin, Drop drop,
              @Nullable UUID thrower, @Nullable UUID target) {
            this.owner = player.getUUID(); this.dimension = player.level().dimension(); this.origin = origin.immutable();
            this.drop = drop; this.thrower = thrower; this.target = target;
            this.born = player.level().getGameTime(); this.previous = drop.entity().position();
        }
    }
    private EventDropRecall() {}
    private static @Nullable UUID thrower(ItemEntity item) {
        var ref = ((DroppedItemOwnerAccess) (Object) item).ef$throwerReference();
        return ref == null ? null : ref.getUUID();
    }
    private static @Nullable UUID target(ItemEntity item) {
        return ((DroppedItemOwnerAccess) (Object) item).ef$pickupTarget();
    }
    private static boolean validDrop(ServerLevel level, ServerPlayer owner, Drop drop) {
        ItemEntity item = drop.entity(); ItemStack stack = drop.stack();
        return owner.level() == level && owner.isAlive() && !owner.isSpectator() && !owner.isCreative()
            && item.getClass() == ItemEntity.class && !item.noPhysics && item.isAlive()
            && item.level() == level && level.getEntity(item.getUUID()) == item
            && item.getItem() == stack && !stack.isEmpty() && ItemStack.matches(stack, drop.snapshot())
            && HarvestDropCapture.ownerCompatible(owner.getUUID(), thrower(item), target(item));
    }
    private static boolean permitted(ServerLevel level, ServerPlayer owner, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.hasChunkAt(pos) && level.mayInteract(owner, pos);
    }

    /** Package-private: both evidence types have private constructors in their respective observers. */
    static void offer(ServerLevel level, ServerPlayer owner, BlockPos origin, HarvestDropCapture.VerifiedDrop drop) {
        offerVerified(level, owner, origin, new Drop(drop.entity(), drop.stack(), drop.snapshot()));
    }
    static void offerFlight(ServerLevel level, ServerPlayer owner, FlightResourceCapture.ItemEvidence evidence) {
        if (!evidence.owner.equals(owner.getUUID())) return;
        offerVerified(level, owner, evidence.origin, new Drop(evidence.entity, evidence.stack, evidence.snapshot));
    }
    private static void offerVerified(ServerLevel level, ServerPlayer owner, BlockPos origin, Drop drop) {
        if (ROUTES.size() >= MAX_ROUTES || ROUTES.containsKey(drop.entity()) || !validDrop(level, owner, drop)
            || !permitted(level, owner, origin) || !permitted(level, owner, drop.entity().blockPosition())
            || ROUTES.values().stream().filter(route -> route.owner.equals(owner.getUUID())).count() >= MAX_PER_OWNER) return;
        ROUTES.put(drop.entity(), new Route(owner, origin, drop, thrower(drop.entity()), target(drop.entity())));
    }

    static void tickServer(MinecraftServer server) {
        for (var entry : List.copyOf(ROUTES.entrySet())) {
            ItemEntity item = entry.getKey(); Route route = entry.getValue();
            if (ROUTES.get(item) != route) continue;
            ServerPlayer owner = server.getPlayerList().getPlayer(route.owner);
            ServerLevel level = server.getLevel(route.dimension);
            if (owner == null || level == null || !EventDropRecallRules.active(route.born, level.getGameTime())
                || !validDrop(level, owner, route.drop) || !Objects.equals(route.thrower, thrower(item))
                || !Objects.equals(route.target, target(item)) || !EventDropRecallRules.continuous(route.previous, item.position())
                || !EventDropRecallRules.inRange(item.position(), owner.position())
                || !permitted(level, owner, route.origin) || !permitted(level, owner, item.blockPosition())
                || !permitted(level, owner, owner.blockPosition())) {
                ROUTES.remove(item, route); continue;
            }
            route.previous = item.position();
            // Respect the item's existing delay and target. Other players and normal vanilla
            // pickup/merging remain free to settle the entity before this bounded route does.
            if (item.hasPickUpDelay()) continue;
            Vec3 from = item.getBoundingBox().getCenter(), to = owner.getBoundingBox().getCenter();
            if (!VirtualCombatSight.clear(level, owner, from, to)) continue;
            Vec3 velocity = EventDropRecallRules.velocity(from, to);
            if (velocity.lengthSqr() > 0) { item.setDeltaMovement(velocity); item.hurtMarked = true; }
        }
    }
    static void clearPlayer(UUID owner) { ROUTES.entrySet().removeIf(entry -> entry.getValue().owner.equals(owner)); }
    static void clearServer() { ROUTES.clear(); }
}
