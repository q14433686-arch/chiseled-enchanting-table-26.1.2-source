package enchantment_fusion.smoke;

import static enchantment_fusion.smoke.SharedMeleeFixture.require;

import enchantment_fusion.mechanics.MatrixEffectExecutor;
import enchantment_fusion.mechanics.transmute.DroppedItemOwnerAccess;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.model.TriggerType;
import enchantment_fusion.registry.FusionDataComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Real server game-mode block breaks and vanilla entities; timing and controls are prepared. */
final class MatrixHarvestRecallProbe {
    private MatrixHarvestRecallProbe() {}
    static void exercise(ServerPlayer player, BlockPos pos) throws Exception {
        ServerLevel level = player.level(); AABB area = new AABB(pos).inflate(6);
        require(level.hasChunkAt(pos) && level.isInWorldBounds(pos), "Harvest fixture needs loaded space");
        BlockState savedBlock = level.getBlockState(pos), savedWall = level.getBlockState(pos.west());
        GameType mode = player.gameMode.getGameModeForPlayer(); Vec3 oldPos = player.position(), oldVelocity = player.getDeltaMovement();
        boolean sneaking = player.isShiftKeyDown(); MobEffectInstance oldSpeed = player.getEffect(MobEffects.SPEED);
        int size = player.getInventory().getContainerSize(); ItemStack[] inventory = new ItemStack[size];
        for (int i = 0; i < size; i++) { inventory[i] = player.getInventory().getItem(i); player.getInventory().setItem(i, ItemStack.EMPTY); }
        List<ItemEntity> oldItems = new ArrayList<>(level.getEntitiesOfClass(ItemEntity.class, area));
        List<ExperienceOrb> oldOrbs = new ArrayList<>(level.getEntitiesOfClass(ExperienceOrb.class, area));
        UUID other = UUID.randomUUID(); boolean[] denied = {false};
        PlayerBlockBreakEvents.BEFORE.register((world, actor, where, state, blockEntity) ->
            actor != player || !where.equals(pos) || !denied[0]);
        ItemEntity foreign = new ItemEntity(level, pos.getX() + .5D, pos.getY() + .5D, pos.getZ() + 1.5D, new ItemStack(Items.DIAMOND));
        ExperienceOrb foreignXp = new ExperienceOrb(level, pos.getX() + .5D, pos.getY() + .5D, pos.getZ() + 1.8D, 3);
        var border = level.getWorldBorder(); double borderX = border.getCenterX(), borderZ = border.getCenterZ(), borderSize = border.getSize();
        try {
            RecallProbeAccess.clear("EventDropRecall", player.getUUID());
            player.stopUsingItem(); player.setGameMode(GameType.SURVIVAL); player.setShiftKeyDown(false);
            player.setPos(pos.getX() - 2.5D, pos.getY(), pos.getZ() + .5D); player.setDeltaMovement(Vec3.ZERO);
            foreign.setTarget(other); foreign.setDefaultPickUpDelay(); foreign.setDeltaMovement(Vec3.ZERO);
            foreignXp.setDeltaMovement(Vec3.ZERO);
            require(level.addFreshEntity(foreign) && level.addFreshEntity(foreignXp), "Foreign controls must enter the world");
            Vec3 foreignPos = foreign.position(), foreignXpPos = foreignXp.position();
            ItemStack pick = pick("minecraft:fortune", "minecraft:loyalty"); player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            MatrixEffectExecutor.clearCooldowns();
            require(level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()), "Fixture block placement failed");
            denied[0] = true;
            require(!player.gameMode.destroyBlock(pos) && RecallProbeAccess.routes("EventDropRecall").isEmpty(),
                "A cancelled real break must not publish a route");
            denied[0] = false;
            ItemEntity drop = breakBlock(level, player, pos, oldItems, foreign);
            require(RecallProbeAccess.routes("EventDropRecall").containsKey(drop) && drop.hasPickUpDelay(),
                "RETURN must route the real block loot while retaining its pickup delay");
            drop.setDeltaMovement(Vec3.ZERO); Vec3 start = drop.position();
            RecallProbeAccess.tick("EventDropRecall", level.getServer());
            require(drop.position().equals(start) && drop.getDeltaMovement().lengthSqr() == 0 && drop.hasPickUpDelay(),
                "A pending pickup delay must never be reset or bypassed");
            require(level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState()), "Fixture wall placement failed");
            drop.setNoPickUpDelay(); RecallProbeAccess.tick("EventDropRecall", level.getServer());
            require(drop.getDeltaMovement().lengthSqr() == 0 && RecallProbeAccess.routes("EventDropRecall").containsKey(drop),
                "A solid wall must block movement without spending the route");
            level.setBlockAndUpdate(pos.west(), savedWall);
            RecallProbeAccess.tick("EventDropRecall", level.getServer());
            require(drop.position().equals(start) && drop.getDeltaMovement().length() > 0
                && drop.getDeltaMovement().length() <= .35D + 1.0E-6D,
                "A clear path applies bounded velocity to the original item, not a teleport");
            require(foreign.position().equals(foreignPos) && foreignXp.position().equals(foreignXpPos)
                && foreign.hasPickUpDelay() && other.equals(((DroppedItemOwnerAccess) (Object) foreign).ef$pickupTarget()),
                "Unrelated protected items and pre-existing XP must remain unchanged");
            drop.setTarget(other); drop.setDeltaMovement(Vec3.ZERO);
            RecallProbeAccess.tick("EventDropRecall", level.getServer());
            require(!RecallProbeAccess.routes("EventDropRecall").containsKey(drop) && drop.getDeltaMovement().lengthSqr() == 0,
                "A changed pickup target invalidates the route");
            drop.discard();

