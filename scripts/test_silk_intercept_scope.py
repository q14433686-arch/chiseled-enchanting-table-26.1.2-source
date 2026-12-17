"""Source-contract checks; not Minecraft execution or proof of networking/Mixin order."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]


def source(path):
    return (ROOT / path).read_text(encoding="utf-8")


class SilkInterceptScopeTest(unittest.TestCase):
    def test_request_is_bound_to_an_actual_main_hand_swing_or_native_spear_attack(self):
        skill = source("src/main/java/enchantment_fusion/mechanics/signatures/MeleeSilkIntercept.java")
        for fragment in ("REQUEST_TICKS = 2L", "request.owner() == owner", "owner.getMainHandItem() == request.weapon()",
                         "ItemStack.matches(request.weapon(), request.weaponValue())",
                         "request.pair().equals(selected(request.weapon()))", "fullSwing(owner, request.weapon())",
                         "pending.weapon().get(DataComponents.PIERCING_WEAPON) == behavior",
                         "if (!completed || swing.collision || swing.ambiguous || swing.request == null",
                         "!swing.reset.isUnambiguous()"):
            self.assertIn(fragment, skill)
        request = skill[skill.index("public static boolean requestAirAttack"):skill.index("public static void onSwing")]
        self.assertNotIn("catchArrow(", request)
        self.assertNotIn("resolveAirAttack(", request)
        self.assertIn("REQUESTS.size() >= LIMIT) return false", request)
        self.assertIn("previous != null && validRequest(owner, previous)) return false", request)
        tick = skill[skill.index("public static void tickServer"):skill.index("public static void unloaded")]
        self.assertNotIn("resolveAirAttack(", tick)
        self.assertIn("!validRequest(entry.getValue().owner(), entry.getValue())", tick)
        self.assertIn("MeleeSilkIntercept.onSwing(player, packet.getHand())",
                      source("src/main/java/enchantment_fusion/mixin/ServerSwingWindCoreMixin.java"))
        spear = source("src/main/java/enchantment_fusion/mixin/PiercingWeaponGrapnelMixin.java")
        self.assertIn("MeleeSilkIntercept.beginSpear", spear)
        self.assertIn("MeleeSilkIntercept.endSpear(silk, completed)", spear)
        self.assertIn("MeleeSilkIntercept.beginSpearReset(attacker)", spear)
        self.assertIn("MeleeSilkIntercept.endSpearReset(reset, attacker, completed)", spear)
        self.assertIn("previous.ambiguous = true", skill)
        player = source("src/main/java/enchantment_fusion/mixin/PlayerAmberAttackMixin.java")
        self.assertIn("MeleeSilkIntercept.spearCollision(player, slot)", player)
        self.assertIn('method = "resetAttackStrengthTicker"', player)
        self.assertIn('method = "resetOnlyAttackStrengthTicker"', player)
        network = source("src/main/java/enchantment_fusion/menu/FusionSkillNetworking.java")
        self.assertNotIn("SoulBladeSkills.onAirAttack", network)
        self.assertIn("MeleeSilkIntercept.invalidatePendingAttack(player)", network)
        blade = source("src/main/java/enchantment_fusion/mechanics/signatures/SoulBladeSkills.java")
        self.assertIn("findCharge(owner, air.gear) != air.charge", blade)
        self.assertIn("air.charge.stacks != air.stacks", blade)
        client = source("src/client/java/enchantment_fusion/mixin/ClientSoulBladeInputMixin.java")
        self.assertIn("MultiPlayerGameMode;piercingAttack", client)
        self.assertIn("client.hitResult.getType() != HitResult.Type.MISS", client)
        self.assertEqual(2, client.count("SoulBladeSkills.applies(pair, stack, SoulBladeSkills.BLADE)"))
        self.assertEqual(2, client.count("ef$ensureHasSentCarriedItem()"))
        self.assertIn('@Invoker("ensureHasSentCarriedItem")',
                      source("src/client/java/enchantment_fusion/mixin/ClientGameModeAccessor.java"))

    def test_server_miss_and_reentrancy_fences_precede_resource_commit(self):
        ray = source("src/main/java/enchantment_fusion/mechanics/signatures/ServerAirAttackMiss.java")
        for fragment in ("player.getEyePosition()", "player.getViewVector(1.0F)", "player.getHeadLookAngle()",
                         "player.level().hasChunksAt(", "ClipContext.Block.OUTLINE", "EntitySelector.CAN_BE_PICKED",
                         "ProjectileUtil.getEntityHitResult", "custom.effectiveMaxRange(player)",
                         "clearCustomRay(player, from, view", "clearCustomRay(player, from, head",
                         "MAX_REACH = 64.0D", "Double.isFinite"):
            self.assertIn(fragment, ray)
        skill = source("src/main/java/enchantment_fusion/mechanics/signatures/MeleeSilkIntercept.java")
        normal = skill[skill.index("public static void onSwing"):skill.index("public static SpearSwing beginSpear")]
        start = skill[skill.index("public static SpearSwing beginSpear"):skill.index("public static void invalidatePendingAttack")]
        end = skill[skill.index("public static void endSpear"):skill.index("private static boolean catchArrow")]
        catch = skill[skill.index("private static boolean catchArrow"):skill.index("private static boolean sameContents")]
        for section in (normal, start, end, catch):
            self.assertIn("ServerAirAttackMiss.isMiss", section)
        self.assertIn("finally { NORMAL.remove(); }", normal)
        self.assertIn("finally { restoreSpearScope(swing); }", end)
        self.assertLess(catch.index("actionStillValid(owner, request)"), catch.index("HOLDS.put("))
        self.assertLess(catch.rindex("actionStillValid(owner, request)"), catch.index("HOLDS.put("))
        probe = source("src/clientSmoke/java/enchantment_fusion/smoke/MeleeSilkInterceptProbe.java")
        self.assertIn("server-pickable entity", probe)
        self.assertIn("server crosshair hits a block", probe)
        self.assertIn("neither catches nor spends the earned soul", probe)

    def test_identity_persistence_and_guard_are_scoped_to_real_arrows(self):
        skill = source("src/main/java/enchantment_fusion/mechanics/signatures/MeleeSilkIntercept.java")
        for fragment in ("new IdentityHashMap<>()", "arrow.getClass() == Arrow.class", "arrow.getClass() == SpectralArrow.class",
                         "!PhantomVolley.isGhost(arrow)", "arrow.getOwner() == held.shooter", "sameContents(held)",
                         "VirtualCombatSight.clear", "GrapnelPositionTargets.allowedOrigin", "arrow.pickup == held.pickupRule",
                         "held.arrow.deflect(directed, owner", "MeleeAttackThemes.eligible(owner, living, primary)",
                         "MeleeSilkInterceptMath.restrictivePickup(held.pickupRule, held.arrow.pickup)",
                         "velocityForSave(Entity entity, Vec3 original)", "HOLDS.remove(held.owner, held)"):
            self.assertIn(fragment, skill)
        self.assertNotIn("new Arrow(", skill)
        self.assertNotIn("new SpectralArrow(", skill)
        self.assertNotIn("addFreshEntity(", skill)
        self.assertNotIn("setBlock", skill)
        arrow = source("src/main/java/enchantment_fusion/mixin/PhantomArrowMixin.java")
        self.assertIn("SynchedEntityData.defineId(AbstractArrow.class, EntityDataSerializers.BOOLEAN)", arrow)
        self.assertIn("MeleeSilkIntercept.freeze(arrow)", arrow)
        self.assertIn("MeleeSilkIntercept.blocksPickup(arrow)", arrow)
        self.assertIn("MeleeSilkIntercept.mayHit(arrow, target)", arrow)
        persistence = source("src/main/java/enchantment_fusion/mixin/EntityAmberPersistenceMixin.java")
        self.assertIn("MeleeSilkIntercept.velocityForSave(entity, original.call(entity))", persistence)

    def test_foreign_launcher_is_not_attributed_to_the_reflector(self):
        skill = source("src/main/java/enchantment_fusion/mechanics/signatures/MeleeSilkIntercept.java")
        self.assertIn("ARROWS.containsKey(arrow) || hasReflectionTag(arrow)", skill)
        impact = source("src/main/java/enchantment_fusion/mixin/ProjectileImpactFusionMixin.java")
        impact_handler = impact[impact.index("private void ef$afterOnHit"):]
        self.assertLess(impact_handler.index("MeleeSilkIntercept.isolateLauncherEffects(self)"),
                        impact_handler.index("ConfirmedArrow.impact(arrow, hitResult)"))
        owner_handler = impact[impact.index("private void ef$captureLaunchWeaponOnOwnerBind"):impact.index('    @Inject(method = "shoot')]
        launch_handler = impact[impact.index("private void ef$afterProjectileShot"):impact.index('    @Inject(method = "applyOnProjectileSpawned')]
        self.assertIn("MeleeSilkIntercept.isolateLauncherEffects(self)", owner_handler)
        self.assertIn("MeleeSilkIntercept.isolateLauncherEffects(self)", launch_handler)
        self.assertIn("!MeleeSilkIntercept.isolateLauncherEffects(p)",
                      source("src/main/java/enchantment_fusion/mechanics/MatrixRuntimeHooks.java"))
        ranged = source("src/main/java/enchantment_fusion/mechanics/signatures/RangedPrimary.java")
        self.assertIn("!MeleeSilkIntercept.isolateLauncherEffects(arrow)", ranged)
        self.assertIn("MeleeSilkIntercept.isolateLauncherEffects(source.getDirectEntity())", ranged)
        self.assertIn("MeleeSilkIntercept.isolateLauncherEffects(direct)",
                      source("src/main/java/enchantment_fusion/mechanics/signatures/HeavyCrushSkill.java"))

    def test_path_history_is_sealed_on_observed_owner_change_not_deleted(self):
        tracker = source("src/main/java/enchantment_fusion/mechanics/ProjectilePathTracker.java")
        for fragment in ("boolean attributionSealed", "ownerId.equals(owner)", "attributionSealed = true",
                         "if (attributionSealed) return", "recordAttributedStep(",
                         "observeProjectileOwner(", "permitsProjectileAttribution("):
            self.assertIn(fragment, tracker)
        impact = source("src/main/java/enchantment_fusion/mixin/ProjectileImpactFusionMixin.java")
        self.assertIn('setOwner(Lnet/minecraft/world/entity/EntityReference;)V', impact)
        self.assertIn("owner == null ? null : owner.getUUID()", impact)
        self.assertIn("ProjectilePathTracker.observeProjectileOwner", impact)
        self.assertIn("ProjectilePathTracker.recordAttributedStep(", impact)
        self.assertIn("if (cachedPath == null) return", impact)
        runtime = source("src/main/java/enchantment_fusion/mechanics/MatrixRuntimeHooks.java")
        self.assertIn("if (path != null && CrossDomainTransmutations.hasAnyTransmutedEnchants(weapon))", runtime)
        probe = source("src/clientSmoke/java/enchantment_fusion/smoke/MeleeSilkInterceptProbe.java")
        self.assertIn("retainedPath.attributionSealed()", probe)

    def test_matrix_trajectory_uses_event_flight_not_owner_latest(self):
        tracker = source("src/main/java/enchantment_fusion/mechanics/ProjectilePathTracker.java")
        lookup = tracker[tracker.index("public static Optional<CachedFlightPath> pathForEvent"):
                         tracker.index("public static Optional<CachedFlightPath> findLatestPathForOwner")]
        for fragment in ("pathId == null", "PATH_CACHE.get(pathId)", "path.attributionSealed()",
                         "path.ownerId().equals(ownerId)", "path.dimension().equals(dimension)",
                         "gameTime >= path.expireGameTime()"):
            self.assertIn(fragment, lookup)
        self.assertNotIn("permitsAttribution(", lookup)
        executor = source("src/main/java/enchantment_fusion/mechanics/MatrixEffectExecutor.java")
        self.assertIn("ProjectilePathTracker.pathForEvent(trajectoryPathId", executor)
        self.assertNotIn("findLatestPathForOwner(", executor)
        impact = source("src/main/java/enchantment_fusion/mixin/ProjectileImpactFusionMixin.java")
        on_hit = impact[impact.index("private void ef$afterOnHit"):impact.index("private static void applyProjectilePathSignatures")]
        self.assertIn("true, prevInv, self.getUUID()", on_hit)
        self.assertIn("false, 0, self.getUUID()", on_hit)
        blade = source("src/main/java/enchantment_fusion/mechanics/FlyingBladeManager.java")
        self.assertEqual(2, blade.count("false, 0, f.flightId"))

    def test_lifecycle_priority_and_probe_wiring(self):
        skill = source("src/main/java/enchantment_fusion/mechanics/signatures/MeleeSilkIntercept.java")
        self.assertIn("SignatureCatalog.resolve(pair).isEmpty()", skill)
        runtime = source("src/main/java/enchantment_fusion/mechanics/MatrixRuntimeHooks.java")
        for fragment in ("MeleeSilkIntercept.clearServer()", "MeleeSilkIntercept.clearPlayer(pid)",
                         "MeleeSilkIntercept.clearPlayer(deadPlayer.getUUID())", "MeleeSilkIntercept.unloaded(arrow)",
                         "MeleeSilkIntercept.tickServer(server)"):
            self.assertIn(fragment, runtime)
        self.assertIn("MeleeSilkIntercept.applies(pair, hostStack)",
                      source("src/main/java/enchantment_fusion/mechanics/MatrixEffectExecutor.java"))
        probe = source("src/clientSmoke/java/enchantment_fusion/smoke/MeleeSilkInterceptProbe.java")
        for fragment in ("new ServerboundSwingPacket(hand)", "behavior.attack(player, EquipmentSlot.MAINHAND)",
                         "original.saveWithoutId(saved)", "AbstractArrow.Pickup.CREATIVE_ONLY", "MeleeSilkIntercept.mayHit"):
            self.assertIn(fragment, probe)


if __name__ == "__main__":
    unittest.main()
