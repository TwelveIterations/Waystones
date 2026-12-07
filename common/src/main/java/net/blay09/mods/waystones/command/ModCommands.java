package net.blay09.mods.waystones.command;

import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.blay09.mods.balm.Balm;
import net.blay09.mods.balm.commands.BalmCommands;
import net.blay09.mods.waystones.Waystones;
import net.blay09.mods.waystones.api.*;
import net.blay09.mods.waystones.comparator.WaystoneComparators;
import net.blay09.mods.waystones.compat.shogi.ShogiIntegration;
import net.blay09.mods.waystones.compat.shogi.ShogiCommands;
import net.blay09.mods.waystones.config.rules.DefaultWarpRequirements;
import net.blay09.mods.waystones.core.PlayerWaystoneManager;
import net.blay09.mods.waystones.core.TwinboundFeatherTargets;
import net.blay09.mods.waystones.item.ModItems;
import net.blay09.mods.waystones.item.TwinboundFeatherItem;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;

import static net.blay09.mods.waystones.Waystones.id;
import static net.minecraft.commands.Commands.argument;

public class ModCommands {
    private static final SimpleCommandExceptionType ERROR_WAYSTONE_NOT_FOUND = new SimpleCommandExceptionType(Component.translatable(
            "commands.waystones.waystone_not_found"));

    private static final Identifier PERMISSION_WAYSTONES_ACTIVATE = Identifier.fromNamespaceAndPath(Waystones.MOD_ID, "command.waystones.activate");
    private static final Identifier PERMISSION_WAYSTONES_FORGET = Identifier.fromNamespaceAndPath(Waystones.MOD_ID, "command.waystones.forget");
    private static final Identifier PERMISSION_WAYSTONES_COUNT = Identifier.fromNamespaceAndPath(Waystones.MOD_ID, "command.waystones.count");
    private static final Identifier PERMISSION_WAYSTONES_PLACE = Identifier.fromNamespaceAndPath(Waystones.MOD_ID,"command.waystones.place");
    private static final Identifier PERMISSION_WAYSTONES_LIST = Identifier.fromNamespaceAndPath(Waystones.MOD_ID, "command.waystones.list");
    private static final Identifier PERMISSION_WAYSTONES_GUI = Identifier.fromNamespaceAndPath(Waystones.MOD_ID, "command.waystones.gui");
    private static final Identifier PERMISSION_WAYSTONES_TWINBOUND = Identifier.fromNamespaceAndPath(Waystones.MOD_ID, "command.waystones.twinbound");
    private static final Identifier PERMISSION_WAYSTONES_COOLDOWN = id("command.waystones.cooldown");

