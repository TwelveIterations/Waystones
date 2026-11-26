package net.blay09.mods.waystones.compat.shogi;

import net.blay09.mods.shogi.common.effect.server.cooldown.ShogiCooldowns;
import net.blay09.mods.waystones.config.WaystonesRules;
import net.blay09.mods.waystones.config.rules.WaystonesEffectExecutors;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;

public class ShogiIntegration {
    public ShogiIntegration() {
        final var scope = WaystonesRules.scope;
        scope.registerEffect(HasModifier.IDENTIFIER, HasModifier.mapCodec(scope), List.of("item", "count"));
        scope.registerEffect(ModifierCost.IDENTIFIER, ModifierCost.mapCodec(scope), List.of("item", "count"));
        WaystonesEffectExecutors.setConfigurationOverrides(ShogiEffectExecutors::applyConfigurationOverrides);
        ShogiRequirementComponentResolvers.registerDefaults();
    }

    public static Collection<Identifier> getCooldownIds(ServerPlayer player) {
        return List.copyOf(ShogiCooldowns.get(player).getCooldownIds());
    }

    public static void resetCooldown(ServerPlayer player, Identifier identifier) {
        ShogiCooldowns.get(player).resetCooldown(identifier);
    }

    public static void resetAllCooldowns(ServerPlayer player) {
        ShogiCooldowns.get(player).resetAllCooldowns();
    }
}
