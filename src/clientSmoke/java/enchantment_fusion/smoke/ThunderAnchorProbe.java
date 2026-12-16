package enchantment_fusion.smoke;

import static enchantment_fusion.smoke.SharedMeleeFixture.require;
import enchantment_fusion.mechanics.FusionStationOperations;
import enchantment_fusion.mechanics.signatures.GrapnelRiptide;
import enchantment_fusion.mechanics.signatures.NoFireLightning;
import enchantment_fusion.mechanics.signatures.ThunderAnchorRecovery;
import enchantment_fusion.mechanics.signatures.ThunderAnchorSkills;
import enchantment_fusion.model.FusedPair;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Real held use and inventory pickup with prepared charge, impact, ground contact, water and player movement. */
final class ThunderAnchorProbe {
    private ThunderAnchorProbe() {}
    static void exercise(ServerPlayer player, BlockPos origin) throws Exception {
        FusedPair pair = FusedPair.clean(NoFireLightning.CHANNELING, 1, NoFireLightning.RIPTIDE, 3);
        SharedMeleeFixture.checkStation(player.level(), pair, List.of(Items.TRIDENT),
            List.of(Items.DIAMOND_SWORD, Items.DIAMOND_SPEAR, Items.BOW, Items.FISHING_ROD, Items.DIAMOND_BOOTS));
        ServerLevel level = player.level(); Inventory inventory = player.getInventory();
        ItemStack[] oldInventory = new ItemStack[inventory.getContainerSize()];
        for (int i = 0; i < oldInventory.length; i++) oldInventory[i] = inventory.getItem(i);
        int selected = inventory.getSelectedSlot(); boolean oldShift = player.isShiftKeyDown(), oldSpin = player.isAutoSpinAttack();
        Field ticks = field("autoSpinAttackTicks"), damage = field("autoSpinAttackDmg"), item = field("autoSpinAttackItemStack");
        int oldTicks = ticks.getInt(player); float oldDamage = damage.getFloat(player); Object oldItem = item.get(player);
        AABB area = new AABB(origin).inflate(16); Set<UUID> existing = tridentIds(level, area);
        Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
        boolean[] nest = {false}, deny = {false}; LivingEntity[] testedTarget = {null};
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity != testedTarget[0] || !(source.getDirectEntity() instanceof ThrownTrident)) return true;
            if (deny[0]) return false;
            if (nest[0]) {
                nest[0] = false;
                entity.invulnerableTime = 0;
                entity.hurtServer(level, level.damageSources().magic(), 1.0F);
                entity.invulnerableTime = 0;
            }
            return true;
        });
        try (SharedMeleeFixture f = new SharedMeleeFixture(player, origin)) {
            for (int x = -2; x <= 8; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y <= 2; y++) {
                BlockPos pos = origin.offset(x, y, z); BlockState state = level.getBlockState(pos);
                require(level.hasChunkAt(pos) && level.isInWorldBounds(pos) && state.isAir(), "Anchor fixture needs disposable loaded air");
                saved.put(pos, state); level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            }
            Vec3 start = player.position(); BlockPos ground = origin.offset(7, 0, 0);
            LivingEntity enemy = f.spawn(false, 4, 0);
            Villager villager = f.spawn(new Villager(EntityType.VILLAGER, level), 4, 4);
            for (boolean nativePrimary : new boolean[]{true, false}) {
                reset(player, inventory, start); ItemStack first = weapon(level, pair, nativePrimary);
                player.setItemSlot(EquipmentSlot.MAINHAND, first);
                require(GrapnelRiptide.project(first, player, 0) == 0, "Standing must keep the ordinary throw available");
                player.setShiftKeyDown(true);
                require(GrapnelRiptide.project(first, player, 0) > 0, "Crouching exposes the secondary's actual Riptide strength");
                player.setShiftKeyDown(false);
                ThrownTrident fake = directThrow(player, first, area);
                enemy.invulnerableTime = 0; hit(fake, enemy); groundAndTouch(fake, player, level, ground);
                require(fake.isRemoved() && !marked(player), "A fabricated elapsed-use argument cannot issue a recovered anchor");

                reset(player, inventory, start); ThrownTrident friendly = heldThrow(player, weapon(level, pair, nativePrimary), area);
                villager.invulnerableTime = 0; hit(friendly, villager); groundAndTouch(friendly, player, level, ground);
                require(friendly.isRemoved() && !marked(player), "A protected villager cannot create an anchor");

                reset(player, inventory, start); ThrownTrident cancelled = heldThrow(player, weapon(level, pair, nativePrimary), area);
                testedTarget[0] = enemy; deny[0] = true; enemy.invulnerableTime = 0; float beforeHit = enemy.getHealth();
                hit(cancelled, enemy); deny[0] = false;
                require(enemy.getHealth() == beforeHit && !pending(cancelled), "A denied hit cannot leave pending anchor evidence");
                groundAndTouch(cancelled, player, level, ground);
                require(!marked(player), "Picking up a denied hit cannot claim an anchor");

                reset(player, inventory, start); ThrownTrident nested = heldThrow(player, weapon(level, pair, nativePrimary), area);
                nest[0] = true; enemy.invulnerableTime = 0; beforeHit = enemy.getHealth(); hit(nested, enemy);
                require(!nest[0] && enemy.getHealth() < beforeHit && !pending(nested),
                    "A different nested loss during a real trident hit makes attribution ambiguous");
                groundAndTouch(nested, player, level, ground);
                require(!marked(player), "An ambiguous nested hit cannot issue a recovered anchor");
                testedTarget[0] = null;

                reset(player, inventory, start); ThrownTrident full = heldThrow(player, weapon(level, pair, nativePrimary), area);
                enemy.invulnerableTime = 0; hit(full, enemy);
                require(pending(full) && !marked(player), "An actual eligible hit leaves pending projectile evidence, not a copied item mark");
                ground(full, player, level, ground);
                for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) inventory.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
                full.playerTouch(player);
                require(full.isAlive() && !marked(player), "A full inventory cannot claim pickup");
                inventory.setItem(0, ItemStack.EMPTY); full.playerTouch(player);
                ItemStack recovered = inventory.getItem(0);
                require(full.isRemoved() && marked(player) && !recovered.isEmpty(), "The same real projectile may mark after a successful later pickup");
                inventory.setItem(0, recovered.copy()); ThunderAnchorSkills.tickServer(level.getServer());
                require(!marked(player), "An equal copied inventory object cannot inherit the anchor");

                reset(player, inventory, start); ThrownTrident real = heldThrow(player, weapon(level, pair, nativePrimary), area);
                enemy.invulnerableTime = 0; hit(real, enemy); ItemStack twin = real.getWeaponItem().copy(); inventory.setItem(1, twin);
                groundAndTouch(real, player, level, ground); recovered = inventory.getItem(0);
                require(real.isRemoved() && marked(player) && recovered != twin && inventory.getItem(1) == twin,
                    "The unique newly inserted stack, not a pre-existing equal trident, owns the anchor");
                player.setItemSlot(EquipmentSlot.MAINHAND, recovered); player.setYRot(0); player.setXRot(0); player.setDeltaMovement(Vec3.ZERO);
                villager.setPos(start.x + 4, start.y, start.z + 0.5D); enemy.invulnerableTime = 0;
                float health = enemy.getHealth(), protectedHealth = villager.getHealth();
                int bolts = level.getEntitiesOfClass(LightningBolt.class, area).size();
                Map<BlockPos, BlockState> beforeDash = new LinkedHashMap<>();
                for (BlockPos pos : saved.keySet()) beforeDash.put(pos, level.getBlockState(pos));
                charge(player, recovered, 10);
                require(player.isAutoSpinAttack() && player.getDeltaMovement().x > 0.1D
                    && Math.abs(player.getDeltaMovement().z) < 0.1D && !marked(player) && dashing(player),
                    "A real wet crouching release guides the push toward the anchor rather than the look direction");
                player.move(MoverType.SELF, new Vec3(1.5D, 0, 0));
                player.move(MoverType.SELF, new Vec3(1.5D, 0, 0));
                player.move(MoverType.SELF, new Vec3(0.4D, 0, 0));
                require(dashing(player) && enemy.getHealth() == health && villager.getHealth() == protectedHealth,
                    "Observed contact cannot damage before the end-of-tick position check");
                clearSpin(player); // Simulate a spin ending on collision after the observed movement.
                ThunderAnchorSkills.tickServer(level.getServer());
                require(enemy.getHealth() < health && villager.getHealth() == protectedHealth && !dashing(player),
                    "Settled contact discharges once against an eligible enemy, not the protected villager");
                float afterDischarge = enemy.getHealth(); ThunderAnchorSkills.tickServer(level.getServer());
                require(enemy.getHealth() == afterDischarge, "A settled dash cannot discharge twice");
                require(level.getEntitiesOfClass(LightningBolt.class, area).size() == bolts, "The dash discharge is virtual, not a new bolt");
                for (var entry : beforeDash.entrySet()) require(level.getBlockState(entry.getKey()).equals(entry.getValue()),
                    "The virtual dash discharge cannot replace water or place fire");

                reset(player, inventory, start); ThrownTrident blocked = heldThrow(player, weapon(level, pair, nativePrimary), area);
                enemy.invulnerableTime = 0; hit(blocked, enemy); groundAndTouch(blocked, player, level, ground);
                recovered = inventory.getItem(0); require(marked(player), "Wall control needs a recovered anchor");
                BlockPos wall = origin.offset(2, 0, 0); level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
                player.setYRot(0); player.setXRot(0); player.setDeltaMovement(Vec3.ZERO); enemy.invulnerableTime = 0; health = enemy.getHealth();
                charge(player, recovered, 10);
                require(marked(player) && !dashing(player) && enemy.getHealth() == health,
                    "An obstructed anchor does not redirect, consume, or damage through the wall");
                level.setBlockAndUpdate(wall, Blocks.WATER.defaultBlockState());
                level.setBlockAndUpdate(wall.above(), Blocks.WATER.defaultBlockState());

                reset(player, inventory, start); ThrownTrident teleported = heldThrow(player, weapon(level, pair, nativePrimary), area);
                enemy.invulnerableTime = 0; hit(teleported, enemy); groundAndTouch(teleported, player, level, ground);
                recovered = inventory.getItem(0); require(marked(player), "Teleport control needs a recovered anchor");
                player.setYRot(0); player.setXRot(0); player.setDeltaMovement(Vec3.ZERO); enemy.invulnerableTime = 0; health = enemy.getHealth();
                charge(player, recovered, 10); require(dashing(player), "Teleport control needs an attributed dash");
                player.setPos(start.add(4, 0, 0)); ThunderAnchorSkills.tickServer(level.getServer());
                require(!dashing(player) && enemy.getHealth() == health, "A teleport without observed movement cannot discharge");

                reset(player, inventory, start); ThrownTrident corrected = heldThrow(player, weapon(level, pair, nativePrimary), area);
                enemy.invulnerableTime = 0; hit(corrected, enemy); groundAndTouch(corrected, player, level, ground);
                recovered = inventory.getItem(0); require(marked(player), "Correction control needs a recovered anchor");
                player.setYRot(0); player.setXRot(0); player.setDeltaMovement(Vec3.ZERO); enemy.invulnerableTime = 0; health = enemy.getHealth();
                charge(player, recovered, 10); player.move(MoverType.SELF, new Vec3(3.4D, 0, 0));
                require(dashing(player) && enemy.getHealth() == health, "Prepared contact must wait for settlement");
                player.setPos(start); ThunderAnchorSkills.tickServer(level.getServer());
                require(!dashing(player) && enemy.getHealth() == health,
                    "A same-tick correction after observed contact cannot deal damage");
            }
        } finally {
            nest[0] = false; deny[0] = false; testedTarget[0] = null;
            ThunderAnchorRecovery.clearPlayer(player.getUUID()); ThunderAnchorSkills.clearPlayer(player.getUUID());
            for (ThrownTrident trident : level.getEntitiesOfClass(ThrownTrident.class, area)) if (!existing.contains(trident.getUUID())) trident.discard();
            for (var entry : saved.entrySet()) level.setBlockAndUpdate(entry.getKey(), entry.getValue());
            player.stopUsingItem(); ticks.setInt(player, oldTicks); damage.setFloat(player, oldDamage); item.set(player, oldItem);
            flag().invoke(player, 4, oldSpin); player.setShiftKeyDown(oldShift);
            for (int i = 0; i < oldInventory.length; i++) inventory.setItem(i, oldInventory[i]);
            inventory.setSelectedSlot(selected); refreshWater(player);
        }
    }
    private static ItemStack weapon(ServerLevel level, FusedPair pair, boolean nativePrimary) {
        ItemStack stack = new ItemStack(Items.TRIDENT); FusionStationOperations.applyFusedPairToGear(stack, pair, level.registryAccess());
        if (!nativePrimary) stack.remove(DataComponents.ENCHANTMENTS);
        return stack;
    }
    private static ThrownTrident heldThrow(ServerPlayer player, ItemStack stack, AABB area) throws Exception {
        player.setShiftKeyDown(false); player.setItemSlot(EquipmentSlot.MAINHAND, stack); Set<UUID> before = tridentIds(player.level(), area);
        require(((TridentItem) stack.getItem()).use(player.level(), player, InteractionHand.MAIN_HAND) == InteractionResult.CONSUME,
            "Standing trident use must start");
        field("useItemRemaining").setInt(player, stack.getUseDuration(player) - 10); player.releaseUsingItem();
        return oneTrident(player, area, before);
    }
    private static ThrownTrident directThrow(ServerPlayer player, ItemStack stack, AABB area) {
        Set<UUID> before = tridentIds(player.level(), area); player.startUsingItem(InteractionHand.MAIN_HAND);
        require(((TridentItem) stack.getItem()).releaseUsing(stack, player.level(), player, stack.getUseDuration(player) - 10),
            "An uncharged direct invocation may still follow vanilla's throw path");
        player.stopUsingItem(); return oneTrident(player, area, before);
    }
    private static ThrownTrident oneTrident(ServerPlayer player, AABB area, Set<UUID> before) {
        var found = player.level().getEntitiesOfClass(ThrownTrident.class, area,
            trident -> !before.contains(trident.getUUID()) && trident.getOwner() == player);
        require(found.size() == 1, "Exactly one real trident must be inserted"); return found.getFirst();
    }
    private static Set<UUID> tridentIds(ServerLevel level, AABB area) {
        Set<UUID> ids = new HashSet<>(); for (ThrownTrident trident : level.getEntitiesOfClass(ThrownTrident.class, area)) ids.add(trident.getUUID()); return ids;
    }
    private static void hit(ThrownTrident trident, LivingEntity target) throws Exception {
        Method method = ThrownTrident.class.getDeclaredMethod("onHitEntity", EntityHitResult.class); method.setAccessible(true);
        method.invoke(trident, new EntityHitResult(target, target.getBoundingBox().getCenter()));
    }
    private static void ground(ThrownTrident trident, ServerPlayer player, ServerLevel level, BlockPos block) throws Exception {
        level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
        Method method = AbstractArrow.class.getDeclaredMethod("onHitBlock", BlockHitResult.class); method.setAccessible(true);
        method.invoke(trident, new BlockHitResult(Vec3.atCenterOf(block), Direction.WEST, block, false));
        level.setBlockAndUpdate(block, Blocks.WATER.defaultBlockState()); trident.setPos(player.position()); trident.shakeTime = 0;
    }
    private static void groundAndTouch(ThrownTrident trident, ServerPlayer player, ServerLevel level, BlockPos block) throws Exception {
        ground(trident, player, level, block); trident.playerTouch(player);
    }
    private static void charge(ServerPlayer player, ItemStack stack, int ticks) throws Exception {
        player.setShiftKeyDown(true); refreshWater(player);
        require(player.isInWaterOrRain() && ((TridentItem) stack.getItem()).use(player.level(), player, InteractionHand.MAIN_HAND) == InteractionResult.CONSUME,
            "The crouching wet use must start normally");
        field("useItemRemaining").setInt(player, stack.getUseDuration(player) - ticks); player.releaseUsingItem();
    }
    private static void reset(ServerPlayer player, Inventory inventory, Vec3 start) throws Exception {
        ThunderAnchorRecovery.clearPlayer(player.getUUID()); ThunderAnchorSkills.clearPlayer(player.getUUID()); player.stopUsingItem(); clearSpin(player);
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) inventory.setItem(i, ItemStack.EMPTY);
        inventory.setSelectedSlot(0); player.setShiftKeyDown(false); player.setPos(start); player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(false); player.setYRot(-90); player.setXRot(0); refreshWater(player);
    }
    private static boolean marked(ServerPlayer player) throws Exception { return contains(ThunderAnchorSkills.class, "MARKS", player.getUUID()); }
    private static boolean dashing(ServerPlayer player) throws Exception { return contains(ThunderAnchorSkills.class, "DASHES", player.getUUID()); }
    private static boolean pending(ThrownTrident trident) throws Exception { return contains(ThunderAnchorRecovery.class, "HITS", trident); }
    private static boolean contains(Class<?> type, String name, Object key) throws Exception {
        Field field = type.getDeclaredField(name); field.setAccessible(true); return ((Map<?, ?>) field.get(null)).containsKey(key);
    }
    private static Field field(String name) throws Exception { Field field = LivingEntity.class.getDeclaredField(name); field.setAccessible(true); return field; }
    private static Method flag() throws Exception {
        Method method = LivingEntity.class.getDeclaredMethod("setLivingEntityFlag", int.class, boolean.class); method.setAccessible(true); return method;
    }
    private static void clearSpin(ServerPlayer player) throws Exception {
        field("autoSpinAttackTicks").setInt(player, 0); field("autoSpinAttackDmg").setFloat(player, 0);
        field("autoSpinAttackItemStack").set(player, null); flag().invoke(player, 4, false);
    }
    private static void refreshWater(Entity entity) throws Exception {
        Method method = Entity.class.getDeclaredMethod("updateFluidInteraction"); method.setAccessible(true); method.invoke(entity);
    }
}
