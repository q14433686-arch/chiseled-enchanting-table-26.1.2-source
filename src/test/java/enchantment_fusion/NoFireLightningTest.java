package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;
import enchantment_fusion.mechanics.signatures.NoFireLightning;
import enchantment_fusion.mechanics.signatures.SignatureCatalog;
import enchantment_fusion.model.FusedPair;
import org.junit.jupiter.api.Test;

class NoFireLightningTest {
    @Test void fireGuardOnlySelectsTheExplicitOrderedSignature() {
        SignatureCatalog.reloadFromJson(null);
        assertTrue(NoFireLightning.isSelected(FusedPair.clean("minecraft:channeling", 1, "minecraft:riptide", 3)));
        assertFalse(NoFireLightning.isSelected(FusedPair.clean("minecraft:riptide", 3, "minecraft:channeling", 1)));
        assertFalse(NoFireLightning.isSelected(FusedPair.clean("minecraft:channeling", 1, "minecraft:lure", 2)));
        assertFalse(NoFireLightning.isSelected(FusedPair.clean("minecraft:sharpness", 5, "minecraft:channeling", 1)));
        assertFalse(NoFireLightning.isSelected(null));
    }
}
