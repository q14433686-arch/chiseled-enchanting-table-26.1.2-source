package enchantment_fusion.smoke;

import static enchantment_fusion.smoke.SharedMeleeFixture.require;
import enchantment_fusion.mechanics.signatures.ElementalSpearMaceSignatures;
import enchantment_fusion.mechanics.signatures.NoFireBoltAccess;
import enchantment_fusion.model.FusedPair;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Actual bolt creation and private fire operation in a disposable, manually prepared world. */
final class LightningFireGuardProbe {
    private LightningFireGuardProbe() {}
    static void exercise(ServerPlayer player, BlockPos origin) throws Exception {
        FusedPair selected = FusedPair.clean("minecraft:channeling", 1, "minecraft:riptide", 3);
        FusedPair other = FusedPair.clean("minecraft:sharpness", 5, "minecraft:channeling", 1);
        ServerLevel level = player.level(); AABB area = new AABB(origin).inflate(12);
        Set<UUID> priorBolts = boltIds(level, area), priorTridents = tridentIds(level, area);
        Map<BlockPos, BlockState> saved = new LinkedHashMap<>(); BlockPos center = origin.offset(3, 0, 0), rod = origin.offset(5, 0, 0);
        boolean oldShift = player.isShiftKeyDown();
        boolean[] observing = {false}, markedAtLoad = {false};
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (observing[0] && world == level && entity instanceof LightningBolt bolt
                && ((NoFireBoltAccess) (Object) bolt).ef$preventsBlockFire()) markedAtLoad[0] = true;
        });
        try (Weather weather = new Weather(level); SharedMeleeFixture f = new SharedMeleeFixture(player, origin)) {
            player.setShiftKeyDown(false);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = -1; y <= 2; y++) {
                BlockPos pos = center.offset(x, y, z); BlockState before = level.getBlockState(pos);
                require(level.hasChunkAt(pos) && level.isInWorldBounds(pos) && before.isAir(), "Lightning fixture needs disposable loaded air");
                saved.put(pos, before); if (y == -1) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            LivingEntity target = f.spawn(false, 3, 0); require(level.canSeeSky(target.blockPosition()), "Target must be under open sky");
            Vec3 firePos = Vec3.atBottomCenterOf(center);
            LightningBolt control = new LightningBolt(EntityType.LIGHTNING_BOLT, level); control.setPos(firePos);
            require(level.addFreshEntity(control), "Control bolt must enter the disposable world"); invokeFire(control, 0);
            require(level.getBlockState(center).is(Blocks.FIRE), "Ordinary lightning must still be able to ignite a block");
            level.setBlockAndUpdate(center, Blocks.AIR.defaultBlockState()); control.discard();

            Set<UUID> before = boltIds(level, area);
            ElementalSpearMaceSignatures.executeCombat(level, player, new ItemStack(Items.TRIDENT), selected,
                "clear_sky_thunder", target, target.position(), true);
            LightningBolt legacy = oneNewBolt(level, area, before);
            require(flagged(legacy), "The selected legacy generic bolt must be marked before its fire operation");
            legacy.setPos(firePos); invokeFire(legacy, 4); invokeFire(legacy, 0);
            require(noFire(level, saved), "The selected legacy bolt cannot place fire on any flash"); legacy.discard();

            weather.thunder(); target.setHealth(200); target.invulnerableTime = 0;
            ItemStack trident = f.equip(Items.TRIDENT, selected); ThrownTrident thrown = throwTrident(player, trident, area);
            before = boltIds(level, area); observing[0] = true; markedAtLoad[0] = false; hit(thrown, target); observing[0] = false;
            LightningBolt nativeBolt = oneNewBolt(level, area, before);
            require(flagged(nativeBolt) && markedAtLoad[0], "The selected native Channeling bolt is flagged before ENTITY_LOAD");
            nativeBolt.setPos(firePos); invokeFire(nativeBolt, 4); invokeFire(nativeBolt, 0);
            require(noFire(level, saved), "The selected native bolt cannot place fire on any flash"); nativeBolt.discard(); thrown.discard();

            level.setBlockAndUpdate(rod, Blocks.LIGHTNING_ROD.defaultBlockState());
            trident = f.equip(Items.TRIDENT, selected); thrown = throwTrident(player, trident, area);
            before = boltIds(level, area); observing[0] = true; markedAtLoad[0] = false; hitBlock(thrown, rod); observing[0] = false;
            LightningBolt blockBolt = oneNewBolt(level, area, before);
            require(flagged(blockBolt) && markedAtLoad[0], "The selected lightning-rod bolt is flagged before ENTITY_LOAD");
            blockBolt.setPos(firePos); invokeFire(blockBolt, 4); require(noFire(level, saved), "The rod bolt cannot place fire");
            blockBolt.discard(); thrown.discard(); level.setBlockAndUpdate(rod, Blocks.AIR.defaultBlockState());

            before = boltIds(level, area);
            ElementalSpearMaceSignatures.executeCombat(level, player, new ItemStack(Items.DIAMOND_SWORD), other,
                "thunder_iaido", target, target.position(), true);
            LightningBolt unrelated = oneNewBolt(level, area, before); require(!flagged(unrelated), "Other ordered signatures retain ordinary lightning");
            unrelated.setPos(firePos); invokeFire(unrelated, 0);
            require(level.getBlockState(center).is(Blocks.FIRE), "An unrelated bolt can still ignite the control block");
            unrelated.discard();
        } finally {
            observing[0] = false; player.setShiftKeyDown(oldShift);
            for (var entry : saved.entrySet()) level.setBlockAndUpdate(entry.getKey(), entry.getValue());
            for (LightningBolt bolt : level.getEntitiesOfClass(LightningBolt.class, area)) if (!priorBolts.contains(bolt.getUUID())) bolt.discard();
            for (ThrownTrident trident : level.getEntitiesOfClass(ThrownTrident.class, area)) if (!priorTridents.contains(trident.getUUID())) trident.discard();
        }
    }
    private static ThrownTrident throwTrident(ServerPlayer player, ItemStack stack, AABB area) {
        Set<UUID> before = tridentIds(player.level(), area); player.startUsingItem(InteractionHand.MAIN_HAND);
        require(((TridentItem) stack.getItem()).releaseUsing(stack, player.level(), player, stack.getUseDuration(player) - 10),
            "A real Channeling trident must be thrown"); player.stopUsingItem();
        var projectiles = player.level().getEntitiesOfClass(ThrownTrident.class, area, entity -> !before.contains(entity.getUUID()) && entity.getOwner() == player);
        require(projectiles.size() == 1, "Exactly one real trident is expected"); return projectiles.getFirst();
    }
    private static void hit(ThrownTrident trident, LivingEntity target) throws Exception {
        Method method = ThrownTrident.class.getDeclaredMethod("onHitEntity", EntityHitResult.class); method.setAccessible(true);
        method.invoke(trident, new EntityHitResult(target));
    }
    private static void hitBlock(ThrownTrident trident, BlockPos block) throws Exception {
        Method method = AbstractArrow.class.getDeclaredMethod("onHitBlock", BlockHitResult.class); method.setAccessible(true);
        method.invoke(trident, new BlockHitResult(Vec3.atCenterOf(block), Direction.UP, block, false));
    }
    private static void invokeFire(LightningBolt bolt, int extra) throws Exception {
        Method method = LightningBolt.class.getDeclaredMethod("spawnFire", int.class); method.setAccessible(true); method.invoke(bolt, extra);
    }
    private static boolean flagged(LightningBolt bolt) { return ((NoFireBoltAccess) (Object) bolt).ef$preventsBlockFire(); }
    private static boolean noFire(ServerLevel level, Map<BlockPos, BlockState> saved) {
        for (BlockPos pos : saved.keySet()) if (level.getBlockState(pos).is(Blocks.FIRE) || level.getBlockState(pos).is(Blocks.SOUL_FIRE)) return false;
        return true;
    }
    private static Set<UUID> boltIds(ServerLevel level, AABB area) {
        Set<UUID> ids = new HashSet<>(); for (LightningBolt bolt : level.getEntitiesOfClass(LightningBolt.class, area)) ids.add(bolt.getUUID()); return ids;
    }
    private static Set<UUID> tridentIds(ServerLevel level, AABB area) {
        Set<UUID> ids = new HashSet<>(); for (ThrownTrident trident : level.getEntitiesOfClass(ThrownTrident.class, area)) ids.add(trident.getUUID()); return ids;
    }
    private static LightningBolt oneNewBolt(ServerLevel level, AABB area, Set<UUID> before) {
        var bolts = level.getEntitiesOfClass(LightningBolt.class, area, bolt -> !before.contains(bolt.getUUID()) && bolt.isAlive());
        require(bolts.size() == 1, "Exactly one actual lightning bolt is expected"); return bolts.getFirst();
    }
    private static final class Weather implements AutoCloseable {
        final Field[] fields = new Field[4]; final float[] values = new float[4]; final ServerLevel level;
        Weather(ServerLevel level) throws Exception {
            this.level = level; String[] names = {"oThunderLevel", "thunderLevel", "oRainLevel", "rainLevel"};
            for (int i = 0; i < names.length; i++) { fields[i] = Level.class.getDeclaredField(names[i]); fields[i].setAccessible(true); values[i] = fields[i].getFloat(level); }
        }
        void thunder() { level.setRainLevel(1); level.setThunderLevel(1); }
        @Override public void close() throws Exception { for (int i = 0; i < fields.length; i++) fields[i].setFloat(level, values[i]); }
    }
}