            // Efficiency ▷ Punch is a dedicated RangedWork direction and intentionally
            // suppresses the generic matrix. Use an unclaimed Fortune ▷ Punch pair instead.
            player.setItemInHand(InteractionHand.MAIN_HAND, pick("minecraft:fortune", "minecraft:punch"));
            drop = breakBlock(level, player, pos, oldItems, foreign);
            require(RecallProbeAccess.routes("EventDropRecall").containsKey(drop), "GALE must route its actual block drop");
            drop.setNoPickUpDelay(); drop.setItem(drop.getItem().copy()); drop.setDeltaMovement(Vec3.ZERO);
            RecallProbeAccess.tick("EventDropRecall", level.getServer());
            require(!RecallProbeAccess.routes("EventDropRecall").containsKey(drop) && drop.isAlive(),
                "A replaced or merged stack must lose the route and remain in the world");
            drop.discard();

            drop = breakBlock(level, player, pos, oldItems, foreign);
            require(RecallProbeAccess.routes("EventDropRecall").containsKey(drop), "A new real break may route again");
            border.setCenter(pos.getX() + 100, pos.getZ() + 100); border.setSize(2);
            drop.setNoPickUpDelay(); drop.setDeltaMovement(Vec3.ZERO);
            RecallProbeAccess.tick("EventDropRecall", level.getServer());
            require(!RecallProbeAccess.routes("EventDropRecall").containsKey(drop) && drop.getDeltaMovement().lengthSqr() == 0,
                "A world-border permission change must cancel the route");
            border.setCenter(borderX, borderZ); border.setSize(borderSize); drop.discard();

            drop = breakBlock(level, player, pos, oldItems, foreign); drop.setNoPickUpDelay();
            ItemStack held = player.getMainHandItem();
            for (int i = 0; i < size; i++) if (player.getInventory().getItem(i) != held)
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            int count = drop.getItem().getCount(); drop.playerTouch(player);
            require(drop.isAlive() && drop.getItem().getCount() == count,
                "A full inventory leaves the real drop in the world");
            RecallProbeAccess.clear("EventDropRecall", player.getUUID()); drop.discard();
            MatrixEffectExecutor.clearCooldowns();
            MatrixEffectExecutor.dispatch(level, player, held, TriggerType.ON_MELEE_STRIKE, null, player.position(), true);
            require(RecallProbeAccess.routes("EventDropRecall").isEmpty() && foreign.position().equals(foreignPos)
                && foreignXp.position().equals(foreignXpPos), "A non-harvest effect cannot claim nearby resources");
        } finally {
            denied[0] = false; RecallProbeAccess.clear("EventDropRecall", player.getUUID()); MatrixEffectExecutor.clearCooldowns();
            border.setCenter(borderX, borderZ); border.setSize(borderSize);
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) if (!oldItems.contains(item)) item.discard();
            for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, area)) if (!oldOrbs.contains(orb)) orb.discard();
            level.setBlockAndUpdate(pos, savedBlock); level.setBlockAndUpdate(pos.west(), savedWall);
            for (int i = 0; i < size; i++) player.getInventory().setItem(i, inventory[i]);
            player.removeEffect(MobEffects.SPEED); if (oldSpeed != null) player.addEffect(oldSpeed);
            player.setShiftKeyDown(sneaking); player.setGameMode(mode); player.setPos(oldPos); player.setDeltaMovement(oldVelocity);
        }
    }
    private static ItemStack pick(String primary, String secondary) {
        ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE);
        stack.set(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY.append(FusedPair.clean(primary, 1, secondary, 1)));
        return stack;
    }
    private static ItemEntity breakBlock(ServerLevel level, ServerPlayer player, BlockPos pos, List<ItemEntity> old, ItemEntity foreign) {
        MatrixEffectExecutor.clearCooldowns();
        List<ItemEntity> before = new ArrayList<>(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)));
        if (!level.getBlockState(pos).is(Blocks.STONE)) require(level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()), "Replace test block");
        require(player.gameMode.destroyBlock(pos), "The actual block break must succeed");
        var found = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4),
            item -> item.isAlive() && !old.contains(item) && !before.contains(item) && item != foreign && item.getItem().is(Items.COBBLESTONE));
        require(found.size() == 1, "One original cobblestone entity must be generated");
        return found.getFirst();
    }
}
