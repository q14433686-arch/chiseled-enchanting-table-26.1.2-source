package enchantment_fusion.gui;

import enchantment_fusion.compat.CetSoftBridge;
import enchantment_fusion.data.FusionMatrixRegistry;
import enchantment_fusion.mechanics.AberrantRegistry;
import enchantment_fusion.mechanics.CompendiumDiscoveryTracker;
import enchantment_fusion.mechanics.CrossDomainTransmutations;
import enchantment_fusion.mechanics.CrossDomainTransmutations.TransmuteVariant;
import enchantment_fusion.mechanics.SignaturePairs;
import enchantment_fusion.mechanics.SignaturePairs.SignatureEntry;
import enchantment_fusion.mechanics.VesselCapacityRules;
import enchantment_fusion.mechanics.signatures.UnderwaterMiningSkills;
import enchantment_fusion.mechanics.signatures.FrostFallSkills;
import enchantment_fusion.mechanics.signatures.FrostWakeDiveSkills;
import enchantment_fusion.mechanics.signatures.FrostFireSkills;
import enchantment_fusion.mechanics.signatures.PhantomVolley;
import enchantment_fusion.mechanics.signatures.PrecisionConstruction;
import enchantment_fusion.mechanics.signatures.DurabilityEconomy;
import enchantment_fusion.mechanics.signatures.BlastDefenseSkills;
import enchantment_fusion.mechanics.signatures.HeavyCrushSkill;
import enchantment_fusion.mechanics.signatures.SoulStepSkills;
import enchantment_fusion.mechanics.signatures.FishingTideSkills;
import enchantment_fusion.mechanics.signatures.RangedCadenceSkills;
import enchantment_fusion.mechanics.signatures.DurabilityReserveSkills;
import enchantment_fusion.mechanics.signatures.EchoPathSkills;
import enchantment_fusion.mechanics.signatures.MomentumSealSkills;
import enchantment_fusion.mechanics.signatures.PiercingChainSkills;
import enchantment_fusion.mechanics.signatures.ThermalProjectileSkills;
import enchantment_fusion.mechanics.signatures.FireTradeoffSkills;
import enchantment_fusion.mechanics.signatures.SoulThreadSkills;
import enchantment_fusion.mechanics.signatures.FireThornsSkills;
import enchantment_fusion.mechanics.signatures.FireSweepSkills;
import enchantment_fusion.mechanics.signatures.WindSweepSkills;
import enchantment_fusion.mechanics.signatures.SoulBladeSkills;
import enchantment_fusion.mechanics.signatures.SegmentThreadSkills;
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
import enchantment_fusion.mechanics.signatures.MeleeImpulseSkills;
import enchantment_fusion.mechanics.signatures.MeleeDisarmSkills;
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
import enchantment_fusion.mechanics.signatures.GrapnelDefense;
import enchantment_fusion.mechanics.signatures.GrapnelDurability;
import enchantment_fusion.mechanics.signatures.GrapnelImpact;
import enchantment_fusion.mechanics.signatures.GrapnelLunge;
import enchantment_fusion.mechanics.signatures.GrapnelRiptide;
import enchantment_fusion.mechanics.signatures.GrapnelLoyalty;
import enchantment_fusion.mechanics.signatures.GrapnelFrost;
import enchantment_fusion.mechanics.signatures.GrapnelLooting;
import enchantment_fusion.mechanics.signatures.GrapnelChanneling;
import enchantment_fusion.mechanics.signatures.GrapnelWind;
import enchantment_fusion.mechanics.signatures.GrapnelThorns;
import enchantment_fusion.mechanics.signatures.GrapnelAttribute;
import enchantment_fusion.mechanics.signatures.SealedOreSkills;
import enchantment_fusion.mechanics.signatures.FortuneBankSkills;
import enchantment_fusion.mechanics.signatures.RetainedVolleyHosts;
import enchantment_fusion.mechanics.signatures.AmberSealSkill;
import enchantment_fusion.mechanics.signatures.GlazedStrikeEffect;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.model.HostForm;
import enchantment_fusion.model.RetainedEnchant;
import enchantment_fusion.registry.FusionDataComponents;
import enchantment_fusion.registry.FusionItems;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Renders Enchantment Fusion tooltips:
 * <ul>
 *   <li>Renders Cross-Domain Transmutations stored in {@link FusionDataComponents#TRANSMUTED_ENCHANTS}
 *       (API-01: never polluting vanilla slot-based {@code DataComponents.ENCHANTMENTS}) as well as
 *       legacy cross-domain items, expanding origin + mechanics on {@code [Shift]}.</li>
 *   <li>Renders Vessel Slot badges ({@code ◇/◈/◉}), Signature Resonance titles, and Aberrant Fusion warnings.</li>
 * </ul>
 */
public final class FusionTooltipRenderer {
    private FusionTooltipRenderer() {}

    private static String grapnelTooltip(FusedPair pair) {
        if (GrapnelWind.isPair(pair)) return "tooltip.enchantment_fusion.wind_grapnel";
        if (GrapnelThorns.isPair(pair)) return "tooltip.enchantment_fusion.thorns_grapnel";
        if (GrapnelAttribute.SWIFT.equals(pair.primaryId())) return "tooltip.enchantment_fusion.swift_grapnel";
        if (GrapnelAttribute.DEPTH.equals(pair.primaryId())) return "tooltip.enchantment_fusion.depth_grapnel";
        if (GrapnelAttribute.SOUL.equals(pair.primaryId())) return "tooltip.enchantment_fusion.soul_grapnel";
        if (GrapnelAttribute.AQUA.equals(pair.primaryId())) return "tooltip.enchantment_fusion.aqua_grapnel";
        if (GrapnelAttribute.RESPIRATION.equals(pair.primaryId())) return "tooltip.enchantment_fusion.breath_grapnel";
        if (GrapnelAttribute.SWEEP.equals(pair.primaryId())) return "tooltip.enchantment_fusion.sweep_grapnel";
        if (GrapnelDurability.MENDING.equals(pair.primaryId())) return "tooltip.enchantment_fusion.mending_grapnel";
        if (GrapnelDurability.UNBREAKING.equals(pair.primaryId())) return "tooltip.enchantment_fusion.unbreaking_grapnel";
        if (GrapnelImpact.KNOCKBACK.equals(pair.primaryId())) return "tooltip.enchantment_fusion.knockback_grapnel";
        if (GrapnelImpact.BREACH.equals(pair.primaryId())) return "tooltip.enchantment_fusion.breach_grapnel";
        if (GrapnelImpact.DENSITY.equals(pair.primaryId())) return "tooltip.enchantment_fusion.density_grapnel";
        if (GrapnelImpact.IMPALING.equals(pair.primaryId())) return "tooltip.enchantment_fusion.impaling_grapnel";
        if (GrapnelLunge.isPair(pair)) return "tooltip.enchantment_fusion.lunge_grapnel";
        if (GrapnelRiptide.isPair(pair)) return "tooltip.enchantment_fusion.riptide_grapnel";
        if (GrapnelLoyalty.isPair(pair)) return "tooltip.enchantment_fusion.loyalty_grapnel";
        if (GrapnelFrost.isPair(pair)) return "tooltip.enchantment_fusion.frost_grapnel";
        if (GrapnelChanneling.isPair(pair)) return "tooltip.enchantment_fusion.channeling_grapnel";
        if (GrapnelLooting.isPair(pair)) return "tooltip.enchantment_fusion.looting_grapnel";
        if (GrapnelDefense.FEATHER.equals(pair.primaryId())) return "tooltip.enchantment_fusion.feather_grapnel";
        if (GrapnelDefense.isPair(pair)) return "tooltip.enchantment_fusion.defense_grapnel";
        if (GrapnelSkills.miningFirst(pair)) return "tooltip.enchantment_fusion.mining_grapnel";
        if (GrapnelSkills.POWER.equals(pair.primaryId())) return "tooltip.enchantment_fusion.power_grapnel";
        if (GrapnelSkills.FLAME.equals(pair.primaryId())) return "tooltip.enchantment_fusion.flame_grapnel";
        if (GrapnelSkills.PUNCH.equals(pair.primaryId())) return "tooltip.enchantment_fusion.punch_grapnel";
        if (GrapnelSkills.MULTISHOT.equals(pair.primaryId())) return "tooltip.enchantment_fusion.multishot_grapnel";
        if (GrapnelSkills.INFINITY.equals(pair.primaryId())) return "tooltip.enchantment_fusion.infinity_grapnel";
        if (GrapnelSkills.PIERCING.equals(pair.primaryId())) return "tooltip.enchantment_fusion.piercing_grapnel";
        if (GrapnelSkills.QUICK.equals(pair.primaryId())) return "tooltip.enchantment_fusion.quick_grapnel";
        return "tooltip.enchantment_fusion.melee_grapnel";
    }

    private static String meleeImpulseTooltip(FusedPair pair) {
        return MeleeDisarmSkills.isPair(pair) ? "tooltip.enchantment_fusion.melee_disarm"
            : MeleeImpulseSkills.isPursuit(pair) ? "tooltip.enchantment_fusion.melee_pursuit"
            : MeleeImpulseSkills.isAttackFirst(pair) ? "tooltip.enchantment_fusion.melee_impulse_chase"
            : "tooltip.enchantment_fusion.melee_impulse_transfer";
    }

    private static String meleeWorkTooltip(FusedPair pair) {
        boolean attackFirst = MeleeWorkSkills.isAttackFirst(pair);
        boolean water = MeleeWorkSkills.AQUA.equals(attackFirst ? pair.secondaryId() : pair.primaryId());
        return attackFirst ? (water ? "tooltip.enchantment_fusion.melee_work_water_boost" : "tooltip.enchantment_fusion.melee_work_boost")
            : (water ? "tooltip.enchantment_fusion.melee_work_water_blade" : "tooltip.enchantment_fusion.melee_work_blade");
    }

    public static void register() {
        ItemTooltipCallback.EVENT.register((stack, tooltipContext, tooltipFlag, lines) -> {
            appendFusionTooltips(stack, tooltipContext.registries(), lines);
        });
    }

    public static boolean isShiftHeld() {
        return FusionGuiSkin.isShiftHeld();
    }

    public static void appendFusionTooltips(
        ItemStack stack,
        HolderLookup.Provider registries,
        List<Component> lines
    ) {
        if (stack == null || stack.isEmpty()) {
            return;
        }

        if (stack.is(FusionItems.RESONANCE_STABILIZER)) {
            lines.add(Component.translatable("item.enchantment_fusion.resonance_stabilizer.lore")
                .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.is(FusionItems.FUSION_GRIMOIRE)) {
            lines.add(Component.translatable("item.enchantment_fusion.fusion_grimoire.lore")
                .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (stack.is(FusionItems.FUSION_TATTERED_PAGE)) {
            lines.add(Component.translatable("item.enchantment_fusion.fusion_tattered_page.lore")
                .withStyle(ChatFormatting.GRAY));
            return;
        }

        Integer sealedFortune = stack.get(FusionDataComponents.SEALED_ORE_FORTUNE);
        if (sealedFortune != null) {
            lines.add(Component.translatable("tooltip.enchantment_fusion.sealed_ore", sealedFortune,
                Component.keybind("key.enchantment_fusion.activate_skill"), Component.keybind("key.enchantment_fusion.cycle_skill"))
                .withStyle(ChatFormatting.AQUA));
        }
        boolean shift = isShiftHeld();
        List<RetainedEnchant> retainedEntries = stack.getOrDefault(FusionDataComponents.RETAINED_ENCHANTS, List.<RetainedEnchant>of());
        for (RetainedEnchant retained : retainedEntries) {
            lines.add(Component.translatable("tooltip.enchantment_fusion.retained_enchantment",
                formatEnchantmentWithLevel(registries, retained.id(), retained.level())).withStyle(ChatFormatting.GOLD));
        }
        if (!retainedEntries.isEmpty()) {
            lines.add(Component.translatable("tooltip.enchantment_fusion.retained_recovery").withStyle(ChatFormatting.GRAY));
        }
        FusedEnchantmentList list = stack.getOrDefault(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY);
        boolean hasCrossTransmute = renderCrossDomainEnchantmentLines(stack, registries, list, lines, shift);

        int bonus = VesselCapacityRules.vesselBonus(stack);
        if (list.isEmpty() && bonus <= 0 && !stack.is(FusionItems.FUSED_ENCHANTED_BOOK)) {
            if (hasCrossTransmute && !shift) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.hold_shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }

        if (VesselCapacityRules.isPotentialEquipmentHost(stack) && (!list.isEmpty() || bonus > 0)) {
            int used = list.size();
            int max = VesselCapacityRules.getMaxVesselSlots(stack);
            StringBuilder glyphs = new StringBuilder();
            for (int i = 0; i < max; i++) {
                if (i < used) {
                    glyphs.append(list.pairs().get(i).isAberrant() ? "\u25C9" : "\u25C8");
                } else {
                    glyphs.append("\u25C7");
                }
            }
            lines.add(Component.translatable(
                "tooltip.enchantment_fusion.vessel_status",
                glyphs.toString(),
                used,
                max
            ).withStyle(ChatFormatting.GOLD));
        }

        if (list.isEmpty() && stack.is(FusionItems.FUSED_ENCHANTED_BOOK)) {
            lines.add(Component.translatable("tooltip.enchantment_fusion.empty_fused_book")
                .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        HostForm hostForm = HostForm.resolve(stack);

        for (FusedPair pair : list.pairs()) {
            Component primaryLabel = formatEnchantmentWithLevel(registries, pair.primaryId(), pair.primaryLevel());
            Component secondaryLabel = formatEnchantmentWithLevel(registries, pair.secondaryId(), pair.secondaryLevel());
            Optional<SignatureEntry> sigOpt = SignaturePairs.resolve(pair);
            boolean legacyUnderwaterCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && ((UnderwaterMiningSkills.isSpendPair(pair) && UnderwaterMiningSkills.SPEND_SIGNATURE.equals(sigOpt.get().id()))
                    || (UnderwaterMiningSkills.isBubblePair(pair) && UnderwaterMiningSkills.BUBBLE_SIGNATURE.equals(sigOpt.get().id())))
                && !UnderwaterMiningSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFrostFallCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && ((FrostFallSkills.isWavePair(pair) && FrostFallSkills.WAVE_SIGNATURE.equals(sigOpt.get().id()))
                    || (FrostFallSkills.isStepPair(pair) && FrostFallSkills.STEP_SIGNATURE.equals(sigOpt.get().id())))
                && !FrostFallSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFrostWakeCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && ((FrostWakeDiveSkills.isWakePair(pair) && FrostWakeDiveSkills.WAKE.equals(sigOpt.get().id()))
                    || (FrostWakeDiveSkills.isDivePair(pair) && FrostWakeDiveSkills.DIVE.equals(sigOpt.get().id())))
                && !FrostWakeDiveSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFrostFireCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && FrostFireSkills.matches(pair, sigOpt.get().id())
                && !FrostFireSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyPhantomCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && PhantomVolley.matches(pair, sigOpt.get().id())
                && !PhantomVolley.applies(pair, stack, sigOpt.get().id());
            boolean legacyPrecisionCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && PrecisionConstruction.matches(pair, sigOpt.get().id())
                && !PrecisionConstruction.applies(pair, stack, sigOpt.get().id());
            boolean legacyDurabilityCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && DurabilityEconomy.matches(pair, sigOpt.get().id())
                && !DurabilityEconomy.applies(pair, stack, sigOpt.get().id());
            boolean legacyBlastCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && BlastDefenseSkills.matches(pair, sigOpt.get().id())
                && !BlastDefenseSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyHeavyCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && HeavyCrushSkill.matches(pair, sigOpt.get().id())
                && !HeavyCrushSkill.applies(pair, stack, sigOpt.get().id());
            boolean legacySoulCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && SoulStepSkills.matches(pair, sigOpt.get().id()) && !SoulStepSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFishingCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && FishingTideSkills.matches(pair, sigOpt.get().id()) && !FishingTideSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyCadenceCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && RangedCadenceSkills.matches(pair, sigOpt.get().id()) && !RangedCadenceSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyReserveCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && ((EchoPathSkills.matches(pair, sigOpt.get().id()) && !EchoPathSkills.applies(pair, stack, sigOpt.get().id()))
                    || (DurabilityReserveSkills.matches(pair, sigOpt.get().id()) && !DurabilityReserveSkills.applies(pair, stack, sigOpt.get().id())));
            boolean legacyMomentumCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && MomentumSealSkills.matches(pair, sigOpt.get().id()) && !MomentumSealSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyPiercingChainCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && PiercingChainSkills.matches(pair, sigOpt.get().id()) && !PiercingChainSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyThermalCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && ThermalProjectileSkills.matches(pair, sigOpt.get().id()) && !ThermalProjectileSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFireTradeoffCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && FireTradeoffSkills.matches(pair, sigOpt.get().id()) && !FireTradeoffSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacySoulThreadCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && SoulThreadSkills.matches(pair, sigOpt.get().id()) && !SoulThreadSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFireThornsCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && FireThornsSkills.matches(pair, sigOpt.get().id()) && !FireThornsSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFireSweepCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && FireSweepSkills.matches(pair, sigOpt.get().id()) && !FireSweepSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyWindSweepCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && WindSweepSkills.matches(pair, sigOpt.get().id()) && !WindSweepSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacySoulBladeCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && SoulBladeSkills.matches(pair, sigOpt.get().id()) && !SoulBladeSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacySegmentThreadCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && SegmentThreadSkills.matches(pair, sigOpt.get().id()) && !SegmentThreadSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacySealedOreCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && SealedOreSkills.matches(pair, sigOpt.get().id()) && !SealedOreSkills.applies(pair, stack, sigOpt.get().id());
            boolean legacyFortuneBankCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && FortuneBankSkills.matches(pair, sigOpt.get().id()) && !FortuneBankSkills.applies(pair, stack, sigOpt.get().id());
            boolean stealthTemplate = StealthBladeSkills.matches(pair);
            boolean legacyStealthCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && stealthTemplate
                && !StealthBladeSkills.applies(pair, stack);
            boolean waterPressureTemplate = WaterPressureSkills.matches(pair);
            boolean legacyWaterPressureCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && waterPressureTemplate
                && !WaterPressureSkills.applies(pair, stack);
            boolean rangedWearTemplate = RangedWearSkills.matches(pair);
            boolean legacyRangedWearCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedWearTemplate
                && !RangedWearSkills.applies(pair, stack);
            boolean rangedWorkTemplate = RangedWorkSkills.matches(pair);
            boolean legacyRangedWorkCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedWorkTemplate
                && !RangedWorkSkills.applies(pair, stack);
            boolean rangedBreathTemplate = RangedBreathSkills.matches(pair);
            boolean legacyRangedBreathCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedBreathTemplate
                && !RangedBreathSkills.applies(pair, stack);
            boolean rangedTideTemplate = RangedTideSkills.matches(pair);
            boolean legacyRangedTideCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedTideTemplate
                && !RangedTideSkills.applies(pair, stack);
            boolean rangedSneakTemplate = RangedSneakSkills.matches(pair);
            boolean legacyRangedSneakCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedSneakTemplate
                && !RangedSneakSkills.applies(pair, stack);
            boolean rangedGuardTemplate = RangedGuardSkills.matches(pair);
            boolean legacyRangedGuardCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedGuardTemplate
                && !RangedGuardSkills.applies(pair, stack);
            boolean rangedMendingTemplate = RangedMendingSkills.matches(pair);
            boolean legacyRangedMendingCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedMendingTemplate
                && !RangedMendingSkills.applies(pair, stack);
            boolean rangedSilkTemplate = RangedSilkSkills.matches(pair);
            boolean legacyRangedSilkCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && rangedSilkTemplate
                && !RangedSilkSkills.applies(pair, stack);
            boolean meleeWearTemplate = MeleeWearSkills.matches(pair);
            boolean legacyMeleeWearCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeWearTemplate
                && !MeleeWearSkills.applies(pair, stack);
            boolean meleeImpulseTemplate = MeleeImpulseSkills.matches(pair);
            boolean legacyMeleeImpulseCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeImpulseTemplate
                && !MeleeImpulseSkills.applies(pair, stack);
            boolean lootingFireSeed = LootingFireSeedSkills.isPair(pair);
            boolean legacyLootingFireCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && lootingFireSeed
                && !LootingFireSeedSkills.applies(pair, stack);
            boolean emberHarvest = EmberHarvestSkills.isPair(pair);
            boolean legacyEmberHarvestCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && emberHarvest
                && !EmberHarvestSkills.applies(pair, stack);
            boolean thunderRail = ThunderRailSkills.matches(pair);
            boolean legacyThunderRailCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && thunderRail
                && !ThunderRailSkills.applies(pair, stack);
            boolean thunderAnchor = ThunderAnchorSkills.isPair(pair);
            boolean legacyThunderAnchorCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && thunderAnchor
                && !ThunderAnchorSkills.applies(pair, stack);
            boolean meleeGuardTemplate = MeleeGuardSkills.matches(pair);
            boolean legacyMeleeGuardCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeGuardTemplate
                && !MeleeGuardSkills.applies(pair, stack);
            boolean meleeWorkTemplate = MeleeWorkSkills.matches(pair);
            boolean legacyMeleeWorkCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeWorkTemplate
                && !MeleeWorkSkills.applies(pair, stack);
            boolean meleeMendingTemplate = MeleeMendingSkills.matches(pair);
            boolean legacyMeleeMendingCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeMendingTemplate
                && !MeleeMendingSkills.applies(pair, stack);
            boolean meleeFortuneTemplate = MeleeFortuneSkills.matches(pair);
            boolean legacyMeleeFortuneCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeFortuneTemplate
                && !MeleeFortuneSkills.applies(pair, stack);
            boolean meleeSilkSealTemplate = MeleeSilkSealSkills.matches(pair);
            boolean legacyMeleeSilkSealCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeSilkSealTemplate
                && !MeleeSilkSealSkills.applies(pair, stack);
            boolean meleeSilkInterceptTemplate = MeleeSilkIntercept.matches(pair);
            boolean legacyMeleeSilkInterceptCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeSilkInterceptTemplate
                && !MeleeSilkIntercept.applies(pair, stack);
            boolean meleeFireTemplate = MeleeFireSkills.matches(pair);
            boolean legacyMeleeFireCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeFireTemplate
                && !MeleeFireSkills.applies(pair, stack);
            boolean meleeFrostTemplate = MeleeFrostSkills.matches(pair);
            boolean legacyMeleeFrostCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeFrostTemplate
                && !MeleeFrostSkills.applies(pair, stack);
            boolean meleeLightningTemplate = MeleeLightningSkills.matches(pair);
            boolean legacyMeleeLightningCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeLightningTemplate
                && !MeleeLightningSkills.applies(pair, stack);
            boolean meleeWindTemplate = MeleeWindSkills.matches(pair);
            boolean legacyMeleeWindCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && meleeWindTemplate
                && !MeleeWindSkills.applies(pair, stack);
            boolean grapnelTemplate = GrapnelSkills.matches(pair);
            boolean legacyGrapnelCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && grapnelTemplate
                && !GrapnelSkills.applies(pair, stack);
            boolean legacyRetainedVolleyCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && RetainedVolleyHosts.matches(pair, sigOpt.get().id()) && !RetainedVolleyHosts.supportsHost(stack, sigOpt.get().id());
            boolean legacyGlazeAmberCarrier = !stack.is(FusionItems.FUSED_ENCHANTED_BOOK) && sigOpt.isPresent()
                && ((GlazedStrikeEffect.isPair(pair) && GlazedStrikeEffect.SIGNATURE.equals(sigOpt.get().id())
                        && !GlazedStrikeEffect.applies(pair, stack, sigOpt.get().id()))
                    || (AmberSealSkill.isPair(pair) && AmberSealSkill.SIGNATURE.equals(sigOpt.get().id())
                        && !AmberSealSkill.applies(pair, stack, sigOpt.get().id())));

            if (pair.isAberrant()) {
                Component abTitle = Component.translatable(AberrantRegistry.titleKey(pair.aberrationId()));
                lines.add(Component.translatable(
                    "tooltip.enchantment_fusion.pair_aberrant_named",
                    abTitle,
                    primaryLabel,
                    secondaryLabel
                ).withStyle(ChatFormatting.RED));
                if (shift) {
                    lines.add(Component.translatable(AberrantRegistry.descKey(pair.aberrationId()))
                        .withStyle(ChatFormatting.GOLD));
                    var econ = FusionMatrixRegistry.clientView().economy();
                    lines.add(Component.translatable(
                        "tooltip.enchantment_fusion.aberrant_native_purify",
                        econ.purifyAberrantStabilizers(),
                        econ.purifyAberrantXp()
                    ).withStyle(ChatFormatting.AQUA));
                }
                lines.add(Component.translatable(
                    CetSoftBridge.isCetLoaded()
                        ? "tooltip.enchantment_fusion.aberrant_cet_active"
                        : "tooltip.enchantment_fusion.aberrant_cet_required"
                ).withStyle(ChatFormatting.DARK_RED));
                if (shift && stealthTemplate && !legacyStealthCarrier) {
                    lines.add(Component.translatable(StealthBladeSkills.isAttackFirst(pair)
                        ? "tooltip.enchantment_fusion.stealth_blade_weapon"
                        : "tooltip.enchantment_fusion.stealth_blade_legs").withStyle(ChatFormatting.AQUA));
                }
                if (shift && waterPressureTemplate && !legacyWaterPressureCarrier) {
                    lines.add(Component.translatable(WaterPressureSkills.isAttackFirst(pair)
                        ? "tooltip.enchantment_fusion.water_pressure_weapon"
                        : "tooltip.enchantment_fusion.water_pressure_helmet").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedWearTemplate && !legacyRangedWearCarrier) {
                    lines.add(Component.translatable(RangedWearSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_wear_guard"
                        : "tooltip.enchantment_fusion.ranged_wear_echo").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedWorkTemplate && !legacyRangedWorkCarrier) {
                    lines.add(Component.translatable(RangedWorkSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_work_boost"
                        : "tooltip.enchantment_fusion.ranged_work_blade").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedBreathTemplate && !legacyRangedBreathCarrier) {
                    lines.add(Component.translatable(RangedBreathSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_breath_bubble"
                        : "tooltip.enchantment_fusion.ranged_breath_drag").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedTideTemplate && !legacyRangedTideCarrier) {
                    lines.add(Component.translatable(RangedTideSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_tide_current"
                        : "tooltip.enchantment_fusion.ranged_tide_drag").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedSneakTemplate && !legacyRangedSneakCarrier) {
                    lines.add(Component.translatable(RangedSneakSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_sneak_aim"
                        : "tooltip.enchantment_fusion.ranged_sneak_slip").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedGuardTemplate && !legacyRangedGuardCarrier) {
                    lines.add(Component.translatable(RangedGuardSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_guard_screen"
                        : "tooltip.enchantment_fusion.ranged_guard_arrow").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedMendingTemplate && !legacyRangedMendingCarrier) {
                    lines.add(Component.translatable(RangedMendingSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_mending_route"
                        : "tooltip.enchantment_fusion.ranged_mending_arrow").withStyle(ChatFormatting.AQUA));
                }
                if (shift && rangedSilkTemplate && !legacyRangedSilkCarrier) {
                    lines.add(Component.translatable(RangedSilkSkills.shootingFirst(pair)
                        ? "tooltip.enchantment_fusion.ranged_silk_mark"
                        : "tooltip.enchantment_fusion.ranged_silk_recover").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeWearTemplate && !legacyMeleeWearCarrier) {
                    lines.add(Component.translatable(MeleeWearSkills.isAttackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_wear_guard"
                        : "tooltip.enchantment_fusion.melee_wear_edge").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeImpulseTemplate && !legacyMeleeImpulseCarrier) {
                    lines.add(Component.translatable(meleeImpulseTooltip(pair)).withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeGuardTemplate && !legacyMeleeGuardCarrier) {
                    lines.add(Component.translatable(MeleeGuardSkills.isAttackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_guard_blade"
                        : "tooltip.enchantment_fusion.melee_guard_counter").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeWorkTemplate && !legacyMeleeWorkCarrier) {
                    lines.add(Component.translatable(meleeWorkTooltip(pair)).withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeMendingTemplate && !legacyMeleeMendingCarrier) {
                    lines.add(Component.translatable(MeleeMendingSkills.attackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_mending_repair" : "tooltip.enchantment_fusion.melee_mending_blade").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeFortuneTemplate && !legacyMeleeFortuneCarrier) {
                    lines.add(Component.translatable(MeleeFortuneSkills.attackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_fortune_refresh" : "tooltip.enchantment_fusion.melee_fortune_stance").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeSilkSealTemplate && !legacyMeleeSilkSealCarrier) {
                    lines.add(Component.translatable("tooltip.enchantment_fusion.melee_silk_seal").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeSilkInterceptTemplate && !legacyMeleeSilkInterceptCarrier) {
                    lines.add(Component.translatable("tooltip.enchantment_fusion.melee_silk_intercept").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeFireTemplate && !legacyMeleeFireCarrier) {
                    lines.add(Component.translatable(MeleeFireSkills.attackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_fire_extract" : "tooltip.enchantment_fusion.melee_fire_follow").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeFrostTemplate && !legacyMeleeFrostCarrier) {
                    lines.add(Component.translatable(MeleeFrostSkills.attackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_frost_mark" : "tooltip.enchantment_fusion.melee_frost_path").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeLightningTemplate && !legacyMeleeLightningCarrier) {
                    lines.add(Component.translatable(MeleeLightningSkills.attackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_lightning_chain" : "tooltip.enchantment_fusion.melee_lightning_trace").withStyle(ChatFormatting.AQUA));
                }
                if (shift && meleeWindTemplate && !legacyMeleeWindCarrier) {
                    lines.add(Component.translatable(MeleeWindSkills.attackFirst(pair)
                        ? "tooltip.enchantment_fusion.melee_wind_blade" : "tooltip.enchantment_fusion.melee_wind_updraft").withStyle(ChatFormatting.AQUA));
                }
                if (shift && grapnelTemplate && !legacyGrapnelCarrier) {
                    lines.add(Component.translatable(grapnelTooltip(pair)).withStyle(ChatFormatting.AQUA));
                }
            } else if (sigOpt.isPresent()) {
                Component sigTitle = Component.translatable(grapnelTemplate && !legacyGrapnelCarrier
                    ? "skill.enchantment_fusion.grapnel" : meleeFortuneTemplate && !legacyMeleeFortuneCarrier
                    ? "skill.enchantment_fusion.melee_fortune" : meleeSilkSealTemplate && !legacyMeleeSilkSealCarrier
                    ? "skill.enchantment_fusion.melee_silk_seal" : meleeImpulseTemplate && (MeleeImpulseSkills.isPursuit(pair) || MeleeDisarmSkills.isPair(pair)) && !legacyMeleeImpulseCarrier
                    ? (MeleeDisarmSkills.isPair(pair) ? "skill.enchantment_fusion.melee_disarm" : "skill.enchantment_fusion.melee_pursuit")
                    : lootingFireSeed && !legacyLootingFireCarrier ? "skill.enchantment_fusion.looting_fire_seed"
                    : emberHarvest && !legacyEmberHarvestCarrier ? "skill.enchantment_fusion.ember_harvest"
                    : thunderRail && !legacyThunderRailCarrier ? "skill.enchantment_fusion.thunder_rail"
                    : thunderAnchor && !legacyThunderAnchorCarrier ? "skill.enchantment_fusion.thunder_anchor" : sigOpt.get().titleKey());
                lines.add(Component.translatable(
                    "tooltip.enchantment_fusion.pair_signature",
                    sigTitle,
                    primaryLabel,
                    secondaryLabel
                ).withStyle(ChatFormatting.LIGHT_PURPLE));
                if (shift && !legacyUnderwaterCarrier && !legacyFrostFallCarrier && !legacyFrostWakeCarrier
                    && !legacyFrostFireCarrier && !legacyPhantomCarrier && !legacyPrecisionCarrier
                    && !legacyDurabilityCarrier && !legacyBlastCarrier && !legacyHeavyCarrier && !legacySoulCarrier
                    && !legacyFishingCarrier && !legacyCadenceCarrier && !legacyReserveCarrier
                    && !legacyMomentumCarrier && !legacyPiercingChainCarrier && !legacyThermalCarrier && !legacyFireTradeoffCarrier
                    && !legacySoulThreadCarrier && !legacyFireThornsCarrier && !legacyFireSweepCarrier && !legacyWindSweepCarrier
                    && !legacySoulBladeCarrier && !legacySegmentThreadCarrier && !legacySealedOreCarrier
                    && !legacyFortuneBankCarrier && !legacyGlazeAmberCarrier) {
                    lines.add(Component.translatable(grapnelTemplate && !legacyGrapnelCarrier
                        ? grapnelTooltip(pair) : meleeFortuneTemplate && !legacyMeleeFortuneCarrier
                        ? (MeleeFortuneSkills.attackFirst(pair) ? "tooltip.enchantment_fusion.melee_fortune_refresh"
                            : "tooltip.enchantment_fusion.melee_fortune_stance") : meleeSilkSealTemplate && !legacyMeleeSilkSealCarrier
                        ? "tooltip.enchantment_fusion.melee_silk_seal" : meleeImpulseTemplate && (MeleeImpulseSkills.isPursuit(pair) || MeleeDisarmSkills.isPair(pair)) && !legacyMeleeImpulseCarrier
                        ? meleeImpulseTooltip(pair) : lootingFireSeed && !legacyLootingFireCarrier
                        ? "tooltip.enchantment_fusion.looting_fire_seed" : emberHarvest && !legacyEmberHarvestCarrier
                        ? "tooltip.enchantment_fusion.ember_harvest" : thunderRail && !legacyThunderRailCarrier
                        ? "tooltip.enchantment_fusion.thunder_rail" : thunderAnchor && !legacyThunderAnchorCarrier
                        ? "tooltip.enchantment_fusion.thunder_anchor" : sigOpt.get().descKey()).withStyle(ChatFormatting.AQUA));
                }
            } else {
                lines.add(Component.translatable(
                    "tooltip.enchantment_fusion.pair_header",
                    primaryLabel,
                    secondaryLabel
                ).withStyle(ChatFormatting.LIGHT_PURPLE));
                if (shift) {
                    if (stealthTemplate && !legacyStealthCarrier) {
                        lines.add(Component.translatable(StealthBladeSkills.isAttackFirst(pair)
                            ? "tooltip.enchantment_fusion.stealth_blade_weapon"
                            : "tooltip.enchantment_fusion.stealth_blade_legs").withStyle(ChatFormatting.AQUA));
                    } else if (waterPressureTemplate && !legacyWaterPressureCarrier) {
                        lines.add(Component.translatable(WaterPressureSkills.isAttackFirst(pair)
                            ? "tooltip.enchantment_fusion.water_pressure_weapon"
                            : "tooltip.enchantment_fusion.water_pressure_helmet").withStyle(ChatFormatting.AQUA));
                    } else if (rangedWearTemplate && !legacyRangedWearCarrier) {
                        lines.add(Component.translatable(RangedWearSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_wear_guard"
                            : "tooltip.enchantment_fusion.ranged_wear_echo").withStyle(ChatFormatting.AQUA));
                    } else if (rangedWorkTemplate && !legacyRangedWorkCarrier) {
                        lines.add(Component.translatable(RangedWorkSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_work_boost"
                            : "tooltip.enchantment_fusion.ranged_work_blade").withStyle(ChatFormatting.AQUA));
                    } else if (rangedBreathTemplate && !legacyRangedBreathCarrier) {
                        lines.add(Component.translatable(RangedBreathSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_breath_bubble"
                            : "tooltip.enchantment_fusion.ranged_breath_drag").withStyle(ChatFormatting.AQUA));
                    } else if (rangedTideTemplate && !legacyRangedTideCarrier) {
                        lines.add(Component.translatable(RangedTideSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_tide_current"
                            : "tooltip.enchantment_fusion.ranged_tide_drag").withStyle(ChatFormatting.AQUA));
                    } else if (rangedSneakTemplate && !legacyRangedSneakCarrier) {
                        lines.add(Component.translatable(RangedSneakSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_sneak_aim"
                            : "tooltip.enchantment_fusion.ranged_sneak_slip").withStyle(ChatFormatting.AQUA));
                    } else if (rangedGuardTemplate && !legacyRangedGuardCarrier) {
                        lines.add(Component.translatable(RangedGuardSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_guard_screen"
                            : "tooltip.enchantment_fusion.ranged_guard_arrow").withStyle(ChatFormatting.AQUA));
                    } else if (rangedMendingTemplate && !legacyRangedMendingCarrier) {
                        lines.add(Component.translatable(RangedMendingSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_mending_route"
                            : "tooltip.enchantment_fusion.ranged_mending_arrow").withStyle(ChatFormatting.AQUA));
                    } else if (rangedSilkTemplate && !legacyRangedSilkCarrier) {
                        lines.add(Component.translatable(RangedSilkSkills.shootingFirst(pair)
                            ? "tooltip.enchantment_fusion.ranged_silk_mark"
                            : "tooltip.enchantment_fusion.ranged_silk_recover").withStyle(ChatFormatting.AQUA));
                    } else if (meleeWearTemplate && !legacyMeleeWearCarrier) {
                        lines.add(Component.translatable(MeleeWearSkills.isAttackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_wear_guard"
                            : "tooltip.enchantment_fusion.melee_wear_edge").withStyle(ChatFormatting.AQUA));
                    } else if (meleeImpulseTemplate && !legacyMeleeImpulseCarrier) {
                        lines.add(Component.translatable(meleeImpulseTooltip(pair)).withStyle(ChatFormatting.AQUA));
                    } else if (meleeGuardTemplate && !legacyMeleeGuardCarrier) {
                        lines.add(Component.translatable(MeleeGuardSkills.isAttackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_guard_blade"
                            : "tooltip.enchantment_fusion.melee_guard_counter").withStyle(ChatFormatting.AQUA));
                    } else if (meleeWorkTemplate && !legacyMeleeWorkCarrier) {
                        lines.add(Component.translatable(meleeWorkTooltip(pair)).withStyle(ChatFormatting.AQUA));
                    } else if (meleeMendingTemplate && !legacyMeleeMendingCarrier) {
                        lines.add(Component.translatable(MeleeMendingSkills.attackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_mending_repair" : "tooltip.enchantment_fusion.melee_mending_blade").withStyle(ChatFormatting.AQUA));
                    } else if (meleeFortuneTemplate && !legacyMeleeFortuneCarrier) {
                        lines.add(Component.translatable(MeleeFortuneSkills.attackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_fortune_refresh" : "tooltip.enchantment_fusion.melee_fortune_stance").withStyle(ChatFormatting.AQUA));
                    } else if (meleeSilkSealTemplate && !legacyMeleeSilkSealCarrier) {
                        lines.add(Component.translatable("tooltip.enchantment_fusion.melee_silk_seal").withStyle(ChatFormatting.AQUA));
                    } else if (meleeSilkInterceptTemplate && !legacyMeleeSilkInterceptCarrier) {
                        lines.add(Component.translatable("tooltip.enchantment_fusion.melee_silk_intercept").withStyle(ChatFormatting.AQUA));
                    } else if (meleeFireTemplate && !legacyMeleeFireCarrier) {
                        lines.add(Component.translatable(MeleeFireSkills.attackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_fire_extract" : "tooltip.enchantment_fusion.melee_fire_follow").withStyle(ChatFormatting.AQUA));
                    } else if (meleeFrostTemplate && !legacyMeleeFrostCarrier) {
                        lines.add(Component.translatable(MeleeFrostSkills.attackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_frost_mark" : "tooltip.enchantment_fusion.melee_frost_path").withStyle(ChatFormatting.AQUA));
                    } else if (meleeLightningTemplate && !legacyMeleeLightningCarrier) {
                        lines.add(Component.translatable(MeleeLightningSkills.attackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_lightning_chain" : "tooltip.enchantment_fusion.melee_lightning_trace").withStyle(ChatFormatting.AQUA));
                    } else if (meleeWindTemplate && !legacyMeleeWindCarrier) {
                        lines.add(Component.translatable(MeleeWindSkills.attackFirst(pair)
                            ? "tooltip.enchantment_fusion.melee_wind_blade" : "tooltip.enchantment_fusion.melee_wind_updraft").withStyle(ChatFormatting.AQUA));
                    } else {
                        lines.add(buildMatrixSentence(pair, hostForm).copy().withStyle(ChatFormatting.AQUA));
                    }
                }
            }
            if (legacyStealthCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_stealth_blade_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyWaterPressureCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_water_pressure_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedWearCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_wear_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedWorkCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_work_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedBreathCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_breath_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedTideCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_tide_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedSneakCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_sneak_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedGuardCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_guard_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedMendingCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_mending_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRangedSilkCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_ranged_silk_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeWearCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_wear_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyThunderRailCarrier || legacyThunderAnchorCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_grapnel_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyEmberHarvestCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_impulse_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyLootingFireCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_impulse_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeImpulseCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_impulse_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeGuardCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_guard_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeWorkCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_work_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeMendingCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_mending_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeSilkSealCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_silk_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeSilkInterceptCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_silk_intercept_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeLightningCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_lightning_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeWindCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_wind_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeFrostCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_frost_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeFireCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_fire_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyMeleeFortuneCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_melee_fortune_carrier").withStyle(ChatFormatting.GOLD));
            }
            if (legacyGrapnelCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_grapnel_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (shift && grapnelTemplate && !legacyGrapnelCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && meleeLightningTemplate && MeleeLightningSkills.channelFirst(pair) && !legacyMeleeLightningCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && meleeFrostTemplate && MeleeFrostSkills.frostFirst(pair) && !legacyMeleeFrostCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && meleeFireTemplate && MeleeFireSkills.attackFirst(pair) && !legacyMeleeFireCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && ((meleeSilkSealTemplate && !legacyMeleeSilkSealCarrier)
                || (meleeSilkInterceptTemplate && !legacyMeleeSilkInterceptCarrier))) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && meleeFortuneTemplate && MeleeFortuneSkills.fortuneFirst(pair) && !legacyMeleeFortuneCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && rangedSilkTemplate && RangedSilkSkills.silkFirst(pair) && !legacyRangedSilkCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && rangedMendingTemplate && RangedMendingSkills.mendingFirst(pair) && !legacyRangedMendingCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && meleeMendingTemplate && MeleeMendingSkills.mendingFirst(pair) && !legacyMeleeMendingCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && meleeWorkTemplate && MeleeWorkSkills.isAttackFirst(pair) && !legacyMeleeWorkCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && rangedWorkTemplate && !legacyRangedWorkCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && rangedWearTemplate && !legacyRangedWearCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && meleeWearTemplate && !legacyMeleeWearCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (shift && waterPressureTemplate && WaterPressureSkills.isBreathFirst(pair) && !legacyWaterPressureCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
            if (legacyUnderwaterCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_underwater_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFrostFallCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_frost_fall_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFrostWakeCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_frost_wake_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFrostFireCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_frost_fire_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyPhantomCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_phantom_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyPrecisionCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_precision_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyDurabilityCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_durability_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyBlastCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_blast_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyHeavyCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_heavy_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacySoulCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_soul_step_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFishingCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_fishing_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyCadenceCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_cadence_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyReserveCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_reserve_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyMomentumCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_momentum_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyPiercingChainCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_piercing_chain_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyThermalCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_thermal_projectile_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFireTradeoffCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_fire_tradeoff_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacySoulThreadCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_soul_thread_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFireThornsCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_fire_thorns_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFireSweepCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_fire_sweep_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyWindSweepCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_wind_sweep_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacySoulBladeCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_soul_blade_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacySegmentThreadCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_segment_thread_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacySealedOreCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_sealed_ore_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyFortuneBankCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_fortune_bank_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyRetainedVolleyCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_retained_volley_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (legacyGlazeAmberCarrier) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.legacy_glaze_amber_carrier")
                    .withStyle(ChatFormatting.GOLD));
            }
            if (shift && !legacyFrostFallCarrier && !legacyUnderwaterCarrier && sigOpt.isPresent()
                && (FrostFallSkills.applies(pair, stack, sigOpt.get().id())
                    || AmberSealSkill.applies(pair, stack, sigOpt.get().id())
                    || (SoulStepSkills.REVERSE.equals(sigOpt.get().id()) && SoulStepSkills.applies(pair, stack, sigOpt.get().id()))
                    || (RangedCadenceSkills.CROSSBOW.equals(sigOpt.get().id()) && RangedCadenceSkills.applies(pair, stack, sigOpt.get().id()))
                    || DurabilityReserveSkills.applies(pair, stack, sigOpt.get().id())
                    || EchoPathSkills.applies(pair, stack, sigOpt.get().id())
                    || MomentumSealSkills.applies(pair, stack, sigOpt.get().id())
                    || (UnderwaterMiningSkills.isSpendPair(pair) && UnderwaterMiningSkills.applies(pair, stack, sigOpt.get().id())))) {
                lines.add(Component.translatable("tooltip.enchantment_fusion.active_skill_keys",
                    Component.keybind("key.enchantment_fusion.activate_skill"),
                    Component.keybind("key.enchantment_fusion.cycle_skill")).withStyle(ChatFormatting.GRAY));
            }
        }

        if ((!list.isEmpty() || hasCrossTransmute) && !shift) {
            lines.add(Component.translatable("tooltip.enchantment_fusion.hold_shift")
                .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /**
     * Renders cross-domain standalone enchantments exclusively from {@link FusionDataComponents#TRANSMUTED_ENCHANTS}
     * (API-01 / fusion_table_only_transmuted_name: Vanilla Anvil enchantments never become cross-domain transmutations).
     */
    private static boolean renderCrossDomainEnchantmentLines(
        ItemStack stack,
        HolderLookup.Provider registries,
        FusedEnchantmentList fusedList,
        List<Component> lines,
        boolean shift
    ) {
        boolean any = false;
        Map<String, Integer> transmuted = stack.getOrDefault(FusionDataComponents.TRANSMUTED_ENCHANTS, Map.of());
        int insertCursor = Math.min(1, lines.size());
        for (Map.Entry<String, Integer> entry : transmuted.entrySet()) {
            String enchId = entry.getKey();
            int level = Math.max(1, entry.getValue());
            if (enchId == null || enchId.isEmpty() || fusedList.containsEnchantmentId(enchId)) {
                continue;
            }
            Optional<TransmuteVariant> varOpt = CrossDomainTransmutations.resolve(stack, enchId);
            if (varOpt.isEmpty()) {
                continue;
            }
            any = true;
            TransmuteVariant variant = varOpt.get();
            int maxLv = resolveMaxLevel(registries, enchId);
            Component vanillaFull = formatEnchantmentWithLevel(registries, enchId, level);
            Component transmutedLine = buildTransmutedDisplayName(variant, level, maxLv, enchId);
            lines.add(insertCursor++, transmutedLine);
            if (shift) {
                lines.add(insertCursor++, Component.translatable(
                    "tooltip.enchantment_fusion.transmute_origin_desc",
                    vanillaFull,
                    Component.translatable(variant.descKey())
                ).withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        return any;
    }

    private static int resolveMaxLevel(HolderLookup.Provider registries, String enchantId) {
        Identifier parsed = Identifier.tryParse(enchantId);
        if (registries != null && parsed != null) {
            var optLookup = registries.lookup(Registries.ENCHANTMENT);
            if (optLookup.isPresent()) {
                ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, parsed);
                var optHolder = optLookup.get().get(key);
                if (optHolder.isPresent()) {
                    return optHolder.get().value().getMaxLevel();
                }
            }
        }
        return 1;
    }

    public static Component buildTransmutedDisplayName(
        TransmuteVariant variant,
        int level,
        int maxLevel,
        String enchId
    ) {
        ChatFormatting color = "minecraft:binding_curse".equals(enchId) ? ChatFormatting.RED : ChatFormatting.AQUA;
        Component title = Component.translatable(variant.titleKey());
        if (maxLevel <= 1 && level <= 1) {
            return Component.translatable("tooltip.enchantment_fusion.transmute_single", title).withStyle(color);
        }
        return Component.translatable(
            "tooltip.enchantment_fusion.transmute_leveled",
            title,
            toRoman(level)
        ).withStyle(color);
    }

    public static Component buildEffectSummary(FusedPair pair, HostForm hostForm) {
        if (pair.isAberrant()) {
            return Component.translatable(AberrantRegistry.descKey(pair.aberrationId()));
        }
        if (hostForm == HostForm.MELEE && MeleeSilkSealSkills.matches(pair)) {
            return Component.translatable("tooltip.enchantment_fusion.melee_silk_seal");
        }
        if (hostForm == HostForm.MELEE && MeleeSilkIntercept.matches(pair)) {
            return Component.translatable("tooltip.enchantment_fusion.melee_silk_intercept");
        }
        Optional<SignatureEntry> sigOpt = SignaturePairs.resolve(pair);
        if (sigOpt.isPresent()) {
            return Component.translatable(sigOpt.get().descKey());
        }
        return buildMatrixSentence(pair, hostForm);
    }

    public static Component buildPairDisplayName(HolderLookup.Provider registries, FusedPair pair) {
        Component p = formatEnchantmentWithLevel(registries, pair.primaryId(), pair.primaryLevel());
        Component s = formatEnchantmentWithLevel(registries, pair.secondaryId(), pair.secondaryLevel());
        Optional<SignatureEntry> sigOpt = SignaturePairs.resolve(pair);
        if (MeleeSilkSealSkills.matches(pair) || MeleeSilkIntercept.matches(pair) || sigOpt.isPresent()) {
            String title = MeleeSilkSealSkills.matches(pair) ? "skill.enchantment_fusion.melee_silk_seal"
                : MeleeSilkIntercept.matches(pair) ? "skill.enchantment_fusion.melee_silk_intercept" : sigOpt.orElseThrow().titleKey();
            return Component.translatable("tooltip.enchantment_fusion.pair_signature", Component.translatable(title), p, s);
        }
        return Component.translatable("tooltip.enchantment_fusion.pair_header", p, s);
    }

    public static Component buildMatrixSentence(FusedPair pair, HostForm hostForm) {
        FusionMatrixRegistry.Snapshot snap = FusionMatrixRegistry.clientView();
        var trig = snap.resolve(pair.primaryId()).trigger();
        var pay = snap.resolve(pair.secondaryId()).payload();
        return Component.translatable(
            "tooltip.enchantment_fusion.matrix_sentence",
            Component.translatable(trig.translationKey()),
            Component.translatable(pay.effectKey(hostForm))
        );
    }

    public static Component buildClueSentence(FusedPair pair) {
        FusionMatrixRegistry.Snapshot snap = FusionMatrixRegistry.clientView();
        var trig = snap.resolve(pair.primaryId()).trigger();
        var pay = snap.resolve(pair.secondaryId()).payload();
        return Component.translatable(
            "tooltip.enchantment_fusion.clue_sentence",
            Component.translatable(trig.translationKey()),
            Component.translatable(pay.translationKey())
        );
    }

    public static boolean shouldShowUnlockedPreview(FusedPair pair) {
        return CompendiumDiscoveryTracker.isClientDiscovered(pair.primaryId(), pair.secondaryId());
    }

    public static Component formatEnchantmentWithLevel(
        HolderLookup.Provider registries,
        String enchantId,
        int level
    ) {
        Identifier parsed = Identifier.tryParse(enchantId);
        if (registries != null && parsed != null) {
            var optLookup = registries.lookup(Registries.ENCHANTMENT);
            if (optLookup.isPresent()) {
                ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, parsed);
                var optHolder = optLookup.get().get(key);
                if (optHolder.isPresent()) {
                    Holder<Enchantment> holder = optHolder.get();
                    return Enchantment.getFullname(holder, level);
                }
            }
        }
        String fallbackName = parsed != null ? parsed.getPath().replace('_', ' ') : enchantId;
        return Component.literal(fallbackName + " " + toRoman(level));
    }

    public static Component formatEnchantmentBaseName(HolderLookup.Provider registries, String enchantId) {
        Identifier parsed = Identifier.tryParse(enchantId);
        if (registries != null && parsed != null) {
            var optLookup = registries.lookup(Registries.ENCHANTMENT);
            if (optLookup.isPresent()) {
                ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, parsed);
                var optHolder = optLookup.get().get(key);
                if (optHolder.isPresent()) {
                    return optHolder.get().value().description();
                }
            }
        }
        return Component.literal(parsed != null ? parsed.getPath().replace('_', ' ') : enchantId);
    }

    private static String toRoman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(level);
        };
    }
}
