package dev.eye2find.client.compat;

import dev.eye2find.waypoint.StrongholdWaypointTracker;
import dev.eye2find.waypoint.WaypointMatcher;
import dev.eye2find.waypoint.WaypointSink;
import dev.eye2find.waypoint.WaypointTarget;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Xaero's Minimap / World Map backend using Xaero's third-party waypoint container.
 *
 * <p>Xaero exposes no compile-time plugin API, so this adapter is reflective and every
 * call is guarded. It writes only under the {@code eye2find:stronghold} third-party
 * origin, leaving the player's own waypoint sets and every other mod's entries untouched.
 * Each distinct stronghold gets its own entry id; when the player deletes an entry, the
 * next publish adds it back.
 */
public final class XaeroWaypointSink implements WaypointSink {
	private static final Logger LOGGER = LoggerFactory.getLogger("eye2find/xaero");
	private static final String ORIGIN_NAMESPACE = "eye2find";
	private static final String ORIGIN_PATH = "stronghold";

	private volatile boolean failureLogged;

	@Override
	public String id() {
		return "xaerominimap";
	}

	@Override
	public String displayName() {
		return "Xaero's Minimap";
	}

	@Override
	public boolean publish(WaypointTarget target) {
		FabricLoader loader = FabricLoader.getInstance();
		if (!loader.isModLoaded("xaerominimap") && !loader.isModLoaded("xaeroworldmap")) {
			return false;
		}
		try {
			return this.publishReflect(target);
		} catch (ClassNotFoundException exception) {
			LOGGER.debug("Xaero waypoint classes are not available", exception);
			return false;
		} catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
			if (!this.failureLogged) {
				this.failureLogged = true;
				LOGGER.warn("Xaero rejected an Eye2Find waypoint update; continuing without Xaero waypoints",
						exception);
			} else {
				LOGGER.debug("Xaero rejected an Eye2Find waypoint update", exception);
			}
			return false;
		}
	}

	private boolean publishReflect(WaypointTarget target) throws ReflectiveOperationException {
		Class<?> builtInModules = Class.forName("xaero.hud.minimap.BuiltInHudModules");
		Object minimapModule = builtInModules.getField("MINIMAP").get(null);
		if (minimapModule == null) {
			return false;
		}
		Object session = invoke(minimapModule, "getCurrentSession");
		if (session == null) {
			return false;
		}
		Object worldManager = invoke(session, "getWorldManager");
		if (worldManager == null) {
			return false;
		}
		Object world = invoke(worldManager, "getCurrentWorld");
		if (world == null) {
			return false;
		}

		// Only publish into the currently displayed dimension; Eye2Find's target carries
		// the dimension of the accepted throws.
		Object dimensionKey = invoke(world, "getDimId");
		if (dimensionKey != null) {
			Object dimensionIdentifier = resourceLocation(dimensionKey);
			if (dimensionIdentifier != null && !target.dimensionId().equals(dimensionIdentifier.toString())) {
				return false;
			}
		}

		Object container = invoke(world, "getContainer");
		if (container == null) {
			return false;
		}
		Object thirdPartyManager = invoke(container, "getThirdPartyWaypointManager");
		if (thirdPartyManager == null) {
			return false;
		}

		Class<?> identifierClass = identifierClass();
		Object origin;
		try {
			origin = identifierClass.getMethod("fromNamespaceAndPath", String.class, String.class)
					.invoke(null, ORIGIN_NAMESPACE, ORIGIN_PATH);
		} catch (NoSuchMethodException ignored) {
			origin = identifierClass.getConstructor(String.class, String.class)
					.newInstance(ORIGIN_NAMESPACE, ORIGIN_PATH);
		}
		Object thirdParty = thirdPartyManager.getClass().getMethod("get", identifierClass)
				.invoke(thirdPartyManager, origin);
		if (thirdParty == null) {
			return false;
		}

		// Find entries that belong to the same stronghold (same id or within the merge
		// radius). Only entries under Eye2Find's own origin are visible here.
		List<String> matchedIds = new ArrayList<>();
		String entryId = StrongholdWaypointTracker.entryId(target.id());
		Object waypointsObject = invoke(thirdParty, "getWaypoints");
		Map<?, ?> existing = waypointsObject instanceof Map ? (Map<?, ?>) waypointsObject
				: Collections.emptyMap();
		for (Map.Entry<?, ?> entry : existing.entrySet()) {
			if (!(entry.getKey() instanceof String) || entry.getValue() == null) {
				continue;
			}
			String existingId = (String) entry.getKey();
			Object waypoint = entry.getValue();
			int x = ((Number) invoke(waypoint, "getX")).intValue();
			int z = ((Number) invoke(waypoint, "getZ")).intValue();
			if (WaypointMatcher.matches(existingId, null, x, z, target)) {
				matchedIds.add(existingId);
				if (existingId.equals(entryId)) {
					entryId = existingId;
				}
			}
		}
		Method removeMethod = thirdParty.getClass().getMethod("remove", String.class);
		for (String matchedId : matchedIds) {
			removeMethod.invoke(thirdParty, matchedId);
		}

		Class<?> waypointClass = Class.forName("xaero.common.minimap.waypoints.Waypoint");
		Class<?> colorClass = Class.forName("xaero.hud.minimap.waypoint.WaypointColor");
		Class<?> purposeClass = Class.forName("xaero.hud.minimap.waypoint.WaypointPurpose");
		Object color = enumConstant(colorClass, "GOLD");
		Object purpose = enumConstant(purposeClass, "NORMAL");

		Constructor<?> constructor = waypointClass.getConstructor(
				int.class, int.class, int.class, String.class, String.class,
				colorClass, purposeClass, boolean.class, boolean.class);
		// temporary=false keeps the marker while the search context lives; yIncluded=false
		// because Eyes of Ender do not reveal the stronghold's Y coordinate.
		Object waypoint = constructor.newInstance(
				target.x(), target.y(), target.z(), target.name(), target.symbol(),
				color, purpose, Boolean.FALSE, Boolean.FALSE);
		thirdParty.getClass().getMethod("add", String.class, waypointClass)
				.invoke(thirdParty, entryId, waypoint);
		return true;
	}

	private static Object invoke(Object target, String methodName) throws ReflectiveOperationException {
		Method method = target.getClass().getMethod(methodName);
		return method.invoke(target);
	}

	private static Class<?> identifierClass() throws ClassNotFoundException {
		try {
			return Class.forName("net.minecraft.resources.Identifier");
		} catch (ClassNotFoundException ignored) {
			return Class.forName("net.minecraft.resources.ResourceLocation");
		}
	}

	private static Object resourceLocation(Object resourceKey) {
		for (String methodName : new String[] {"identifier", "location"}) {
			try {
				return invoke(resourceKey, methodName);
			} catch (NoSuchMethodException ignored) {
				// Try the other mapping name.
			} catch (ReflectiveOperationException | RuntimeException exception) {
				return null;
			}
		}
		return null;
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static Object enumConstant(Class<?> enumClass, String name) {
		return Enum.valueOf((Class<? extends Enum>) enumClass, name);
	}
}
