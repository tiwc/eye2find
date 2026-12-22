package dev.eye2find.client.compat;

import dev.eye2find.waypoint.WaypointSink;
import dev.eye2find.waypoint.WaypointTarget;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Xaero's Minimap / World Map backend using Xaero's third-party waypoint container.
 *
 * <p>Xaero exposes no compile-time plugin API, so this adapter is reflective and every
 * call is guarded. It writes only under the {@code eye2find:stronghold} third-party
 * origin, leaving the player's own waypoint sets and every other mod's entries untouched.
 * Because third-party waypoints are transient in Xaero, they are reused as session map
 * markers and refreshed whenever Eye2Find publishes an estimate.
 */
public final class XaeroWaypointSink implements WaypointSink {
	private static final Logger LOGGER = LoggerFactory.getLogger("eye2find/xaero");
	private static final String ORIGIN_NAMESPACE = "eye2find";
	private static final String ORIGIN_PATH = "stronghold";
	private static final String ENTRY_ID = "stronghold";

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
			Object dimensionIdentifier = invoke(dimensionKey, "identifier");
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

		Class<?> identifierClass = Class.forName("net.minecraft.resources.Identifier");
		Object origin = identifierClass.getMethod("fromNamespaceAndPath", String.class, String.class)
				.invoke(null, ORIGIN_NAMESPACE, ORIGIN_PATH);
		Object thirdParty = thirdPartyManager.getClass().getMethod("get", identifierClass)
				.invoke(thirdPartyManager, origin);
		if (thirdParty == null) {
			return false;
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
				.invoke(thirdParty, ENTRY_ID, waypoint);
		return true;
	}

	private static Object invoke(Object target, String methodName) throws ReflectiveOperationException {
		Method method = target.getClass().getMethod(methodName);
		return method.invoke(target);
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static Object enumConstant(Class<?> enumClass, String name) {
		return Enum.valueOf((Class<? extends Enum>) enumClass, name);
	}
}
