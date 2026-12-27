package net.blay09.mods.waystones.compat;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.event.MappingEvent;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import journeymap.api.v2.common.waypoint.Waypoint;
import journeymap.api.v2.common.waypoint.WaypointFactory;
import journeymap.api.v2.common.waypoint.WaypointGroup;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.waystones.Waystones;
import net.blay09.mods.waystones.api.IWaystone;
import net.blay09.mods.waystones.api.KnownWaystonesEvent;
import net.blay09.mods.waystones.api.WaystoneUpdateReceivedEvent;
import net.blay09.mods.waystones.config.WaystonesConfig;
import net.blay09.mods.waystones.config.WaystonesConfigData;
import net.minecraft.client.resources.language.I18n;

import java.util.*;

/**
 * JourneyMap 6 integration (API v2). {@link JourneyMapIntegration} still covers JourneyMap 5.
 */
@JourneyMapPlugin(apiVersion = "2.0.0")
public class JourneyMap2Integration implements IClientPlugin {

    private static final String GROUP_NAME = "Waystones";

    private IClientAPI api;
    private boolean journeyMapReady;
    private final List<Runnable> scheduledJobsWhenReady = new ArrayList<>();

    public JourneyMap2Integration() {
        Balm.getEvents().onEvent(KnownWaystonesEvent.class, this::onKnownWaystones);
        Balm.getEvents().onEvent(WaystoneUpdateReceivedEvent.class, this::onWaystoneUpdateReceived);
    }

    @Override
    public void initialize(IClientAPI clientApi) {
        api = clientApi;

        // This fires after all waypoints have been loaded
        ClientEventRegistry.MAPPING_EVENT.subscribe(Waystones.MOD_ID, this::onMappingEvent);
    }

    @Override
    public String getModId() {
        return Waystones.MOD_ID;
    }

    private void onMappingEvent(MappingEvent event) {
        if (event.getStage() == MappingEvent.Stage.MAPPING_STARTED) {
            journeyMapReady = true;
            scheduledJobsWhenReady.forEach(Runnable::run);
            scheduledJobsWhenReady.clear();
        } else if (event.getStage() == MappingEvent.Stage.MAPPING_STOPPED) {
            journeyMapReady = false;
        }
    }

    private void onKnownWaystones(KnownWaystonesEvent event) {
        if (shouldManageWaypoints()) {
            runWhenJourneyMapIsReady(() -> updateAllWaypoints(event.getWaystones()));
        }
    }

    private void onWaystoneUpdateReceived(WaystoneUpdateReceivedEvent event) {
        if (shouldManageWaypoints()) {
            runWhenJourneyMapIsReady(() -> updateWaypoint(event.getWaystone()));
        }
    }

    private static boolean shouldManageWaypoints() {
        WaystonesConfigData config = WaystonesConfig.getActive();
        if (config.compatibility.preferJourneyMapIntegration && Balm.isModLoaded("jmi")) {
            return false;
        }

        return config.compatibility.displayWaystonesOnJourneyMap;
    }

    private void runWhenJourneyMapIsReady(Runnable runnable) {
        if (journeyMapReady) {
            runnable.run();
        } else {
            scheduledJobsWhenReady.add(runnable);
        }
    }

    private void updateAllWaypoints(List<IWaystone> waystones) {
        final var stillExistingIds = new HashSet<String>();
        for (final var waystone : waystones) {
            stillExistingIds.add(waystone.getWaystoneUid().toString());
            updateWaypoint(waystone);
        }

        for (final var waypoint : List.copyOf(api.getWaypoints(Waystones.MOD_ID))) {
            if (!stillExistingIds.contains(waypoint.getCustomData(Waystones.MOD_ID))) {
                api.removeWaypoint(Waystones.MOD_ID, waypoint);
            }
        }
    }

    private Optional<? extends Waypoint> findWaypoint(String waystoneId) {
        return api.getWaypoints(Waystones.MOD_ID).stream()
                .filter(it -> waystoneId.equals(it.getCustomData(Waystones.MOD_ID)))
                .findFirst();
    }

    private void updateWaypoint(IWaystone waystone) {
        try {
            final var waystoneId = waystone.getWaystoneUid().toString();
            final var name = waystone.hasName() ? waystone.getName() : I18n.get("waystones.map.untitled_waystone");
            final var pos = waystone.getPos().above(2);
            final var oldWaypoint = findWaypoint(waystoneId);
            if (oldWaypoint.isPresent()) {
                final var waypoint = oldWaypoint.get();
                waypoint.setName(name);
                waypoint.setPos(pos.getX(), pos.getY(), pos.getZ());
                final var dimension = waystone.getDimension().location().toString();
                if (!waypoint.getDimensions().contains(dimension)) {
                    // The primary dimension alone does not change where the waypoint is shown
                    waypoint.setDimensions(List.of(dimension));
                }
                waypoint.setPrimaryDimension(waystone.getDimension());
                return;
            }

            final var waypoint = WaypointFactory.createWaypoint(Waystones.MOD_ID, pos, name, waystone.getDimension(), true);
            waypoint.setCustomData(Waystones.MOD_ID, waystoneId);
            api.addWaypoint(Waystones.MOD_ID, waypoint);

            final var group = getWaystoneGroup();
            group.setLocked(false);
            group.addWaypoint(waypoint);
            group.setLocked(true);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private WaypointGroup getWaystoneGroup() {
        return Optional.<WaypointGroup>ofNullable(api.getWaypointGroupByName(Waystones.MOD_ID, GROUP_NAME))
                .orElseGet(() -> {
                    final var group = WaypointFactory.createWaypointGroup(Waystones.MOD_ID, GROUP_NAME);
                    group.setLocked(true);
                    api.addWaypointGroup(group);
                    return group;
                });
    }

}
