package enchantment_fusion.smoke;

import static enchantment_fusion.smoke.SharedMeleeFixture.require;

import enchantment_fusion.mechanics.signatures.HeavyCrushMath;
import enchantment_fusion.mechanics.signatures.HeavyCrushSkill;
import enchantment_fusion.mechanics.signatures.MeleeAttackThemes;
import enchantment_fusion.mechanics.signatures.MeleeSilkIntercept;
import enchantment_fusion.mechanics.signatures.MeleeSilkSealSkills;
import enchantment_fusion.mechanics.signatures.PhantomVolley;
import enchantment_fusion.mechanics.signatures.RangedPrimary;
import enchantment_fusion.mechanics.signatures.RangedWearSkills;
import enchantment_fusion.mechanics.signatures.SilkHeldArrowAccess;
import enchantment_fusion.mechanics.signatures.ServerAirAttackMiss;
import enchantment_fusion.mechanics.signatures.SoulBladeSkills;
import enchantment_fusion.mechanics.FusionStationOperations;
import enchantment_fusion.mechanics.ProjectilePathTracker;
import enchantment_fusion.mixin.AbstractArrowAccessor;
import enchantment_fusion.mixin.LivingEntityAttackChargeAccessor;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.registry.FusionDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** Prepared real-arrow cases, not natural client input, crash recovery or multiplayer acceptance. */
final class MeleeSilkInterceptProbe {
    private MeleeSilkInterceptProbe() {}
    private static void charge(ServerPlayer player, boolean full) {
        ((LivingEntityAttackChargeAccessor) (Object) player).ef$setAttackStrengthTicker(full ? 200 : 0);
    }
    private static boolean held(AbstractArrow arrow) { return ((SilkHeldArrowAccess) (Object) arrow).ef$isSilkHeld(); }
    private static void swing(ServerPlayer player, InteractionHand hand) {
        player.connection.handleAnimate(new ServerboundSwingPacket(hand));
    }
    private static void request(ServerPlayer player) { require(MeleeSilkIntercept.requestAirAttack(player), "Candidate weapon must accept a request"); }
    private static void place(ServerPlayer player, AbstractArrow arrow, List<AbstractArrow> created) {
        arrow.setPos(player.getEyePosition().add(2, 0, 0)); arrow.setDeltaMovement(new Vec3(-1.5D, 0, 0));
        require(player.level().addFreshEntity(arrow), "The original arrow must enter the world"); created.add(arrow);
    }
    private static ItemStack tipped() {
        ItemStack item = new ItemStack(Items.TIPPED_ARROW);
        item.set(DataComponents.CUSTOM_NAME, Component.literal("Original intercepted arrow"));
        item.set(DataComponents.POTION_CONTENTS, PotionContents.EMPTY.withEffectAdded(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1)));
        return item;
    }
    private static Arrow arrow(ServerPlayer player, LivingEntity shooter, List<AbstractArrow> created) {
        Arrow arrow = new Arrow(player.level(), shooter, tipped(), new ItemStack(Items.BOW));
        arrow.pickup = AbstractArrow.Pickup.ALLOWED; arrow.setBaseDamage(3.75D); arrow.setCritArrow(true);
        ((AbstractArrowAccessor) (Object) arrow).ef$setPierceLevel((byte) 2); arrow.setRemainingFireTicks(57);
        place(player, arrow, created); return arrow;
    }
    static void exercise(ServerPlayer player, BlockPos origin, String attack) throws Exception {
        FusedPair pair = FusedPair.clean(attack, 4, MeleeSilkSealSkills.SILK, 1);
        SharedMeleeFixture.checkStation(player.level(), pair,
            List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_SPEAR, Items.MACE),
            List.of(Items.TRIDENT, Items.DIAMOND_PICKAXE, Items.DIAMOND_HELMET, Items.BOW));
        List<AbstractArrow> created = new ArrayList<>(); List<java.util.UUID> syntheticPathOwners = new ArrayList<>();
        boolean sneaking = player.isShiftKeyDown(); float headYaw = player.getYHeadRot();
        BlockPos wall = origin.offset(1, 1, 0), farWall = origin.offset(3, 1, 0); ServerLevel level = player.level();
        BlockState oldWall = level.getBlockState(wall), oldFarWall = level.getBlockState(farWall);
        try (SharedMeleeFixture f = new SharedMeleeFixture(player, origin)) {
            MeleeSilkIntercept.clearPlayer(player.getUUID()); player.setShiftKeyDown(false);
            player.setYRot(-90); player.setYHeadRot(-90); player.setXRot(0);
            ItemStack weapon = f.equip(Items.DIAMOND_SWORD, pair);
            LivingEntity shooter = f.spawn(false, 10, 2); // hostile even when the primary is Bane
            syntheticPathOwners.add(shooter.getUUID());
            LivingEntity target = f.spawn(MeleeAttackThemes.BANE.equals(attack), 5, 0);
            if (MeleeAttackThemes.BANE.equals(attack)) target.setPos(target.position().add(0, 0.9D, 0));
            Villager villager = f.spawn(new Villager(EntityType.VILLAGER, level), 5, 3);

            Arrow friendly = new Arrow(level, player, tipped(), null); place(player, friendly, created);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(friendly), "The player's own arrow cannot be caught"); friendly.discard();
            Arrow villagerArrow = new Arrow(level, villager, new ItemStack(Items.ARROW), null); place(player, villagerArrow, created);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(villagerArrow), "A protected villager's arrow cannot be caught"); villagerArrow.discard();
            Arrow ghost = arrow(player, shooter, created); PhantomVolley.markGhost(ghost, player, null);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(ghost), "A phantom arrow cannot become real ammunition"); ghost.discard();

            // The protected EntityReference setter must notice even a temporary null owner.
            Arrow ownerChange = arrow(player, shooter, created);
            var ownerPath = ProjectilePathTracker.recordAttributedStep(ownerChange.getUUID(), shooter.getUUID(), level.dimension(),
                ProjectilePathTracker.PathSourceKind.ARROW, ownerChange.getWeaponItem(), ownerChange.position(),
                ownerChange.getDeltaMovement(), level.getGameTime(), false);
            require(ownerPath != null, "Prepare a path before the owner changes");
            var beforeChange = ownerPath.snapshotSamples();
            ownerChange.setOwner((Entity) null); ownerChange.setOwner(shooter);
            require(ownerPath.attributionSealed() && ProjectilePathTracker.recordAttributedStep(ownerChange.getUUID(),
                shooter.getUUID(), level.dimension(), ProjectilePathTracker.PathSourceKind.ARROW, ownerChange.getWeaponItem(),
                ownerChange.position().add(2, 0, 0), ownerChange.getDeltaMovement(), level.getGameTime(), false) == null
                && ownerPath.snapshotSamples().equals(beforeChange),
                "A temporary null owner seals the old path even when the original shooter returns");
            ownerChange.discard();

            Arrow original = arrow(player, shooter, created); Vec3 incoming = original.getDeltaMovement();
            ItemStack pickup = original.getPickupItemStackOrigin(), pickupValue = pickup.copy(), launcher = original.getWeaponItem();
            charge(player, true); swing(player, InteractionHand.MAIN_HAND);
            require(!held(original), "A swing without a miss request cannot seize an arrow");
            charge(player, false); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(original), "An uncharged swing cannot catch");
            LivingEntity occupiedRay = f.spawn(false, 2.6D, 0);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(original) && !ServerAirAttackMiss.isMiss(player, weapon),
                "A reported miss plus animation cannot seize an arrow through a server-pickable entity");
            occupiedRay.discard();
            // This block is behind the arrow: normal arrow line-of-sight alone is clear.
            level.setBlockAndUpdate(farWall, Blocks.STONE.defaultBlockState());
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(original) && !ServerAirAttackMiss.isMiss(player, weapon),
                "A reported miss cannot seize an otherwise visible arrow while the server crosshair hits a block");
            level.setBlockAndUpdate(farWall, oldFarWall);
            charge(player, true); level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(original), "A wall between the player and arrow must prevent capture");
            level.setBlockAndUpdate(wall, oldWall);
            charge(player, true); request(player);
            require(!held(original), "A miss request alone is not a swing");
            swing(player, InteractionHand.OFF_HAND); require(!held(original), "An off-hand swing is not a main-hand attack");
            swing(player, InteractionHand.MAIN_HAND);
            require(held(original) && original.getDeltaMovement().equals(Vec3.ZERO) && original.getOwner() == shooter,
                "A fully charged main-hand swing must hold that exact real arrow");
            original.tick();
            require(held(original) && original.getDeltaMovement().equals(Vec3.ZERO) && original.getRemainingFireTicks() == 57,
                "Held server ticks must not advance the original arrow or consume its fire timer");
            TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            original.saveWithoutId(saved);
            Vec3 persisted = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult())
                .read("Motion", Vec3.CODEC).orElseThrow();
            require(persisted.distanceToSqr(incoming) < 1.0E-8D && original.getDeltaMovement().equals(Vec3.ZERO),
                "Serialization must save the original velocity without moving the live arrow");
            Arrow restored = new Arrow(EntityType.ARROW, level);
            restored.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
            require(restored.getUUID().equals(original.getUUID()) && restored.getOwner() == shooter
                && restored.getDeltaMovement().distanceToSqr(incoming) < 1.0E-8D && !held(restored)
                && restored.pickup == AbstractArrow.Pickup.ALLOWED && ItemStack.matches(restored.getPickupItemStackOrigin(), pickupValue)
                && ItemStack.matches(restored.getWeaponItem(), launcher) && restored.getRemainingFireTicks() == 57
                && ((AbstractArrowAccessor) (Object) restored).ef$getBaseDamage() == 3.75D
                && restored.getPierceLevel() == 2 && restored.isCritArrow(),
                "A deserialized arrow keeps its identity, flight, shooter, ammunition data and native combat state");
            original.setNoPhysics(true); original.playerTouch(player); original.setNoPhysics(false);
            require(original.isAlive() && held(original), "A held arrow cannot be picked up, even after an external no-physics change");
            player.setShiftKeyDown(true); require(MeleeSilkIntercept.activate(player), "Crouch activation must cancel the hold");
            player.setShiftKeyDown(false);
            require(!held(original) && original.getOwner() == shooter && original.getDeltaMovement().distanceToSqr(incoming) < 1.0E-8D
                && original.getPickupItemStackOrigin() == pickup && ItemStack.matches(pickup, pickupValue) && original.getWeaponItem() == launcher,
                "Cancellation restores the same arrow and its original flight, not an item copy");
            player.setItemSlot(EquipmentSlot.OFFHAND, pickupValue.copyWithCount(1));
            original.setNoPhysics(true); original.playerTouch(player);
            require(original.isRemoved() && player.getOffhandItem().getCount() == 2
                && ItemStack.isSameItemSameComponents(player.getOffhandItem(), pickupValue),
                "After cancellation, native pickup returns precisely one original tipped arrow with its components");
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);

            Arrow basic = new Arrow(level, shooter, new ItemStack(Items.ARROW), null); basic.pickup = AbstractArrow.Pickup.ALLOWED;
            place(player, basic, created); charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(held(basic), "A regular unmodified vanilla arrow can also be held");
            player.setShiftKeyDown(true); require(MeleeSilkIntercept.activate(player), "A regular arrow can be released unchanged");
            player.setShiftKeyDown(false);
            require(basic.getOwner() == shooter && basic.getPickupItemStackOrigin().is(Items.ARROW)
                && basic.pickup == AbstractArrow.Pickup.ALLOWED && basic.getDeltaMovement().distanceToSqr(incoming) < 1.0E-8D,
                "A regular arrow retains the same owner, item, pickup and flight");
            basic.discard();

            // Simulate a save/unload/load of an existing ordinary arrow, never two entities
            // with the same UUID in the level. This is in-memory, not a disk/restart test.
            ItemStack otherLauncher = new ItemStack(Items.CROSSBOW);
            otherLauncher.set(FusionDataComponents.FUSED_PAIRS, new FusedEnchantmentList(List.of(
                FusedPair.clean(RangedWearSkills.POWER, 3, RangedWearSkills.UNBREAKING, 2),
                FusedPair.clean(HeavyCrushMath.DENSITY, 2, HeavyCrushMath.BREACH, 2))));
            Arrow toUnload = new Arrow(level, shooter, new ItemStack(Items.ARROW), otherLauncher);
            toUnload.pickup = AbstractArrow.Pickup.ALLOWED; place(player, toUnload, created);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(held(toUnload) && MeleeSilkIntercept.isolateLauncherEffects(toUnload), "The held original is not a new launch");
            TagValueOutput snapshot = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            toUnload.saveWithoutId(snapshot); var oldId = toUnload.getUUID();
            toUnload.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            require(level.getEntity(oldId) == null, "Remove the old UUID before loading a replacement entity");
            Arrow loaded = new Arrow(EntityType.ARROW, level);
            loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), snapshot.buildResult()));
            require(level.addFreshEntity(loaded), "The saved UUID can re-enter the level after unload"); created.add(loaded);
            require(loaded.getUUID().equals(oldId) && level.getEntity(oldId) == loaded && !held(loaded)
                && loaded.getOwner() == shooter && loaded.pickup == AbstractArrow.Pickup.ALLOWED
                && loaded.getDeltaMovement().distanceToSqr(incoming) < 1.0E-8D
                && ItemStack.matches(loaded.getWeaponItem(), otherLauncher) && !MeleeSilkIntercept.isolateLauncherEffects(loaded),
                "Loaded ordinary arrow resumes its saved real flight, owner, launcher and pickup policy");
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(held(loaded) && MeleeSilkIntercept.activate(player) && loaded.getOwner() == player
                && loaded.pickup == AbstractArrow.Pickup.ALLOWED && MeleeSilkIntercept.isolateLauncherEffects(loaded),
                "The loaded original can be reflected without changing its allowed pickup policy");
            Arrow baseline = new Arrow(level, player, new ItemStack(Items.ARROW), otherLauncher);
            var ordinarySource = level.damageSources().arrow(baseline, player);
            var reflectedSource = level.damageSources().arrow(loaded, player);
            require(RangedPrimary.damage(level, baseline.getWeaponItem(), target, ordinarySource, 4.0F) > 4.0F
                && RangedPrimary.damage(level, loaded.getWeaponItem(), target, reflectedSource, 4.0F) == 4.0F,
                "A normal shot projects its missing Power, but reflection does not claim another launcher's fusion");
            require(HeavyCrushSkill.armorEffect(level, baseline.getWeaponItem(), target, ordinarySource, 1.0F) < 1.0F
                && HeavyCrushSkill.armorEffect(level, loaded.getWeaponItem(), target, reflectedSource, 1.0F) == 1.0F,
                "Reflected ownership does not enable the foreign launcher's armor-pressure replay");
            require(HeavyCrushSkill.beginProjectile(baseline, target, ordinarySource) != null
                && HeavyCrushSkill.beginProjectile(loaded, target, reflectedSource) == null,
                "Heavy Crush likewise remains available for the original shot but not for a new owner");
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.ARROW));
            loaded.setNoPhysics(true); loaded.playerTouch(player);
            require(loaded.isRemoved() && player.getOffhandItem().getCount() == 2,
                "An allowed reflected arrow remains exactly one normally pickable arrow");
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);

            Arrow creativeOnly = new Arrow(level, shooter, new ItemStack(Items.ARROW), null);
            creativeOnly.pickup = AbstractArrow.Pickup.CREATIVE_ONLY; place(player, creativeOnly, created);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(held(creativeOnly) && MeleeSilkIntercept.activate(player) && creativeOnly.getOwner() == player
                && creativeOnly.pickup == AbstractArrow.Pickup.CREATIVE_ONLY,
                "Reflection also retains the vanilla creative-only pickup policy");
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.ARROW));
            creativeOnly.setNoPhysics(true); creativeOnly.playerTouch(player);
            require(creativeOnly.isAlive() && player.getOffhandItem().getCount() == 1,
                "A creative-only reflected arrow cannot be collected in survival");
            creativeOnly.discard(); player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);

            Arrow altered = arrow(player, shooter, created); charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(held(altered), "An externally altered arrow starts as a legitimate hold");
            Vec3 external = new Vec3(0.25D, 0.5D, 0.75D); altered.setDeltaMovement(external);
            TagValueOutput alteredSave = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            altered.saveWithoutId(alteredSave);
            require(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), alteredSave.buildResult())
                .read("Motion", Vec3.CODEC).orElseThrow().distanceToSqr(external) < 1.0E-8D,
                "The save fallback must not overwrite a third party's changed flight");
            MeleeSilkIntercept.tickServer(level.getServer());
            require(!held(altered) && altered.getDeltaMovement().distanceToSqr(external) < 1.0E-8D,
                "Cleanup must not undo a third party's changed flight"); altered.discard();

            Arrow reflected = arrow(player, shooter, created); reflected.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            ItemStack reflectedPickup = reflected.getPickupItemStackOrigin(), savedPickup = reflectedPickup.copy();
            ItemStack reflectedWeapon = reflected.getWeaponItem(); int ammoBefore = count(player, Items.TIPPED_ARROW);
            // Prepare an old flight history independently of the game tick. Its original owner
            // must remain unchanged; the guard must not erase legitimate pre-catch history.
            var oldPath = ProjectilePathTracker.recordStep(reflected.getUUID(), shooter.getUUID(), level.dimension(),
                ProjectilePathTracker.PathSourceKind.ARROW, reflectedWeapon, reflected.position(), reflected.getDeltaMovement(),
                level.getGameTime(), false);
            var oldSamples = oldPath.snapshotSamples();
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND); require(held(reflected), "Second arrow must be held");
            require(MeleeSilkIntercept.activate(player) && !held(reflected) && level.getEntity(reflected.getUUID()) == reflected
                && reflected.getOwner() == player && reflected.getDeltaMovement().x > 1.49D,
                "Aim must redirect the same arrow and attribute it to the player");
            require(reflected.pickup == AbstractArrow.Pickup.CREATIVE_ONLY && reflected.getPickupItemStackOrigin() == reflectedPickup
                && ItemStack.matches(reflectedPickup, savedPickup) && reflected.getWeaponItem() == reflectedWeapon
                && ((AbstractArrowAccessor) (Object) reflected).ef$getBaseDamage() == 3.75D
                && reflected.getPierceLevel() == 2 && reflected.isCritArrow() && reflected.getRemainingFireTicks() == 57
                && count(player, Items.TIPPED_ARROW) == ammoBefore,
                "Components, damage, critical, piercing, fire and pickup policy survive; no ammunition is created");
            require(!MeleeSilkIntercept.mayHit(reflected, player) && !MeleeSilkIntercept.mayHit(reflected, villager)
                && MeleeSilkIntercept.mayHit(reflected, target), "Reflected projectiles must exclude allies and honor the attack theme");
            villager.setPos(player.getX() + 3.5D, player.getY(), player.getZ());
            float safeHealth = villager.getHealth(), health = target.getHealth();
            for (int i = 0; i < 8 && reflected.isAlive() && target.getHealth() == health; i++) reflected.tick();
            require(target.getHealth() < health && villager.getHealth() == safeHealth,
                "The original arrow must pass a protected villager without harm and actually damage the eligible target");
            var retainedPath = ProjectilePathTracker.getPath(reflected.getUUID()).orElseThrow();
            require(retainedPath == oldPath && retainedPath.ownerId().equals(shooter.getUUID()) && retainedPath.attributionSealed()
                && retainedPath.snapshotSamples().equals(oldSamples) && ItemStack.matches(retainedPath.weaponSnapshot(), reflectedWeapon),
                "Reflection seals the prepared original-owner history without deleting it or appending a new owner's impact");
            reflected.discard();

            SpectralArrow spectral = new SpectralArrow(level, shooter, new ItemStack(Items.SPECTRAL_ARROW), null);
            TagValueOutput seed = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            spectral.saveWithoutId(seed); var spectralData = seed.buildResult(); spectralData.putInt("Duration", 73);
            spectral.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), spectralData));
            spectral.pickup = AbstractArrow.Pickup.DISALLOWED; place(player, spectral, created);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND); require(held(spectral), "A real spectral arrow can be held");
            TagValueOutput spectralSaved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            spectral.saveWithoutId(spectralSaved);
            require(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), spectralSaved.buildResult())
                .getIntOr("Duration", -1) == 73, "Holding preserves a spectral arrow's non-default duration");
            player.setItemSlot(EquipmentSlot.MAINHAND, weapon.copy()); MeleeSilkIntercept.tickServer(level.getServer());
            require(!held(spectral) && spectral.getOwner() == shooter && spectral.getDeltaMovement().x < 0
                && spectral.pickup == AbstractArrow.Pickup.DISALLOWED, "Replacing the weapon releases the original, non-pickable arrow");
            player.setItemSlot(EquipmentSlot.MAINHAND, weapon);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(held(spectral) && MeleeSilkIntercept.activate(player) && spectral.getOwner() == player
                && spectral.pickup == AbstractArrow.Pickup.DISALLOWED, "A reflected spectral arrow keeps its disallowed pickup rule");
            spectral.setNoPhysics(true); spectral.playerTouch(player); spectral.setNoPhysics(false);
            require(spectral.isAlive(), "A disallowed arrow cannot become ammunition after reflection");
            target.setPos(player.getX() + 5, player.getY() + (MeleeAttackThemes.BANE.equals(attack) ? 0.9D : 0), player.getZ());
            target.invulnerableTime = 0; target.removeEffect(MobEffects.GLOWING); health = target.getHealth();
            for (int i = 0; i < 8 && spectral.isAlive() && target.getHealth() == health; i++) spectral.tick();
            MobEffectInstance glow = target.getEffect(MobEffects.GLOWING);
            require(target.getHealth() < health && glow != null && glow.getDuration() == 73,
                "The reflected original spectral arrow applies its original glowing duration on impact");
            spectral.discard();
            villager.setPos(player.getX() + 5, player.getY(), player.getZ() + 3);
            target.setPos(player.getX() + 5, player.getY(), player.getZ() - 3);

            ItemStack spear = f.equip(Items.DIAMOND_SPEAR, pair); Arrow spearArrow = arrow(player, shooter, created);
            var behavior = spear.get(DataComponents.PIERCING_WEAPON); require(behavior != null, "The real spear must have its native attack");
            target.setPos(player.getX() + 2.6D, player.getY() + (MeleeAttackThemes.BANE.equals(attack) ? 0.9D : 0), player.getZ());
            target.invulnerableTime = 0; health = target.getHealth();
            charge(player, true); request(player); behavior.attack(player, EquipmentSlot.MAINHAND);
            require(target.getHealth() < health && !held(spearArrow),
                "A server spear collision is not an air swing, even when the client requested one");
            target.setPos(player.getX() + 5, player.getY(), player.getZ() - 3); target.setDeltaMovement(Vec3.ZERO);
            charge(player, true); request(player); behavior.attack(player, EquipmentSlot.MAINHAND);
            require(held(spearArrow), "The native charged spear miss, not an ordinary swing, can catch an arrow");
            MeleeSilkIntercept.unloaded(spearArrow);
            require(!held(spearArrow) && spearArrow.getOwner() == shooter && spearArrow.getDeltaMovement().x < 0,
                "Unload cleanup must restore the original projectile flight");
        } finally {
            MeleeSilkIntercept.clearPlayer(player.getUUID()); player.setShiftKeyDown(sneaking); player.setYHeadRot(headYaw);
            level.setBlockAndUpdate(wall, oldWall); level.setBlockAndUpdate(farWall, oldFarWall);
            for (AbstractArrow projectile : created) projectile.discard();
            for (var owner : syntheticPathOwners) ProjectilePathTracker.onPlayerDisconnect(owner);
        }
    }
    /** Independent fixture: a previous interception failure must not hide this result. */
    static void exerciseCoexistence(ServerPlayer player, BlockPos origin) throws Exception {
        List<AbstractArrow> created = new ArrayList<>(); boolean sneaking = player.isShiftKeyDown(); float headYaw = player.getYHeadRot();
        try (SharedMeleeFixture f = new SharedMeleeFixture(player, origin)) {
            LivingEntity shooter = f.spawn(false, 10, 2);
            soulBladeCoexistence(f, shooter, created);
        } finally {
            MeleeSilkIntercept.clearPlayer(player.getUUID()); SoulBladeSkills.onDisconnect(player.getUUID());
            player.setShiftKeyDown(sneaking); player.setYHeadRot(headYaw);
            for (AbstractArrow projectile : created) projectile.discard();
        }
    }
    /** Deliberately constructed two-pair gear covers old/command items, not station compatibility. */
    private static void soulBladeCoexistence(SharedMeleeFixture f, LivingEntity shooter, List<AbstractArrow> created) throws Exception {
        ServerPlayer player = f.player; MeleeSilkIntercept.clearPlayer(player.getUUID()); SoulBladeSkills.onDisconnect(player.getUUID());
        try {
            FusedPair soul = FusedPair.clean(MeleeAttackThemes.SMITE, 4, MeleeAttackThemes.SHARP, 4);
            FusedPair intercept = FusedPair.clean(MeleeAttackThemes.BANE, 4, MeleeSilkSealSkills.SILK, 1);
            ItemStack gear = f.equip(Items.DIAMOND_SWORD, soul);
            FusionStationOperations.applyFusedPairToGear(gear, intercept, f.level.registryAccess());
            player.setYRot(-90); player.setYHeadRot(-90); player.setXRot(0); player.setShiftKeyDown(false);
            LivingEntity first = f.spawn(false, 2, 3); first.setHealth(1); charge(player, true); player.attack(first);
            require(!first.isAlive() && soulCharges() == 1, "A real undead kill earns the original Soul Blade charge");
            LivingEntity victim = f.spawn(false, 5, 0); float health = victim.getHealth();
            Arrow incoming = arrow(player, shooter, created);
            LivingEntity occupiedRay = f.spawn(false, 2.6D, 0);
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(!held(incoming) && soulCharges() == 1 && victim.getHealth() == health,
                "A client-reported miss on a server-occupied ray neither catches nor spends the earned soul");
            occupiedRay.discard();
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(held(incoming) && soulCharges() == 1 && victim.getHealth() == health,
                "A correlated catch must not also consume or fire the Soul Blade");
            player.setShiftKeyDown(true); require(MeleeSilkIntercept.activate(player), "Cancel the exact caught arrow");
            player.setShiftKeyDown(false); incoming.discard();
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(soulCharges() == 0 && victim.getHealth() < health,
                "A correlated miss without an arrow falls back to the previously earned Soul Blade once");

            LivingEntity second = f.spawn(false, 2, 3); second.setHealth(1); charge(player, true); player.attack(second);
            require(!second.isAlive() && soulCharges() == 1, "A second real undead kill earns a fresh charge");
            charge(player, true); request(player);
            require(!MeleeSilkIntercept.requestAirAttack(player), "Overlapping requests are ambiguous");
            swing(player, InteractionHand.MAIN_HAND);
            require(soulCharges() == 1, "An ambiguous duplicate report must not spend the charge");
            charge(player, true); request(player); player.resetAttackStrengthTicker(); charge(player, true); swing(player, InteractionHand.MAIN_HAND);
            require(soulCharges() == 1, "An intervening full server charge reset cancels a stale miss");
            charge(player, true); request(player); player.resetOnlyAttackStrengthTicker(); charge(player, true); swing(player, InteractionHand.MAIN_HAND);
            require(soulCharges() == 1, "An intervening attack-only server reset also cancels a stale miss");
            charge(player, true); request(player); gear.set(DataComponents.CUSTOM_NAME, Component.literal("changed during request"));
            swing(player, InteractionHand.MAIN_HAND); gear.remove(DataComponents.CUSTOM_NAME);
            require(soulCharges() == 1, "An in-place component change invalidates the exact item snapshot");
            health = victim.getHealth(); victim.invulnerableTime = 0;
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(soulCharges() == 0 && victim.getHealth() < health, "A fresh valid miss may still release the same earned charge");

            ItemStack spear = f.equip(Items.DIAMOND_SPEAR, soul);
            FusionStationOperations.applyFusedPairToGear(spear, intercept, f.level.registryAccess());
            LivingEntity third = f.spawn(false, 2, 3); third.setHealth(1); charge(player, true); player.attack(third);
            require(!third.isAlive() && soulCharges() == 1, "A fresh charge belongs to the exact spear instance");
            var behavior = spear.get(DataComponents.PIERCING_WEAPON); require(behavior != null, "The spear has its real attack component");
            Villager blocker = f.spawn(new Villager(EntityType.VILLAGER, f.level), 3, 0);
            charge(player, true); request(player); behavior.attack(player, EquipmentSlot.MAINHAND);
            require(soulCharges() == 1, "A server spear collision cannot consume the unrelated air-attack charge");
            blocker.setPos(player.getX() + 5, player.getY(), player.getZ() + 3);
            victim.setPos(player.getX() + 7.5D, player.getY(), player.getZ());
            health = victim.getHealth(); victim.invulnerableTime = 0; player.setXRot(0);
            charge(player, true); request(player); behavior.attack(player, EquipmentSlot.MAINHAND);
            require(soulCharges() == 0 && victim.getHealth() < health,
                "An unambiguous native spear miss can fall back after exactly its own charge reset");

            f.equip(Items.DIAMOND_SWORD, soul);
            LivingEntity fourth = f.spawn(false, 2, 3); fourth.setHealth(1); charge(player, true); player.attack(fourth);
            require(!fourth.isAlive() && soulCharges() == 1, "Soul Blade also works on an item without the interception pair");
            health = victim.getHealth(); victim.invulnerableTime = 0;
            charge(player, true); request(player); swing(player, InteractionHand.MAIN_HAND);
            require(soulCharges() == 0 && victim.getHealth() < health, "A standalone Soul Blade miss uses the same correlated path");
        } finally { SoulBladeSkills.onDisconnect(player.getUUID()); }
    }
    private static int soulCharges() throws Exception {
        var field = SoulBladeSkills.class.getDeclaredField("CHARGES"); field.setAccessible(true);
        return ((java.util.Collection<?>) field.get(null)).size();
    }
    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i); if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }
}
