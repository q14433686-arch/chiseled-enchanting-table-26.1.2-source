package enchantment_fusion.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Send the currently selected slot before a modded air-attack request, like native attacks. */
@Mixin(MultiPlayerGameMode.class)
public interface ClientGameModeAccessor {
    @Invoker("ensureHasSentCarriedItem")
    void ef$ensureHasSentCarriedItem();
}
