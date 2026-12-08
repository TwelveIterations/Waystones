package net.blay09.mods.waystones.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.blay09.mods.balm.Balm;
import net.blay09.mods.balm.platform.capabilities.CommonCapabilities;
import net.blay09.mods.shogi.Shogi;
import net.blay09.mods.shogi.ShogiValue;
import net.blay09.mods.shogi.coercion.Coercion;
import net.blay09.mods.shogi.common.parse.ShogiRuleParser;
import net.blay09.mods.shogi.context.ShogiContext;
import net.blay09.mods.shogi.effect.ShogiEffect;
import net.blay09.mods.shogi.scope.ShogiScope;
import net.blay09.mods.waystones.api.TeleportFlags;
import net.blay09.mods.waystones.api.WaystoneKinds;
import net.blay09.mods.waystones.api.WaystoneTeleportContext;
import net.blay09.mods.waystones.api.WaystoneVisibility;
import net.blay09.mods.waystones.block.entity.WarpPlateBlockEntity;
import net.blay09.mods.waystones.config.rules.*;
import net.blay09.mods.waystones.core.WaystoneTeleportManager;
import net.blay09.mods.waystones.tag.ModItemTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.blay09.mods.waystones.Waystones.id;

public class WaystonesRules {

    public static final ShogiScope scope = Shogi.scope(id("rules"), it -> {
        it.setDefaultNamespaces(List.of("waystones", "shogi"));

        it.registerEffect(Source.IDENTIFIER, Source.mapCodec(it), List.of("effect"));
        it.registerEffect(Target.IDENTIFIER, Target.mapCodec(it), List.of("effect"));

        it.registerEffect(NameEquals.IDENTIFIER, NameEquals.MAP_CODEC, List.of("name"));
        it.registerEffect(NameContains.IDENTIFIER, NameContains.MAP_CODEC, List.of("name"));

        it.registerEffect(IsDimension.IDENTIFIER, IsDimension.MAP_CODEC, List.of("dimension"));
        it.registerEffect(InvolvesDimension.IDENTIFIER, InvolvesDimension.MAP_CODEC, List.of("dimension"));

        it.registerEffect(IsWithinDistance.IDENTIFIER, IsWithinDistance.MAP_CODEC, List.of("distance"));

        it.registerSimpleEffect(id("is_interdimensional"), WaystoneRuleContext::isDimensionalTeleport);

        it.registerSimpleEffect(id("is_warp_plate"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .filter(waystone -> waystone.getWaystoneKind().equals(WaystoneKinds.WARP_PLATE))
                .isPresent());

        it.registerSimpleEffect(id("is_portstone"), context
                -> WaystoneRuleContext.getFlags(context).contains(TeleportFlags.PORTSTONE));

        it.registerSimpleEffect(id("is_waystone"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .filter(waystone -> waystone.getWaystoneKind().equals(WaystoneKinds.WAYSTONE))
                .isPresent());

        it.registerSimpleEffect(id("is_sharestone"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .filter(waystone -> WaystoneKinds.isSharestone(waystone.getWaystoneKind()))
                .isPresent());

        it.registerSimpleEffect(id("is_inventory_button"), context
                -> WaystoneRuleContext.getFlags(context).contains(TeleportFlags.INVENTORY_BUTTON));

        it.registerSimpleEffect(id("is_scroll"), context
                -> context.itemStack().is(ModItemTags.SCROLLS));

        it.registerSimpleEffect(id("is_bound_scroll"), context
                -> context.itemStack().is(ModItemTags.BOUND_SCROLLS));

        it.registerSimpleEffect(id("is_return_scroll"), context
                -> context.itemStack().is(ModItemTags.RETURN_SCROLLS));

        it.registerSimpleEffect(id("is_warp_scroll"), context
                -> context.itemStack().is(ModItemTags.WARP_SCROLLS));

        it.registerSimpleEffect(id("is_portal_scroll"), context
                -> context.itemStack().is(ModItemTags.PORTAL_SCROLLS));

        it.registerSimpleEffect(id("is_warp_stone"), context
                -> context.itemStack().is(ModItemTags.WARP_STONES));

        it.registerSimpleEffect(id("is_global"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .filter(waystone -> waystone.getVisibility() == WaystoneVisibility.GLOBAL)
                .isPresent());

        it.registerSimpleEffect(id("is_owner"), context
                -> context.entity() instanceof Player player
                && WaystoneRuleContext.getEffectiveWaystone(context)
                .flatMap(waystone -> waystone.getOwnerUid()
                        .filter(ownerUid -> ownerUid.equals(player.getGameProfile().id())))
                .isPresent());

        it.registerSimpleEffect(id("has_owner"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .map(waystone -> waystone.getOwnerUid().isPresent())
                .orElse(false));

        it.registerSimpleEffect(id("is_with_pets"), context
                -> context.entity() instanceof LivingEntity livingEntity
                && !WaystoneTeleportManager.findPets(livingEntity).isEmpty());

        it.registerSimpleEffect(id("is_with_passengers"), context
                -> !WaystoneTeleportManager.findPassengers(context.entity()).isEmpty());

        it.registerSimpleEffect(id("is_with_leashed"), context
                -> !WaystoneTeleportManager.findLeashedAnimals(context.entity()).isEmpty());

        it.registerSimpleEffect(id("is_warp_portal"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .filter(waystone -> waystone.getWaystoneKind().equals(WaystoneKinds.WARP_PORTAL))
                .isPresent());

        it.registerSimpleEffect(id("is_fleeting_memorial"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .filter(waystone -> waystone.getWaystoneKind().equals(WaystoneKinds.FLEETING_MEMORIAL))
                .isPresent());

        it.registerSimpleEffect(id("is_twinbound"), context
                -> WaystoneRuleContext.getEffectiveWaystone(context)
                .filter(waystone -> waystone.getWaystoneKind().equals(WaystoneKinds.TWINBOUND_FEATHER))
                .isPresent());

        for (final var sharestoneType : WaystoneKinds.SHARESTONES) {
            final Identifier sharestoneIdentifier = id("is_" + sharestoneType.getPath());
            it.registerSimpleEffect(sharestoneIdentifier, context
                    -> WaystoneRuleContext.getEffectiveWaystone(context)
                    .filter(waystone -> sharestoneType.equals(waystone.getWaystoneKind()))
                    .isPresent());
        }
    });

    public static final Identifier WARP_REQUIREMENTS_KEY = id("warp_requirements");
    public static final Identifier DISABLED_WARP_REQUIREMENTS_KEY = Identifier.fromNamespaceAndPath("disabled", WARP_REQUIREMENTS_KEY.getPath());
    public static final ShogiValue<WaystoneTeleportContext, List<?>> warpRequirements = scope.maybe(WARP_REQUIREMENTS_KEY, DefaultWarpRequirements::resolve).coerce(Coercion.LIST);
    public static final ShogiValue<ShogiContext, List<?>> afterWarpEffects = scope.maybe(id("after_warp_effects"), (ShogiContext context) -> {
        if (!WaystonesConfig.getActive().rules.enableModifiers) {
            return Either.left(Collections.emptyList());
        }

        if (!(context.entity() instanceof LivingEntity livingEntity)) {
            return Either.left(Collections.emptyList());
        }

        if (!(context.blockEntity() instanceof BlockEntity blockEntity)) {
            return Either.left(Collections.emptyList());
        }

        final var container = Balm.capabilities().getCapability(blockEntity, CommonCapabilities.CONTAINER);

        int fireSeconds = 0;
        int poisonSeconds = 0;
        int blindSeconds = 0;
        int featherFallSeconds = 0;
        int fireResistanceSeconds = 0;
        int witherSeconds = 0;
        int potency = 1;
        List<ItemStack> curativeItems = new ArrayList<>();
        if (container != null) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack itemStack = container.getItem(i);
                if (itemStack.is(ModItemTags.WARP_MODIFIERS_SETS_ON_FIRE)) {
                    fireSeconds += itemStack.getCount();
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_POISONS)) {
                    poisonSeconds += itemStack.getCount();
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_BLINDS)) {
                    blindSeconds += itemStack.getCount();
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_CURES)) {
                    curativeItems.add(itemStack);
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_AMPLIFIES)) {
                    potency = Math.min(4, potency + itemStack.getCount());
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_FEATHER_FALLS)) {
                    featherFallSeconds = Math.min(8, featherFallSeconds + itemStack.getCount());
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_RESISTS_FIRE)) {
                    fireResistanceSeconds = Math.min(8, fireResistanceSeconds + itemStack.getCount());
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_WITHERS)) {
                    witherSeconds += itemStack.getCount();
                }
            }
        }

