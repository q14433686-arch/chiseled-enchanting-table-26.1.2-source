"""Source contracts for signature configuration ranges; not gameplay execution."""
from collections import defaultdict
import json
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java"
DATA = ROOT / "src/main/resources/data/enchantment_fusion/enchantment_fusion/signatures.json"
BOUNDS = JAVA / "enchantment_fusion/config/SignatureConfigBounds.java"


def bundled_numbers():
    signatures = json.loads(DATA.read_text(encoding="utf-8"))["signatures"]
    return {(signature, key): value for signature, definition in signatures.items()
            for key, value in definition.items() if type(value) in (int, float)}


def declared_bounds():
    text = BOUNDS.read_text(encoding="utf-8")
    result = {}
    for lo, hi, entries in re.findall(r'register\(map,\s*([\d_]+),\s*([\d_]+),\s*(.*?)\);', text, re.S):
        for signature, key in re.findall(r'"([\w]+):([\w]+)"', entries):
            pair = signature, key
            if pair in result:
                raise AssertionError(f"duplicate bounds: {pair}")
            result[pair] = int(lo.replace("_", "")), int(hi.replace("_", ""))
    return result


def runtime_bounds():
    # The bundled callers use signatureInt directly or these small forwarding helpers.
    # This deliberately fails closed if a new calling form cannot be associated with a
    # bundled field; it is a source contract, not a Java interpreter.
    calls = re.compile(r'\b(?:FusionConfigStore\.signatureInt|param|parameter)\(\s*([^,\n()]+),'
                       r'\s*"([\w]+)"\s*,\s*([-\d_]+)\s*,\s*([-\d_]+)\s*,\s*([-\d_]+)\s*\)')
    result = defaultdict(set)
    for file in JAVA.rglob("*.java"):
        text = file.read_text(encoding="utf-8")
        assignments = dict(re.findall(r'\b([A-Z][A-Z0-9_]*)\s*=\s*("[\w:]+"|[A-Z][A-Z0-9_]*)', text))
        constants = {}
        for _ in range(3):  # account for aliases such as CONFIG = EXACT_FORWARD
            for name, value in assignments.items():
                if value.startswith('"'):
                    constants[name] = value.strip('"')
                elif value in constants:
                    constants[name] = constants[value]
        for match in calls.finditer(text):
            arg, key, _fallback, lo, hi = match.groups()
            names = re.findall(r'\b[A-Z][A-Z0-9_]*\b', arg)
            signatures = [constants[name] for name in names if name in constants]
            # These local IDs select one of two explicitly identified signature constants.
            if arg == "id" and file.name == "WindSweepSkills.java":
                signatures = [constants["EYE"], constants["CORE"]]
            elif arg == "id" and file.name == "MomentumSealSkills.java":
                signatures = [constants["FORWARD"], constants["REVERSE"]]
            for signature in signatures:
                pair = signature, key
                result[pair].add((int(lo.replace("_", "")), int(hi.replace("_", ""))))
    return result


class SignatureConfigRangesTest(unittest.TestCase):
    def test_bundled_integer_defaults_and_exact_callsite_ranges_agree(self):
        defaults = bundled_numbers()
        declared = declared_bounds()
        self.assertLessEqual(defaults.keys(), declared.keys(), "each bundled numeric field needs exact bounds")
        self.assertGreaterEqual(len(declared), 101)
        runtime = runtime_bounds()
        self.assertEqual(declared.keys(), runtime.keys(), "a call-site could not be matched to its signature")
        for pair, (lower, upper) in declared.items():
            with self.subTest(field=pair):
                self.assertEqual(runtime[pair], {(lower, upper)}, "validation and runtime clamps diverged")
                if pair in defaults:
                    default = defaults[pair]
                    self.assertIs(type(default), int, "known signature fields are integral")
                    self.assertLessEqual(lower, default)
                    self.assertLessEqual(default, upper)


if __name__ == "__main__":
    unittest.main()
