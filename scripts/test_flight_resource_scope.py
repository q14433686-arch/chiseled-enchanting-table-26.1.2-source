"""Source-contract checks for flight loot; these do not exercise the game or Mixins."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/enchantment_fusion"


class FlightResourceScopeTest(unittest.TestCase):
    def test_blade_never_scans_or_teleports_resources(self):
        code = (ROOT / "mechanics/FlyingBladeManager.java").read_text()
        for forbidden in ("getEntitiesOfClass(ItemEntity.class", "getEntitiesOfClass(ExperienceOrb.class",
                          "captureAndTowDrops", "deliverVacuumedDrops", "setNoPickUpDelay()", "carriedDrops"):
            self.assertNotIn(forbidden, code)
        self.assertIn("FlightStyle.BOOMERANG_BLADE", code)
        self.assertIn('"flying_sword_qi"', code)
        self.assertIn("FlightResourceCapture.begin(level, owner, target, source, f.flightId)", code)
        self.assertIn("if (!canAffectTarget(level, owner, target))", code)
        self.assertIn("e -> canAffectTarget(level, owner, e)", code)
        self.assertIn("!PhantomVolley.isProtected(owner, target)", code)
        self.assertIn("level.mayInteract(owner, pos)", code)
        self.assertIn("accepted = target.hurtServer(level, source, finalDamage * pierceRamp)", code)
        self.assertIn("FlightResourceCapture.finish(capture, completed, accepted)", code)

    def test_capture_is_bound_to_exact_damage_death_and_existing_loot(self):
        code = (ROOT / "mechanics/FlightResourceCapture.java").read_text()
        for fragment in ("private ItemEvidence(", "private OrbEvidence(", "victim instanceof Mob",
                         "!PhantomVolley.isProtected(owner, victim)", "source.getDirectEntity() == owner",
                         "ProjectilePathTracker.pathForEvent(flight", "frame.damageCalls != 1",
                         "frame.deathCalls != 1", "frame.victim != victim", "frame.source != source",
                         "LootContextParams.THIS_ENTITY", "LootContextParams.DAMAGE_SOURCE",
                         "LootContextParams.DIRECT_ATTACKING_ENTITY", "EntityLootProvenance.open",
                         "EntityLootProvenance.close", "ConfirmedMeleeMath.actualLoss"):
            self.assertIn(fragment, code)
        self.assertNotIn("getEntitiesOfClass(", code)
        self.assertNotIn("teleportTo(", code)

    def test_xp_is_new_unmerged_exact_award_and_never_minted_by_recall(self):
        capture = (ROOT / "mechanics/FlightResourceCapture.java").read_text()
        mixin = (ROOT / "mixin/ExperienceOrbDurabilityMixin.java").read_text()
        route = (ROOT / "mechanics/EventOrbRecall.java").read_text()
        for fragment in ("frame.loopCalls != 1", "frame.addDepth != 1", "count(orb) != 1",
                         "new OrbCandidate(orb, orb.getValue())", "orb.getValue() == candidate.value()",
                         "FlightResourceRules.boundedAward(total, frame.awardAmount)"):
            self.assertIn(fragment, capture)
        self.assertIn('target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity', mixin)
        self.assertIn("if (added && entity instanceof ExperienceOrb orb)", mixin)
        self.assertIn("FlightResourceCapture.orbAdded(level, orb)", mixin)
        for fragment in ("FlightResourceCapture.OrbEvidence evidence", "count(orb) == 1",
                         "orb.getValue() == evidence.value", "VirtualCombatSight.clear",
                         "EventDropRecallRules.continuous", "orb.setDeltaMovement(velocity)"):
            self.assertIn(fragment, route)
        for forbidden in ("getEntitiesOfClass(", "teleportTo(", "setPos(", "playerTouch(",
                          "giveExperience", "new ExperienceOrb("):
            self.assertNotIn(forbidden, route)

    def test_existing_specialized_loot_keeps_priority_and_cleanup_is_wired(self):
        mixin = (ROOT / "mixin/LivingEntityLootProvenanceMixin.java").read_text()
        self.assertLess(mixin.index("GrapnelLooting.beginLoot"), mixin.index("FlightResourceCapture.beginLoot"))
        self.assertLess(mixin.index("EmberHarvestCapture.beginLoot"), mixin.index("FlightResourceCapture.beginLoot"))
        self.assertIn("EntityLootProvenance.recordFinalOutput(captured, stack)", mixin)
        self.assertIn("FlightResourceCapture.leaveDeath(flight, completed)", mixin)
        hooks = (ROOT / "mechanics/MatrixRuntimeHooks.java").read_text()
        for fragment in ("EventOrbRecall.tickServer(server)", "EventOrbRecall.clearServer()",
                         "EventOrbRecall.clearPlayer(pid)", "EventOrbRecall.clearPlayer(deadPlayer.getUUID())",
                         "FlightResourceCapture.clear()"):
            self.assertIn(fragment, hooks)


if __name__ == "__main__":
    unittest.main()
