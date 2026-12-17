"""Source-contract checks only; actual Fabric negotiation requires a game test."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]


class MatrixWireCompatibilityTest(unittest.TestCase):
    def test_versioned_channel_is_preferred_with_v3_fallback(self):
        common = (ROOT / "src/main/java/enchantment_fusion/menu/FusionNetworking.java").read_text(encoding="utf-8")
        client = (ROOT / "src/client/java/enchantment_fusion/EnchantmentFusionClient.java").read_text(encoding="utf-8")
        self.assertIn("LEGACY_MATRIX_SYNC_PROTOCOL_VERSION = 3", common)
        self.assertIn('EnchantmentFusion.id("matrix_sync_v4")', common)
        self.assertIn("writeVersion(buf, payload.snapshot(), LEGACY_MATRIX_SYNC_PROTOCOL_VERSION)", common)
        self.assertIn("MatrixSyncPayload.writeVersion(buf, payload.snapshot(), 4)", common)
        self.assertIn("if (version >= 4) buf.writeVarInt(eco.bindingReleaseXp())", common)
        self.assertIn("register(MatrixSyncV4Payload.TYPE, MatrixSyncV4Payload.STREAM_CODEC)", common)
        self.assertIn("registerGlobalReceiver(MatrixSyncPayload.TYPE", client)
        self.assertIn("registerGlobalReceiver(MatrixSyncV4Payload.TYPE", client)
        send = common[common.index("public static void sendMatrixSync(ServerPlayer player, FusionMatrixRegistry.Snapshot"):
                      common.index("public static void applyClientMatrixSync")]
        self.assertLess(send.index("canSend(player, MatrixSyncV4Payload.TYPE)"),
                        send.index("canSend(player, MatrixSyncPayload.TYPE)"))
        self.assertIn("else if", send)
        self.assertIn("new MatrixSyncV4Payload(snapshot)", send)
        self.assertIn("new MatrixSyncPayload(snapshot)", send)


if __name__ == "__main__":
    unittest.main()