    public static void initialize(BalmCommands commands) {
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_COOLDOWN, Permissions.COMMANDS_GAMEMASTER);
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_ACTIVATE, Permissions.COMMANDS_GAMEMASTER);
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_FORGET, Permissions.COMMANDS_GAMEMASTER);
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_COUNT, Permissions.COMMANDS_GAMEMASTER);
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_PLACE, Permissions.COMMANDS_GAMEMASTER);
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_LIST, Permissions.COMMANDS_GAMEMASTER);
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_GUI, Permissions.COMMANDS_GAMEMASTER);
        BalmCommands.registerPermission(PERMISSION_WAYSTONES_TWINBOUND, Permissions.COMMANDS_GAMEMASTER);
        commands.register(dispatcher -> dispatcher.register(Commands.literal("waystones")
                // TODO .requires(BalmCommands.requireAnyPermission(PERMISSION_WAYSTONES_ACTIVATE, PERMISSION_WAYSTONES_FORGET, PERMISSION_WAYSTONES_COUNT, PERMISSION_WAYSTONES_LIST, PERMISSION_WAYSTONES_GUI, PERMISSION_WAYSTONES_PLACE, PERMISSION_WAYSTONES_TWINBOUND, PERMISSION_WAYSTONES_COOLDOWN))
                .then(Commands.literal("cooldown")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_COOLDOWN))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("targets", EntityArgument.players())
                                .then(Commands.literal("reset")
                                        .then(Commands.literal("all").executes(context -> {
                                            final var targets = EntityArgument.getPlayers(context, "targets");
                                            for (final var player : targets) {
                                                DefaultWarpRequirements.resetInventoryButtonCooldown(player);
                                                if (Balm.platform().isModLoaded("shogi")) {
                                                    ShogiIntegration.resetAllCooldowns(player);
                                                }
                                            }

                                            if (targets.size() == 1) {
                                                context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.cooldown.reset.all.success.single",
                                                        targets.iterator().next().getDisplayName()), true);
                                            } else {
                                                context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.cooldown.reset.all.success.multiple",
                                                        targets.size()), true);
                                            }
                                            return targets.size();
                                        }))
                                        .then(argument("identifier", StringArgument.word())
                                                .suggests(SuggestionProviders.serverOnly((server, context, builder) -> {
                                                    try {
                                                        final var targets = EntityArgument.getSuggestedEntities(server, context, "targets")
                                                                .filter(ServerPlayer.class::isInstance)
                                                                .map(ServerPlayer.class::cast)
                                                                .toList();
                                                        final var keys = new HashSet<String>();
                                                        keys.add(DefaultWarpRequirements.INVENTORY_BUTTON_COOLDOWN_ID.toString());
                                                        for (final var player : targets) {
                                                            if (Balm.platform().isModLoaded("shogi")) {
                                                                for (final var key : ShogiIntegration.getCooldownIds(player)) {
                                                                    keys.add(key.toString());
                                                                }
                                                            }
                                                        }
                                                        return SuggestionContext.suggest(keys, builder);
                                                    } catch (Exception e) {
                                                        return builder.buildFuture();
                                                    }
                                                }))
                                                .executes(context -> {
                                                    final var targets = EntityArgument.getPlayers(context, "targets");
                                                    final var identifierStr = StringArgument.getString(context, "identifier");
                                                    final var cooldownKey = Identifier.tryParse(identifierStr);
                                                    if (cooldownKey == null) {
                                                        context.getSource().sendFailure(Component.translatable("commands.waystones.cooldown.reset.invalid_identifier", identifierStr));
                                                        return 0;
                                                    }

                                                    for (final var player : targets) {
                                                        if (cooldownKey.equals(DefaultWarpRequirements.INVENTORY_BUTTON_COOLDOWN_ID)) {
                                                            DefaultWarpRequirements.resetInventoryButtonCooldown(player);
                                                        }
                                                        if (Balm.platform().isModLoaded("shogi")) {
                                                            ShogiIntegration.resetCooldown(player, cooldownKey);
                                                        }
                                                    }

                                                    if (targets.size() == 1) {
                                                        context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.cooldown.reset.success.single",
                                                                cooldownKey.toString(), targets.iterator().next().getDisplayName()), true);
                                                    } else {
                                                        context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.cooldown.reset.success.multiple",
                                                                cooldownKey.toString(), targets.size()), true);
                                                    }
                                                    return targets.size();
                                                })))))
                .then(Commands.literal("activate")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_ACTIVATE))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("targets", EntityArgument.players())
                                .then(argument("pos", BlockPosArgument.blockPos()).executes(context -> {
                                    final var targets = EntityArgument.getPlayers(context, "targets");
                                    final var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
                                    final var foundWaystone = WaystonesAPI.getWaystoneAt(context.getSource().getLevel(), pos);
                                    if (foundWaystone.isPresent()) {
                                        final var waystone = foundWaystone.get();
                                        for (final var player : targets) {
                                            WaystonesAPI.activateWaystone(player, waystone);
                                        }

                                        if (targets.size() == 1) {
                                            context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.activate.success.single",
                                                    waystone.getEffectiveName(), targets.iterator().next().getDisplayName()), true);
                                        } else {
                                            context.getSource()
                                                    .sendSuccess(() -> Component.translatable("commands.waystones.activate.success.multiple",
                                                            waystone.getEffectiveName(),
                                                            targets.size()), true);
                                        }
                                    } else {
                                        throw ERROR_WAYSTONE_NOT_FOUND.create();
                                    }
                                    return targets.size();
                                }))))
                .then(Commands.literal("forget")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_FORGET))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("targets", EntityArgument.players())
                                .then(argument("pos", BlockPosArgument.blockPos()).executes(context -> {
                                    final var targets = EntityArgument.getPlayers(context, "targets");
                                    final var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
                                    final var foundWaystone = WaystonesAPI.getWaystoneAt(context.getSource().getLevel(), pos);
                                    if (foundWaystone.isPresent()) {
                                        final var waystone = foundWaystone.get();
                                        for (final var player : targets) {
                                            WaystonesAPI.deactivateWaystone(player, waystone);
                                        }

                                        if (targets.size() == 1) {
                                            context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.forget.success.single",
                                                    waystone.getEffectiveName(), targets.iterator().next().getDisplayName()), true);
                                        } else {
                                            context.getSource()
                                                    .sendSuccess(() -> Component.translatable("commands.waystones.forget.success.multiple",
                                                            waystone.getEffectiveName(),
                                                            targets.size()), true);
                                        }
                                    } else {
                                        throw ERROR_WAYSTONE_NOT_FOUND.create();
                                    }
                                    return targets.size();
                                }))
                                .then(Commands.literal("all").executes(context -> {
                                    final var targets = EntityArgument.getPlayers(context, "targets");
                                    int totalDeactivated = 0;
                                    for (final var player : targets) {
                                        final var waystones = PlayerWaystoneManager.getActivatedWaystones(player);
                                        for (final var waystone : waystones) {
                                            WaystonesAPI.deactivateWaystone(player, waystone);
                                        }
                                        totalDeactivated += waystones.size();
                                    }

                                    if (targets.size() == 1) {
                                        context.getSource()
                                                .sendSuccess(() -> Component.translatable("commands.waystones.forget.all.success.single",
                                                        targets.iterator().next().getDisplayName()), true);
                                    } else {
                                        context.getSource()
                                                .sendSuccess(() -> Component.translatable("commands.waystones.forget.all.success.multiple",
                                                        targets.size()), true);
                                    }
                                    return totalDeactivated;
                                }))))

                .then(Commands.literal("place")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_PLACE))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("pos", BlockPosArgument.blockPos())
                                .then(argument("type", StringArgument.word())
                                        .suggests(SuggestionProviders.serverOnly((_, _, builder) -> SuggestionContext.suggest(
                                                WaystoneType.values()
                                                        .map(WaystoneType::identifier)
                                                        .map(id -> id.getNamespace().equals(Waystones.MOD_ID) ? id.getPath() : id.toString()),
                                                builder
                                        )))
                                        .then(argument("name", StringArgument.greedyString())
                                                .executes(context -> {
                                                    final var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
                                                    final var typeArg = StringArgument.getString(context, "type");
                                                    final var name = StringArgument.getString(context, "name");
                                                    final var level = context.getSource().getLevel();

                                                    Identifier typeId;
                                                    if (!typeArg.contains(":")) {
                                                        typeId = Identifier.fromNamespaceAndPath("waystones", typeArg);
                                                    } else {
                                                        typeId = Identifier.tryParse(typeArg);
                                                    }

                                                    final var type = typeId != null ? WaystoneType.get(typeId) : null;
                                                    if (type == null) {
                                                        context.getSource().sendFailure(Component.literal("Unknown waystone style: " + typeArg));
                                                        return 0;
                                                    }

                                                    WaystonesAPI.placeWaystone(level, pos, type).ifPresent(waystone -> ((MutableWaystone) waystone).setName(Component.literal(name)));
                                                    return 1;
                                                })))))
                .then(Commands.literal("count")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_COUNT))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("player", EntityArgument.player()).executes(new CountWaystonesCommand())))
                .then(Commands.literal("list")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_LIST))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("player", EntityArgument.player()).executes(ctx -> {
                                    final var caller = ctx.getSource().getPlayerOrException();
                                    final var target = ctx.getArgument("player", EntitySelector.class).findSinglePlayer(ctx.getSource());
                                    final var waystones = PlayerWaystoneManager.getActivatedWaystones(target)
                                            .stream()
                                            .filter(it -> it.isOwner(target))
                                            .sorted(WaystoneComparators.forAdminInspection(caller, target))
                                            .toList();
                                    ctx.getSource().sendSystemMessage(Component.translatable("commands.waystones.list.header", target.getScoreboardName()));
                                    for (var waystone : waystones) {
                                        ctx.getSource().sendSystemMessage(componentForWaystoneList(caller, target, waystone));
                                    }
                                    final var result = Component.translatable("commands.waystones.list.footer", waystones.size());
                                    ctx.getSource().sendSuccess(() -> result, false);
                                    return waystones.size();
                                })
                                .then(Commands.literal("all").executes(ctx -> {
                                    final var caller = ctx.getSource().getPlayerOrException();
                                    final var target = ctx.getArgument("player", EntitySelector.class).findSinglePlayer(ctx.getSource());
                                    final var waystones = PlayerWaystoneManager.getActivatedWaystones(target)
                                            .stream()
                                            .sorted(WaystoneComparators.forAdminInspection(caller, target))
                                            .toList();
                                    ctx.getSource().sendSystemMessage(Component.translatable("commands.waystones.list.all.header", target.getScoreboardName()));
                                    for (var waystone : waystones) {
                                        ctx.getSource().sendSystemMessage(componentForWaystoneList(caller, target, waystone));
                                    }
                                    final var ownedCount = waystones.stream().filter(it -> it.isOwner(target)).count();
                                    final var result = Component.translatable("commands.waystones.list.all.footer", waystones.size(), ownedCount);
                                    ctx.getSource().sendSuccess(() -> result, false);
                                    return waystones.size();
                                }))))
                .then(Commands.literal("gui")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_GUI))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("player", EntityArgument.player()).executes(new OpenPlayerWaystonesGuiCommand())))
                .then(Commands.literal("twinbound")
                        // TODO .requires(BalmCommands.requirePermission(PERMISSION_WAYSTONES_TWINBOUND))
                        .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                        .then(argument("first", EntityArgument.player())
                                .then(argument("second", EntityArgument.player())
                                        .executes(context -> {
                                            final var first = EntityArgument.getPlayer(context, "first");
                                            final var second = EntityArgument.getPlayer(context, "second");
                                            if (first == second) {
                                                context.getSource().sendFailure(Component.translatable("commands.waystones.twinbound.same_player"));
                                                return 0;
                                            }

                                            final var firstFeather = TwinboundFeatherTargets.findCarriedTwinboundFeather(first);
                                            final var secondFeather = TwinboundFeatherTargets.findCarriedTwinboundFeather(second);
                                            if (firstFeather.isEmpty() && first.getInventory().getFreeSlot() == -1) {
                                                context.getSource().sendFailure(Component.translatable("commands.waystones.twinbound.no_space", first.getDisplayName()));
                                                return 0;
                                            }
                                            if (secondFeather.isEmpty() && second.getInventory().getFreeSlot() == -1) {
                                                context.getSource().sendFailure(Component.translatable("commands.waystones.twinbound.no_space", second.getDisplayName()));
                                                return 0;
                                            }

                                            final var firstFeatherStack = firstFeather.orElseGet(() -> createTwinboundFeather(first));
                                            final var secondFeatherStack = secondFeather.orElseGet(() -> createTwinboundFeather(second));
                                            final var linked = TwinboundFeatherItem.becomeBesties(firstFeatherStack, secondFeatherStack);
                                            first.getInventory().setChanged();
                                            second.getInventory().setChanged();

                                            if (linked) {
                                                context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.twinbound.success",
                                                        first.getDisplayName(), second.getDisplayName()), true);
                                            } else {
                                                context.getSource().sendSuccess(() -> Component.translatable("commands.waystones.twinbound.already_linked",
                                                        first.getDisplayName(), second.getDisplayName()), false);
                                            }
                                            return linked ? 1 : 0;
                                        }))))
        ));

        if (Balm.platform().isModLoaded("shogi")) {
            commands.register(dispatcher -> dispatcher.register(Commands.literal("waystones").then(ShogiCommands.create())));
        }
    }

    private static ItemStack createTwinboundFeather(ServerPlayer player) {
        final var inventory = player.getInventory();
        final var itemStack = new ItemStack(ModItems.twinboundFeather.asItem());
        final var freeSlot = inventory.getFreeSlot();
        inventory.setItem(freeSlot, itemStack);
        return inventory.getItem(freeSlot);
    }

    private static Component componentForWaystoneList(ServerPlayer caller, ServerPlayer target, Waystone waystone) {
        final var waystoneDimensionId = waystone.getDimension().identifier();
        final var waystonePos = waystone.getPos();
        Component location;
        if (waystone.getDimension() != caller.level().dimension()) {
            location = Component.translatable("commands.waystones.list.in_dimension", waystoneDimensionId.toString());
        } else {
            final var distance = (int) caller.position().distanceTo(Vec3.atCenterOf(waystonePos));
            location = Component.translatable("commands.waystones.list.at_distance", distance);
        }

        final var suggestedCommand = String.format("/execute in %s run teleport %d %d %d",
                waystoneDimensionId,
                waystonePos.getX(),
                waystonePos.getY(),
                waystonePos.getZ());

        final var coordinates = Component.translatable("commands.waystones.list.coordinates", waystonePos.getX(), waystonePos.getY(), waystonePos.getZ())
                .withStyle(ChatFormatting.YELLOW)
                .withStyle(Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand(suggestedCommand)));

        final var waystoneName = PlayerWaystoneManager.getPlayerDecoratedWaystone(target, waystone).getEffectiveName().copy()
                .withStyle(ChatFormatting.GREEN)
                .withStyle(Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand(suggestedCommand)));

        final var entryKey = waystone.isOwner(target) ? "commands.waystones.list.entry.owned" : "commands.waystones.list.entry.activated";
        return Component.translatable(entryKey, location, coordinates, waystoneName);
    }
}
