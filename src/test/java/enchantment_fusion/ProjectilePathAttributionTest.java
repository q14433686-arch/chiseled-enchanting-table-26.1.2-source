package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import enchantment_fusion.mechanics.ProjectilePathTracker;
import enchantment_fusion.mechanics.ProjectilePathTracker.CachedFlightPath;
import enchantment_fusion.mechanics.ProjectilePathTracker.PathSourceKind;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Pure cache tests, not evidence of actual projectile/Mixin or game-tick execution. */
final class ProjectilePathAttributionTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID projectile = UUID.randomUUID();
    private static final Vec3 VELOCITY = new Vec3(1, 0, 0);

    @BeforeAll static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @AfterEach void cleanup() {
        ProjectilePathTracker.onPlayerDisconnect(owner);
        ProjectilePathTracker.onPlayerDisconnect(other);
    }

    private CachedFlightPath step(UUID id, UUID player, net.minecraft.resources.ResourceKey<Level> dimension,
                                  PathSourceKind kind, ItemStack weapon, double x, long time) {
        return ProjectilePathTracker.recordAttributedStep(id, player, dimension, kind, weapon,
            new Vec3(x, 0, 0), VELOCITY, time, false);
    }

    private static ItemStack stack(Item item) {
        // Bootstrap registers items, but does not bind data-pack prototypes. A direct holder
        // gives each fixture empty prototype components without mutating the global registry.
        return new ItemStack(Holder.direct(item));
    }

    @Test void matchingAttributionAppendsWithoutReplacingTheLaunchSnapshot() {
        ItemStack bow = stack(Items.BOW);
        CachedFlightPath first = step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW, bow, 0, 10);
        assertNotNull(first);
        bow.shrink(1); // the cache owns a snapshot, not the mutable launch stack
        CachedFlightPath next = step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.CROSSBOW), 1, 11);
        assertSame(first, next);
        assertEquals(owner, first.ownerId());
        assertTrue(first.weaponSnapshot().is(Items.BOW));
        assertEquals(List.of(new Vec3(0, 0, 0), new Vec3(1, 0, 0)),
            first.snapshotSamples().stream().map(ProjectilePathTracker.PathSample::pos).toList());
        assertFalse(first.attributionSealed());
    }

    @Test void aChangedOwnerCannotAppendOrReuseTheOriginalHistoryEvenIfOwnershipReturns() throws Exception {
        CachedFlightPath original = step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.BOW), 0, 10);
        assertSame(original, step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.BOW), 1, 11));
        var originalSamples = original.snapshotSamples();
        long expiry = original.expireGameTime();
        ProjectilePathTracker.schedulePathEcho(original, 12, 3.0F, false, true);
        Object queued = queuedEcho(owner);
        assertNotNull(queued);
        assertEquals(List.of(new Vec3(0, 0, 0), new Vec3(1, 0, 0)), field(queued, "orderedNodes"));

        assertNull(step(projectile, other, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.CROSSBOW), 4, 12));
        assertTrue(original.attributionSealed());
        assertNull(step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.BOW), 8, 13), "Regaining ownership must not bridge the missing interval");
        // Older non-projectile callers and ID-only completion cannot append to a sealed path either.
        ProjectilePathTracker.recordStep(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.BOW), new Vec3(9, 0, 0), VELOCITY, 14, false);
        ProjectilePathTracker.markPathCompleted(projectile, new Vec3(10, 0, 0), 15);

        assertEquals(originalSamples, original.snapshotSamples());
        assertEquals(expiry, original.expireGameTime());
        assertFalse(original.isCompleted());
        assertNull(original.impactPos());
        assertSame(original, ProjectilePathTracker.getPath(projectile).orElseThrow());
        assertSame(original, ProjectilePathTracker.findLatestPathForOwner(owner, Level.OVERWORLD).orElseThrow());
        assertTrue(ProjectilePathTracker.findLatestPathForOwner(other, Level.OVERWORLD).isEmpty());
        assertSame(queued, queuedEcho(owner), "Existing original-owner echoes are not deleted");
        assertEquals(List.of(new Vec3(0, 0, 0), new Vec3(1, 0, 0)), field(queued, "orderedNodes"));
    }

    @Test void eventLookupUsesOnlyItsOwnLiveUnsealedFlightAndNeverSealsOnBadLookup() {
        CachedFlightPath first = step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.BOW), 0, 10);
        UUID secondId = UUID.randomUUID();
        CachedFlightPath newer = step(secondId, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            stack(Items.CROSSBOW), 100, 11);
        assertSame(newer, ProjectilePathTracker.findLatestPathForOwner(owner, Level.OVERWORLD).orElseThrow());
        assertSame(first, ProjectilePathTracker.pathForEvent(projectile, owner, Level.OVERWORLD, 12).orElseThrow(),
            "An earlier arrow must not borrow the owner's newer arrow path");
        assertSame(newer, ProjectilePathTracker.pathForEvent(secondId, owner, Level.OVERWORLD, 12).orElseThrow());
        assertTrue(ProjectilePathTracker.pathForEvent(null, owner, Level.OVERWORLD, 12).isEmpty());
        assertTrue(ProjectilePathTracker.pathForEvent(UUID.randomUUID(), owner, Level.OVERWORLD, 12).isEmpty());
        assertTrue(ProjectilePathTracker.pathForEvent(projectile, other, Level.OVERWORLD, 12).isEmpty());
        assertTrue(ProjectilePathTracker.pathForEvent(projectile, owner, Level.NETHER, 12).isEmpty());
        assertTrue(ProjectilePathTracker.pathForEvent(projectile, owner, Level.OVERWORLD, 9).isEmpty());
        assertTrue(ProjectilePathTracker.pathForEvent(projectile, owner, Level.OVERWORLD, 250).isEmpty());
        assertFalse(first.attributionSealed(), "A lookup mismatch alone is not an ownership observation");
        assertNull(step(projectile, other, Level.OVERWORLD, PathSourceKind.ARROW, stack(Items.BOW), 2, 13));
        assertTrue(first.attributionSealed());
        assertTrue(ProjectilePathTracker.pathForEvent(projectile, owner, Level.OVERWORLD, 13).isEmpty());
        assertSame(first, ProjectilePathTracker.getPath(projectile).orElseThrow(), "Sealed history is retained");
    }

    @Test void eventLookupRespectsCompletionExpiryWithoutDiscardingHistoryItself() {
        CachedFlightPath first = step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            ItemStack.EMPTY, 0, 10);
        ProjectilePathTracker.markPathCompleted(projectile, new Vec3(1, 0, 0), 12);
        assertSame(first, ProjectilePathTracker.pathForEvent(projectile, owner, Level.OVERWORLD, 111).orElseThrow());
        assertTrue(ProjectilePathTracker.pathForEvent(projectile, owner, Level.OVERWORLD, 112).isEmpty());
        assertSame(first, ProjectilePathTracker.getPath(projectile).orElseThrow());
    }

    @Test void aDifferentDimensionOrProjectileKindAlsoSealsRatherThanReassigns() {
        CachedFlightPath dimension = step(projectile, owner, Level.OVERWORLD, PathSourceKind.ARROW,
            ItemStack.EMPTY, 0, 10);
        assertNull(step(projectile, owner, Level.NETHER, PathSourceKind.ARROW, ItemStack.EMPTY, 1, 11));
        assertTrue(dimension.attributionSealed());
        assertEquals(1, dimension.snapshotSamples().size());

        UUID another = UUID.randomUUID();
        CachedFlightPath kind = step(another, owner, Level.OVERWORLD, PathSourceKind.ARROW, ItemStack.EMPTY, 0, 10);
        assertNull(step(another, owner, Level.OVERWORLD, PathSourceKind.TRIDENT, ItemStack.EMPTY, 1, 11));
        assertTrue(kind.attributionSealed());
        assertEquals(1, kind.snapshotSamples().size());
    }

    private static Object field(Object object, String name) throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(object);
    }

    private static Object queuedEcho(UUID owner) throws Exception {
        Field field = ProjectilePathTracker.class.getDeclaredField("PENDING_ECHOES");
        field.setAccessible(true);
        List<?> echoes = (List<?>) field.get(null);
        synchronized (echoes) {
            for (Object echo : echoes) if (owner.equals(field(echo, "ownerId"))) return echo;
        }
        return null;
    }
}
