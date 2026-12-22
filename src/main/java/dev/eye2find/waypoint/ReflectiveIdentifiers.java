package dev.eye2find.waypoint;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reflection helpers for map-mod APIs that are keyed by Minecraft's resource identifier.
 *
 * <p>Minecraft classes and methods are renamed by mappings and remapped to intermediary
 * names in production Fabric, so map-mod adapters must discover the identifier type from
 * the map mod's own unobfuscated method signatures instead of looking up a named
 * Minecraft class or invoking a named Minecraft method.
 */
public final class ReflectiveIdentifiers {
	private ReflectiveIdentifiers() {
	}

	/**
	 * Finds a public method with the given name and a single non-primitive, non-String
	 * parameter, such as Xaero's {@code get(ResourceLocation/Identifier)}.
	 */
	public static Method findKeyedGetter(Class<?> owner, String methodName) throws NoSuchMethodException {
		for (Method method : owner.getMethods()) {
			if (!method.getName().equals(methodName) || method.getParameterCount() != 1) {
				continue;
			}
			Class<?> parameter = method.getParameterTypes()[0];
			if (parameter != String.class && !parameter.isPrimitive()
					&& method.getReturnType() != void.class) {
				return method;
			}
		}
		throw new NoSuchMethodException(owner.getName() + "." + methodName + "(<resource identifier>)");
	}

	/**
	 * Creates a resource identifier from a namespace and path using whichever factory
	 * method or constructor the current Minecraft version exposes. Candidates are matched
	 * by signature only, never by mapped method name.
	 */
	public static Object create(Class<?> identifierClass, String namespace, String path)
			throws ReflectiveOperationException {
		for (Method method : identifierClass.getMethods()) {
			if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType() != identifierClass) {
				continue;
			}
			Class<?>[] parameters = method.getParameterTypes();
			if (parameters.length == 2 && parameters[0] == String.class && parameters[1] == String.class) {
				Object created = method.invoke(null, namespace, path);
				if (created != null) {
					return created;
				}
			}
		}
		for (Constructor<?> constructor : identifierClass.getConstructors()) {
			Class<?>[] parameters = constructor.getParameterTypes();
			if (parameters.length == 2 && parameters[0] == String.class && parameters[1] == String.class) {
				return constructor.newInstance(namespace, path);
			}
		}
		for (Method method : identifierClass.getMethods()) {
			if (!Modifier.isStatic(method.getModifiers()) || method.getReturnType() != identifierClass
					|| method.getParameterCount() != 1 || method.getParameterTypes()[0] != String.class) {
				continue;
			}
			Object created = method.invoke(null, namespace + ":" + path);
			if (created != null) {
				return created;
			}
		}
		throw new NoSuchMethodException("No resource identifier factory on " + identifierClass.getName());
	}

	/**
	 * Returns every identifier reachable from a value: either the value already is one
	 * (for example Xaero's dimension id on older versions), or it exposes public
	 * no-argument accessors returning one (such as {@code ResourceKey}). A resource key
	 * exposes both its registry and its location, and reflection does not guarantee
	 * accessor order, so callers that need a specific identifier must compare against
	 * the expected value instead of relying on the first accessor. Accessors are matched
	 * by return type so intermediary method names work unchanged.
	 */
	public static List<Object> identifiersOf(Class<?> identifierClass, Object value) {
		if (value == null) {
			return Collections.emptyList();
		}
		if (identifierClass.isInstance(value)) {
			return Collections.singletonList(value);
		}
		List<Object> identifiers = new ArrayList<>();
		for (Method method : value.getClass().getMethods()) {
			if (method.getParameterCount() != 0 || method.getReturnType() != identifierClass) {
				continue;
			}
			try {
				Object converted = method.invoke(value);
				if (converted != null) {
					identifiers.add(converted);
				}
			} catch (ReflectiveOperationException | RuntimeException ignored) {
				// Try another accessor if the mapped class exposes more than one.
			}
		}
		return identifiers;
	}
}
