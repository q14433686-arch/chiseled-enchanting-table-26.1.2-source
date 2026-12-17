package enchantment_fusion.smoke;

import static enchantment_fusion.smoke.SharedMeleeFixture.require;

import enchantment_fusion.mechanics.MatrixEffectExecutor;
import enchantment_fusion.mechanics.ProjectilePathTracker;
import enchantment_fusion.mechanics.signatures.ConfirmedArrow;
import enchantment_fusion.mechanics.signatures.MatrixArrowRecovery;
import enchantment_fusion.mixin.AbstractArrowAccessor;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.registry.FusionDataComponents;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Real bow/crossbow launches, solid-block collision and vanilla pickup; flight and wait are advanced manually. */
final class MatrixArrowRecallProbe {
    private MatrixArrowRecallProbe() {}
    static void exercise(ServerPlayer player, BlockPos origin) throws Exception {
        ServerLevel level = player.level(); AABB area = new AABB(origin).inflate(16);
        require(level.hasChunkAt(origin) && level.isInWorldBounds(origin), "Arrow fixture needs loaded space");
        int size = player.getInventory().getContainerSize(); ItemStack[] inventory = new ItemStack[size];
        for (int i = 0; i < size; i++) { inventory[i] = player.getInventory().getItem(i); player.getInventory().setItem(i, ItemStack.EMPTY); }
        Vec3 oldPos = player.position(), oldVelocity = player.getDeltaMovement(); float oldYaw = player.getYRot(), oldPitch = player.getXRot();
        GameType mode = player.gameMode.getGameModeForPlayer();
        List<AbstractArrow> oldArrows = new ArrayList<>(level.getEntitiesOfClass(AbstractArrow.class, area));
        BlockPos wall = origin.offset(5, 1, 0), middle = origin.offset(2, 1, 0);
        BlockState oldWall = level.getBlockState(wall), oldMiddle = level.getBlockState(middle);
        try {
            require(oldWall.isAir() && oldMiddle.isAir(), "Arrow fixture requires a clear disposable firing lane");
            player.stopUsingItem(); player.setGameMode(GameType.SURVIVAL);
            player.setPos(origin.getX() + .5D, origin.getY(), origin.getZ() + .5D); player.setDeltaMovement(Vec3.ZERO);
            player.setYRot(-90); player.setXRot(0);
            require(level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState()), "Arrow backstop placement failed");
            ItemStack bow = launcher(Items.BOW); player.setItemInHand(InteractionHand.MAIN_HAND, bow);
            for (Item ammo : List.of(Items.ARROW, Items.TIPPED_ARROW, Items.SPECTRAL_ARROW)) {
                clearExcept(player, bow); reset(player);
                ItemStack supplied = new ItemStack(ammo);
                if (ammo != Items.ARROW) supplied.set(DataComponents.CUSTOM_NAME, Component.literal("Original fixture ammunition"));
                player.setItemInHand(InteractionHand.OFF_HAND, supplied);
                AbstractArrow arrow = shoot(player, bow, area);
                ItemStack snapshot = arrow.getPickupItemStackOrigin().copy();
                require(snapshot.is(ammo) && MatrixArrowRecovery.request(level, player, arrow.getUUID()),
                    "A real central launch with an allowed original arrow must be eligible");
                MatrixArrowRecovery.tickServer(level.getServer());
                require(arrow.isAlive() && pending().containsKey(arrow), "A flying arrow cannot be picked up early");
                ground(arrow);
                require(arrow.shakeTime > 0, "A real block collision must preserve the ordinary arrow shake");
                MatrixArrowRecovery.tickServer(level.getServer());
                require(arrow.isAlive() && pending().containsKey(arrow), "A shaking arrow cannot be picked up early");
                arrow.shakeTime = 0;
                if (ammo == Items.TIPPED_ARROW) {
                    require(level.setBlockAndUpdate(middle, Blocks.STONE.defaultBlockState()), "Line-of-sight wall placement failed");
                    MatrixArrowRecovery.tickServer(level.getServer());
                    require(arrow.isAlive() && pending().containsKey(arrow), "A wall blocks the recall attempt");
                    level.setBlockAndUpdate(middle, oldMiddle);
                }
                MatrixArrowRecovery.tickServer(level.getServer());
                require(!arrow.isAlive() && matching(player, snapshot) == 1,
                    "Vanilla pickup must return the exact original ammunition and components once");
                MatrixArrowRecovery.tickServer(level.getServer());
                require(matching(player, snapshot) == 1, "A consumed offer cannot mint a second arrow");
            }

            clearExcept(player, bow); reset(player); player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
            AbstractArrow full = shoot(player, bow, area);
            require(MatrixArrowRecovery.request(level, player, full.getUUID()), "Full-inventory control requires a real offer");
            ground(full); full.shakeTime = 0; ItemStack fullSnapshot = full.getPickupItemStackOrigin().copy();
            for (int i = 0; i < size; i++) if (player.getInventory().getItem(i) != bow)
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            MatrixArrowRecovery.tickServer(level.getServer());
            require(full.isAlive() && !pending().containsKey(full) && matching(player, fullSnapshot) == 0,
                "A full inventory leaves the same grounded arrow without a duplicate");
            clearExcept(player, bow); MatrixArrowRecovery.tickServer(level.getServer());
            require(full.isAlive(), "A failed one-use offer must not retry after inventory changes");
            full.playerTouch(player);
            require(!full.isAlive() && matching(player, fullSnapshot) == 1, "Normal vanilla pickup can still collect it later");

            clearExcept(player, bow); reset(player); player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
            AbstractArrow changed = shoot(player, bow, area);
            require(MatrixArrowRecovery.request(level, player, changed.getUUID()), "Identity control needs a real offer");
            require(changed.getSlot(0).set(changed.getPickupItemStackOrigin().copy()), "Replace the original pickup stack");
            MatrixArrowRecovery.tickServer(level.getServer());
            require(changed.isAlive() && !pending().containsKey(changed), "A copied replacement stack invalidates the offer"); changed.discard();

            clearExcept(player, bow); reset(player); player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
            AbstractArrow redirected = shoot(player, bow, area);
            redirected.setOwner((Entity) null); redirected.setOwner(player);
            require(!ConfirmedArrow.isProvenLiveLaunch(player, redirected)
                && !MatrixArrowRecovery.request(level, player, redirected.getUUID()),
                "Changing the owner away and back cannot restore launch evidence"); redirected.discard();

            clearExcept(player, bow); reset(player); player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
            AbstractArrow restricted = shoot(player, bow, area); restricted.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            require(!MatrixArrowRecovery.request(level, player, restricted.getUUID()), "Creative-only ammunition cannot be converted to survival pickup");
            restricted.discard();
            Arrow fabricated = new Arrow(level, player, new ItemStack(Items.ARROW), bow);
            require(level.addFreshEntity(fabricated), "Unlaunched control enters the world");
            require(!MatrixArrowRecovery.request(level, player, fabricated.getUUID()), "A fabricated owner-matching arrow is not a real shot"); fabricated.discard();

            clearExcept(player, bow); reset(player); ItemStack crossbow = launcher(Items.CROSSBOW);
            player.setItemInHand(InteractionHand.MAIN_HAND, crossbow); player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
            AbstractArrow cross = shoot(player, crossbow, area);
            require(MatrixArrowRecovery.request(level, player, cross.getUUID()), "A real crossbow center shot also has launch evidence");
            ground(cross); cross.shakeTime = 0; MatrixArrowRecovery.tickServer(level.getServer());
            require(!cross.isAlive(), "An eligible real crossbow arrow uses vanilla pickup");
        } finally {
            reset(player); level.setBlockAndUpdate(wall, oldWall); level.setBlockAndUpdate(middle, oldMiddle);
            for (AbstractArrow arrow : level.getEntitiesOfClass(AbstractArrow.class, area)) if (!oldArrows.contains(arrow)) arrow.discard();
            for (int i = 0; i < size; i++) player.getInventory().setItem(i, inventory[i]);
            player.setGameMode(mode); player.setPos(oldPos); player.setDeltaMovement(oldVelocity); player.setYRot(oldYaw); player.setXRot(oldPitch);
        }
    }
    private static ItemStack launcher(Item item) {
        ItemStack result = new ItemStack(item);
        result.set(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY.append(
            FusedPair.clean("minecraft:power", 1, "minecraft:loyalty", 1)));
        return result;
    }
    private static AbstractArrow shoot(ServerPlayer player, ItemStack launcher, AABB area) {
        ServerLevel level = player.level(); List<AbstractArrow> before = new ArrayList<>(level.getEntitiesOfClass(AbstractArrow.class, area));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        if (launcher.getItem() instanceof BowItem bow) {
            require(bow.releaseUsing(launcher, level, player, launcher.getUseDuration(player) - 20), "Real bow must release");
            player.stopUsingItem();
        } else {
            CrossbowItem crossbow = (CrossbowItem) launcher.getItem(); int duration = CrossbowItem.getChargeDuration(launcher, player);
            crossbow.onUseTick(level, player, launcher, launcher.getUseDuration(player) - duration); player.stopUsingItem();
            require(CrossbowItem.isCharged(launcher), "Real crossbow must load");
            crossbow.performShooting(level, player, InteractionHand.MAIN_HAND, launcher, 3.15F, 1.0F, null);
        }
        List<AbstractArrow> found = level.getEntitiesOfClass(AbstractArrow.class, area, a -> !before.contains(a) && a.getOwner() == player);
        require(found.size() == 1, "Exactly one actual central arrow must enter the world");
        AbstractArrow arrow = found.getFirst(); ConfirmedArrow.sample(arrow);
        require(ConfirmedArrow.isProvenLiveLaunch(player, arrow), "Actual launch and world insertion must be observed");
        require(ProjectilePathTracker.pathForEvent(arrow.getUUID(), player.getUUID(), level.dimension(), level.getGameTime()).isPresent(),
            "The exact real projectile must have a matching flight path");
        // Preserve the actual spawned arrow but prepare a deterministic straight trajectory,
        // as in the other server probes; natural player aim and draw timing remain untested.
        arrow.setNoGravity(true); arrow.shoot(1, 0, 0, 3, 0); return arrow;
    }
    private static void ground(AbstractArrow arrow) {
        for (int i = 0; i < 8 && arrow.isAlive() && !((AbstractArrowAccessor) (Object) arrow).ef$isInGround(); i++) arrow.tick();
        require(arrow.isAlive() && ((AbstractArrowAccessor) (Object) arrow).ef$isInGround(),
            "The actual arrow must hit the solid backstop; alive=" + arrow.isAlive() + " pos=" + arrow.position()
                + " velocity=" + arrow.getDeltaMovement());
    }
    private static int matching(ServerPlayer player, ItemStack sample) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, sample)) count += stack.getCount();
        }
        return count;
    }
    private static void clearExcept(ServerPlayer player, ItemStack keep) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (player.getInventory().getItem(i) != keep) player.getInventory().setItem(i, ItemStack.EMPTY);
    }
    private static Map<?, ?> pending() throws Exception {
        Field field = MatrixArrowRecovery.class.getDeclaredField("PENDING"); field.setAccessible(true); return (Map<?, ?>) field.get(null);
    }
    private static void reset(ServerPlayer player) {
        MatrixArrowRecovery.clearPlayer(player.getUUID()); ConfirmedArrow.clearPlayer(player.getUUID());
        ProjectilePathTracker.flushAll(); MatrixEffectExecutor.clearCooldowns();
    }
}
