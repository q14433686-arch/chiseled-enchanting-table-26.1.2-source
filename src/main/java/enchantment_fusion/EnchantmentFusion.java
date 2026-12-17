package enchantment_fusion;

import enchantment_fusion.compat.CetSoftBridge;
import enchantment_fusion.config.FusionConfigNetworking;
import enchantment_fusion.data.FusionDataLoader;
import enchantment_fusion.mechanics.CompendiumDiscoveryTracker;
import enchantment_fusion.mechanics.FusionWorldLoot;
import enchantment_fusion.mechanics.MatrixRuntimeHooks;
import enchantment_fusion.mechanics.transmute.ReplenishTracker;
import enchantment_fusion.mechanics.signatures.PhantomVolley;
import enchantment_fusion.mechanics.signatures.HeavyCrushProjectiles;
import enchantment_fusion.mechanics.signatures.SoulStepSkills;
import enchantment_fusion.mechanics.signatures.RangedCadenceSkills;
import enchantment_fusion.mechanics.signatures.PiercingChainSkills;
import enchantment_fusion.mechanics.signatures.FortuneBankSkills;
import enchantment_fusion.mechanics.signatures.StealthBladeSkills;
import enchantment_fusion.mechanics.signatures.WaterPressureSkills;
import enchantment_fusion.mechanics.signatures.MeleeWearSkills;
import enchantment_fusion.mechanics.signatures.RangedWearSkills;
import enchantment_fusion.mechanics.signatures.RangedWorkSkills;
import enchantment_fusion.mechanics.signatures.RangedBreathSkills;
import enchantment_fusion.mechanics.signatures.RangedTideSkills;
import enchantment_fusion.mechanics.signatures.RangedSneakSkills;
import enchantment_fusion.mechanics.signatures.RangedGuardSkills;
import enchantment_fusion.mechanics.signatures.RangedMendingSkills;
import enchantment_fusion.mechanics.signatures.RangedSilkSkills;
import enchantment_fusion.mechanics.signatures.MatrixArrowRecovery;
import enchantment_fusion.mechanics.signatures.MeleeImpulseSkills;
import enchantment_fusion.mechanics.signatures.LootingFireSeedSkills;
import enchantment_fusion.mechanics.signatures.EmberHarvestSkills;
import enchantment_fusion.mechanics.signatures.ThunderRailSkills;
import enchantment_fusion.mechanics.signatures.ThunderAnchorSkills;
import enchantment_fusion.mechanics.signatures.MeleeGuardSkills;
import enchantment_fusion.mechanics.signatures.MeleeWorkSkills;
import enchantment_fusion.mechanics.signatures.MeleeMendingSkills;
import enchantment_fusion.mechanics.signatures.MeleeFortuneSkills;
import enchantment_fusion.mechanics.signatures.MeleeSilkSealSkills;
import enchantment_fusion.mechanics.signatures.MeleeSilkIntercept;
import enchantment_fusion.mechanics.signatures.MeleeFireSkills;
import enchantment_fusion.mechanics.signatures.MeleeFrostSkills;
import enchantment_fusion.mechanics.signatures.MeleeLightningSkills;
import enchantment_fusion.mechanics.signatures.MeleeWindSkills;
import enchantment_fusion.mechanics.signatures.GrapnelSkills;
import enchantment_fusion.menu.FusionNetworking;
import enchantment_fusion.menu.FusionSkillNetworking;
import enchantment_fusion.mixin.FusionMixinConfigPlugin;
import enchantment_fusion.registry.FusionBlockEntities;
import enchantment_fusion.registry.FusionBlocks;
import enchantment_fusion.registry.FusionDataComponents;
import enchantment_fusion.registry.FusionItems;
import enchantment_fusion.registry.FusionMenus;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entrypoint for Enchantment Fusion (融合附魔).
 */
public final class EnchantmentFusion implements ModInitializer {
    public static final String MOD_ID = "enchantment_fusion";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        FusionDataComponents.init();
        ReplenishTracker.init();
        PhantomVolley.init();
        HeavyCrushProjectiles.init();
        SoulStepSkills.init();
        RangedCadenceSkills.init();
        PiercingChainSkills.init();
        FortuneBankSkills.init();
        StealthBladeSkills.init();
        WaterPressureSkills.init();
        MeleeWearSkills.init();
        RangedWearSkills.init();
        RangedWorkSkills.init();
        RangedBreathSkills.init();
        RangedTideSkills.init();
        RangedSneakSkills.init();
        RangedGuardSkills.init();
        RangedMendingSkills.init();
        RangedSilkSkills.init();
        MatrixArrowRecovery.init();
        MeleeImpulseSkills.init();
        LootingFireSeedSkills.init();
        EmberHarvestSkills.init();
        MeleeGuardSkills.init();
        MeleeWorkSkills.init();
        MeleeMendingSkills.init();
        MeleeFortuneSkills.init();
        MeleeSilkSealSkills.init();
        MeleeSilkIntercept.init();
        MeleeFireSkills.init();
        MeleeFrostSkills.init();
        MeleeLightningSkills.init();
        MeleeWindSkills.init();
        GrapnelSkills.init();
        ThunderRailSkills.init();
        ThunderAnchorSkills.init();
        FusionBlocks.init();
        FusionItems.init();
        FusionBlockEntities.init();
        FusionMenus.init();
        FusionNetworking.init();
        FusionSkillNetworking.init();
        FusionConfigNetworking.init();
        FusionDataLoader.init();
        FusionWorldLoot.init();
        CompendiumDiscoveryTracker.initServerHooks();
        MatrixRuntimeHooks.init();
        if (CetSoftBridge.isCetLoaded()) {
            int applied = FusionMixinConfigPlugin.appliedCetMixinCount();
            if (applied == 0) {
                LOGGER.warn(
                    "Sister mod Chiseled Enchanting Table detected, yet 0 CET @Pseudo bridge mixins have applied so far; check sister-mod version compatibility."
                );
            } else {
                LOGGER.info("Chiseled Enchanting Table soft-synergy bridge active ({} server/common mixins applied).", applied);
            }
        }
        LOGGER.info("Enchantment Fusion initialized (26.1.2 full 43-enchantment & Grimoire system ready).");
    }
}
