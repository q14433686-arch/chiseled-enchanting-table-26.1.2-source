import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def source(path):
    return (ROOT / path).read_text(encoding="utf-8")


class LightningFireScopeTest(unittest.TestCase):
    def test_selected_generic_marks_before_registration_and_leaves_other_bolts_alone(self):
        generic = source("src/main/java/enchantment_fusion/mechanics/signatures/ElementalSpearMaceSignatures.java")
        self.assertIn('"clear_sky_thunder".equals(sigId) && NoFireLightning.isSelected(pair)', generic)
        self.assertIn('else AberrantRegistry.spawnLightning(level, target.position())', generic)
        registry = source("src/main/java/enchantment_fusion/mechanics/AberrantRegistry.java")
        start = registry.index("private static void spawnLightning(ServerLevel level, Vec3 pos, boolean noBlockFire)")
        section = registry[start:registry.index("    private static void grantEffect", start)]
        self.assertLess(section.index("NoFireLightning.mark(bolt)"), section.index("level.addFreshEntity(bolt)"))

    def test_native_bolt_is_scoped_and_flagged_before_entity_load(self):
        effect = source("src/main/java/enchantment_fusion/mixin/EnchantmentFrostEffectsMixin.java")
        self.assertIn("NoFireLightning.beginPost", effect)
        self.assertIn("NoFireLightning.beginBlock", effect)
        self.assertEqual(effect.count("NoFireLightning.end(noFire)"), 2)
        summon = source("src/main/java/enchantment_fusion/mixin/SummonEntityLightningGrapnelMixin.java")
        self.assertLess(summon.index("NoFireLightning.beginSummon"), summon.index("original.call("))
        self.assertIn("finally { NoFireLightning.endSummon(summon); }", summon)
        level = source("src/main/java/enchantment_fusion/mixin/ServerLevelHarvestCaptureMixin.java")
        self.assertIn('@Inject(method = "addFreshEntity", at = @At("HEAD"))', level)
        self.assertIn("NoFireLightning.beforeAdd", level)
        bolt = source("src/main/java/enchantment_fusion/mixin/LightningNoFireMixin.java")
        self.assertIn('method = "spawnFire"', bolt)
        self.assertIn("if (ef$noBlockFire) ci.cancel()", bolt)


if __name__ == "__main__":
    unittest.main()
