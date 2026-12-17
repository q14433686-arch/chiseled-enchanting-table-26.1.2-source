package enchantment_fusion.mechanics;

import enchantment_fusion.mechanics.signatures.ExperienceOrbCountAccess;
import enchantment_fusion.mechanics.signatures.VirtualCombatSight;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Routes only new, single-count orbs proven to come from this flight's real death award. */
final class EventOrbRecall {
    private static final int MAX_ROUTES = 512, MAX_PER_OWNER = 64;
    private static final Map<ExperienceOrb, Route> ROUTES = new IdentityHashMap<>();
    private static final class Route {
        final UUID owner; final ResourceKey<Level> dimension; final BlockPos origin;
        final FlightResourceCapture.OrbEvidence evidence; final long born;
        Vec3 previous;
        Route(ServerPlayer player, FlightResourceCapture.OrbEvidence evidence) {
            owner = player.getUUID(); dimension = player.level().dimension(); origin = evidence.origin.immutable();
            this.evidence = evidence; born = player.level().getGameTime(); previous = evidence.orb.position();
        }
    }
    private EventOrbRecall() {}
    private static int count(ExperienceOrb orb) { return ((ExperienceOrbCountAccess) (Object) orb).ef$pickupCount(); }
    private static boolean valid(ServerLevel level, ServerPlayer owner, FlightResourceCapture.OrbEvidence evidence) {
        ExperienceOrb orb = evidence.orb;
        return evidence.owner.equals(owner.getUUID()) && owner.level() == level && owner.isAlive()
            && !owner.isSpectator() && !owner.isCreative() && orb.getClass() == ExperienceOrb.class && !orb.noPhysics
            && orb.isAlive() && orb.level() == level && level.getEntity(orb.getUUID()) == orb
            && count(orb) == 1 && evidence.value > 0 && orb.getValue() == evidence.value;
    }
    private static boolean permitted(ServerLevel level, ServerPlayer owner, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.hasChunkAt(pos) && level.mayInteract(owner, pos);
    }
    static void offer(ServerLevel level, ServerPlayer owner, FlightResourceCapture.OrbEvidence evidence) {
        ExperienceOrb orb = evidence.orb;
        if (ROUTES.size() >= MAX_ROUTES || ROUTES.containsKey(orb) || !valid(level, owner, evidence)
            || !permitted(level, owner, evidence.origin) || !permitted(level, owner, orb.blockPosition())
            || ROUTES.values().stream().filter(route -> route.owner.equals(owner.getUUID())).count() >= MAX_PER_OWNER) return;
        ROUTES.put(orb, new Route(owner, evidence));
    }
    static void tickServer(MinecraftServer server) {
        for (var entry : List.copyOf(ROUTES.entrySet())) {
            ExperienceOrb orb = entry.getKey(); Route route = entry.getValue();
            if (ROUTES.get(orb) != route) continue;
            ServerPlayer owner = server.getPlayerList().getPlayer(route.owner);
            ServerLevel level = server.getLevel(route.dimension);
            if (owner == null || level == null || !EventDropRecallRules.active(route.born, level.getGameTime())
                || !valid(level, owner, route.evidence) || !EventDropRecallRules.continuous(route.previous, orb.position())
                || !EventDropRecallRules.inRange(orb.position(), owner.position())
                || !permitted(level, owner, route.origin) || !permitted(level, owner, orb.blockPosition())
                || !permitted(level, owner, owner.blockPosition())) {
                ROUTES.remove(orb, route); continue;
            }
            route.previous = orb.position();
            Vec3 from = orb.getBoundingBox().getCenter(), to = owner.getBoundingBox().getCenter();
            if (!VirtualCombatSight.clear(level, owner, from, to)) continue;
            Vec3 velocity = EventDropRecallRules.velocity(from, to);
            if (velocity.lengthSqr() > 0) { orb.setDeltaMovement(velocity); orb.hurtMarked = true; }
        }
    }
    static void clearPlayer(UUID owner) { ROUTES.entrySet().removeIf(entry -> entry.getValue().owner.equals(owner)); }
    static void clearServer() { ROUTES.clear(); }
}