        if (fireSeconds > 0) {
            livingEntity.setRemainingFireTicks(fireSeconds * 20);
        }
        if (poisonSeconds > 0) {
            livingEntity.addEffect(new MobEffectInstance(MobEffects.POISON, poisonSeconds * 20, potency));
        }
        if (blindSeconds > 0) {
            livingEntity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindSeconds * 20, potency));
        }
        if (featherFallSeconds > 0) {
            livingEntity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, featherFallSeconds * 20, potency));
        }
        if (fireResistanceSeconds > 0) {
            livingEntity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, fireResistanceSeconds * 20, potency));
        }
        if (witherSeconds > 0) {
            livingEntity.addEffect(new MobEffectInstance(MobEffects.WITHER, witherSeconds * 20, potency));
        }
        if (!curativeItems.isEmpty()) {
            livingEntity.removeAllEffects();
        }
        return Either.left(Collections.emptyList());
    }).coerce(Coercion.LIST);
    public static final ShogiValue<Entity, Integer> warpStoneUseTime = scope.intValue(id("warp_stone_use_time"), _ -> 32);
    public static final ShogiValue<WarpPlateBlockEntity, Float> warpPlateUseTimeMultiplier = scope.floatValue(id("warp_plate_use_time_multiplier"), (WarpPlateBlockEntity context) -> {
        final var container = context.getContainer();
        float useTimeMultiplier = 1f;
        if (container != null) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack itemStack = container.getItem(i);
                if (itemStack.is(ModItemTags.WARP_MODIFIERS_SPEEDS_UP_WARP_PLATE)) {
                    useTimeMultiplier -= 0.016f * itemStack.getCount();
                } else if (itemStack.is(ModItemTags.WARP_MODIFIERS_SLOWS_DOWN_WARP_PLATE)) {
                    useTimeMultiplier += 0.016f * itemStack.getCount();
                }
            }
        }
        return useTimeMultiplier;
    }).coerce(Coercion.FLOAT);

    public static final ShogiValue<WarpPlateBlockEntity, Integer> warpPlateUseTime = scope.intValue(id("warp_plate_use_time"), context -> (int) (Math.clamp(15 * warpPlateUseTimeMultiplier.getOrDefault(context), 1, 30)));
    public static final ShogiValue<Entity, Integer> scrollUseTime = scope.intValue(id("scroll_use_time"), _ -> 32);

    public static final ShogiValue<ShogiContext, Boolean> mayManageGlobalWaystones = scope.maybe(id("may_manage_global_waystones"), (ShogiContext context) -> {
        final var player = context.requirePlayer();
        final var config = WaystonesConfig.getActive();
        if (config.rules.allowEveryoneToManageGlobalWaystones) {
            return Either.left(true);
        }
        if (config.rules.defaultVisibility == WaystonesConfig.DefaultWaystoneVisibility.GLOBAL) {
            return Either.left(true);
        }
        if (!player.isCreative()) {
            return Either.right(Component.translatable("chat.waystones.only_creative_can_edit"));
        }
        return Either.left(true);
    }).coerce(Coercion.BOOLEAN);

    public static final ShogiValue<ShogiContext, Boolean> mayEdit = scope.maybe(id("may_edit"), (ShogiContext context) -> {
        final var player = context.requirePlayer();
        final var waystone = WaystoneRuleContext.getEffectiveWaystone(context).orElseThrow();
        if (waystone.hasOwner() && !waystone.isOwner(player)) {
            return Either.right(Component.translatable("chat.waystones.only_owner_can_edit"));
        }
        if (waystone.getVisibility() == WaystoneVisibility.GLOBAL) {
            final var manageGlobalResult = mayManageGlobalWaystones.get(context);
            if (manageGlobalResult.right().isPresent()) {
                return manageGlobalResult;
            }
        }
        return Either.left(true);
    }).coerce(Coercion.BOOLEAN);


    public static Path rulesPath() {
        return Balm.config().getConfigDir().toPath().resolve("waystones.rules.json");
    }

    public static JsonObject loadRawJson() throws IOException {
        return Files.exists(rulesPath()) ? JsonParser.parseString(Files.readString(rulesPath())).getAsJsonObject() : new JsonObject();
    }

    public static void enableCustomWarpRequirements() throws IOException {
        final var rules = loadRawJson();
        final var disabled = rules.remove(DISABLED_WARP_REQUIREMENTS_KEY.toString());
        if (disabled != null) {
            rules.add(WARP_REQUIREMENTS_KEY.toString(), disabled);
        } else {
            final var defaults = new JsonArray();
            createDefaultCustomWarpRequirements().forEach(defaults::add);
            rules.add(WARP_REQUIREMENTS_KEY.toString(), defaults);
        }
        save(rules);
    }

    public static void disableCustomWarpRequirements() throws IOException {
        final var rules = WaystonesRules.loadRawJson();
        final var requirements = rules.remove(WARP_REQUIREMENTS_KEY.toString());
        if (requirements != null) {
            rules.add(DISABLED_WARP_REQUIREMENTS_KEY.toString(), requirements);
            save(rules);
        }
    }

    public static DataResult<ShogiEffect<?>> validate(HolderLookup.Provider registries, String requirement) {
        return ShogiRuleParser.parse(scope, RegistryOps.create(JsonOps.INSTANCE, registries), requirement);
    }

    public static void save(JsonObject rules) throws IOException {
        Files.createDirectories(rulesPath().getParent());
        final var temporary = Files.createTempFile(rulesPath().getParent(), "waystones.rules", ".tmp");
        try {
            Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(rules) + "\n");
            Files.move(temporary, rulesPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public static List<String> loadRawCustomWarpRequirements() throws IOException {
        final var rules = loadRawJson();
        final var payload = rules.has(WARP_REQUIREMENTS_KEY.toString()) ? rules.get(WARP_REQUIREMENTS_KEY.toString()) : rules.get(DISABLED_WARP_REQUIREMENTS_KEY.toString());
        if (payload == null) {
            return createDefaultCustomWarpRequirements();
        }
        if (!payload.isJsonArray()) {
            return List.of(payload.getAsString());
        }
        final List<String> requirements = new ArrayList<>();
        for (final var expression : payload.getAsJsonArray()) {
            requirements.add(expression.getAsString());
        }
        return requirements;
    }

    public static void overwriteCustomWarpRequirements(List<String> requirements) throws IOException {
        final var rules = loadRawJson();
        final var payload = new JsonArray();
        requirements.forEach(payload::add);
        rules.add(WARP_REQUIREMENTS_KEY.toString(), payload);
        rules.remove(DISABLED_WARP_REQUIREMENTS_KEY.toString());
        save(rules);
    }

    private static List<String> createDefaultCustomWarpRequirements() {
        final var costs = WaystonesConfig.getActive().costs;
        final int maximum = Math.max(0, costs.maxXpCost);
        final int minimum = Math.clamp(costs.minXpCost, 0, maximum);
        final var requirements = new ArrayList<String>();
        final var experienceCondition = "any(source(is_waystone), is_warp_stone) + not(target(is_fleeting_memorial))";
        requirements.add(experienceCondition + " + not(is_interdimensional) -> xp_points_cost(clamp("
                + (costs.inverseXpCost ? maximum + " - " : "") + "$distance * " + Math.max(0, costs.xpCostPerBlock)
                + ", " + minimum + ", " + maximum + "))");
        requirements.add(experienceCondition + " + is_interdimensional -> xp_points_cost(" + Math.max(0, costs.dimensionalXpCost) + ")");
        if (costs.warpStoneUses > 0) {
            requirements.add("is_warp_stone -> damage_item(" + (int) Math.ceil(10000.0 / costs.warpStoneUses) + ")");
        }
        requirements.add("is_inventory_button -> cooldown_cost('inventory_button', '" + Math.max(0, costs.inventoryButtonCooldown) + "s')");
        return requirements;
    }
}
