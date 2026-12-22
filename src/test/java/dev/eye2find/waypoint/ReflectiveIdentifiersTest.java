package dev.eye2find.waypoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReflectiveIdentifiersTest {
	@Test
	void createsIdentifierThroughStaticFactoryEvenWhenMethodNameIsRemapped() throws Exception {
		Object created = ReflectiveIdentifiers.create(FactoryIdentifier.class, "eye2find", "stronghold");

		assertTrue(created instanceof FactoryIdentifier);
		assertEquals("eye2find:stronghold", created.toString());
	}

	@Test
	void createsIdentifierThroughConstructorWhenNoFactoryExists() throws Exception {
		Object created = ReflectiveIdentifiers.create(ConstructorIdentifier.class, "eye2find", "stronghold");

		assertTrue(created instanceof ConstructorIdentifier);
		assertEquals("eye2find:stronghold", created.toString());
	}

	@Test
	void createsIdentifierThroughSingleStringParserAsLastResort() throws Exception {
		Object created = ReflectiveIdentifiers.create(ParseIdentifier.class, "eye2find", "stronghold");

		assertTrue(created instanceof ParseIdentifier);
		assertEquals("eye2find:stronghold", created.toString());
	}

	@Test
	void returnsIdentifierItselfAndEveryKeyAccessorInsteadOfTrustingReflectionOrder() {
		FactoryIdentifier location = new FactoryIdentifier("minecraft:overworld");
		FakeDimensionKey key = new FakeDimensionKey(new FactoryIdentifier("minecraft:dimension"), location);

		assertEquals(List.of(location), ReflectiveIdentifiers.identifiersOf(FactoryIdentifier.class, location));
		List<Object> extracted = ReflectiveIdentifiers.identifiersOf(FactoryIdentifier.class, key);
		assertEquals(2, extracted.size());
		assertTrue(extracted.contains(key.method_41185()));
		assertTrue(extracted.contains(location));
		assertTrue(ReflectiveIdentifiers.identifiersOf(FactoryIdentifier.class, "minecraft:overworld").isEmpty());
		assertTrue(ReflectiveIdentifiers.identifiersOf(FactoryIdentifier.class, null).isEmpty());
	}

	@Test
	void findsKeyedGetterByParameterTypeInsteadOfMappedClassName() throws Exception {
		Method getter = ReflectiveIdentifiers.findKeyedGetter(FakeManager.class, "get");

		assertEquals(FactoryIdentifier.class, getter.getParameterTypes()[0]);
		Object origin = ReflectiveIdentifiers.create(getter.getParameterTypes()[0], "eye2find", "stronghold");
		FakeStore store = (FakeStore) getter.invoke(new FakeManager(), origin);
		assertSame(origin, store.origin);
	}

	@Test
	void reportsMissingKeyedGetter() {
		assertThrows(NoSuchMethodException.class,
				() -> ReflectiveIdentifiers.findKeyedGetter(StringOnlyManager.class, "get"));
	}

	public static final class FactoryIdentifier {
		private final String value;

		private FactoryIdentifier(String value) {
			this.value = value;
		}

		public static FactoryIdentifier method_1234(String namespace, String path) {
			return new FactoryIdentifier(namespace + ":" + path);
		}

		@Override
		public String toString() {
			return this.value;
		}
	}

	public static final class ConstructorIdentifier {
		private final String value;

		public ConstructorIdentifier(String namespace, String path) {
			this.value = namespace + ":" + path;
		}

		@Override
		public String toString() {
			return this.value;
		}
	}

	public static final class ParseIdentifier {
		private final String value;

		private ParseIdentifier(String value) {
			this.value = value;
		}

		public static ParseIdentifier method_77(String full) {
			return new ParseIdentifier(full);
		}

		@Override
		public String toString() {
			return this.value;
		}
	}

	public static final class FakeDimensionKey {
		private final FactoryIdentifier registry;
		private final FactoryIdentifier location;

		public FakeDimensionKey(FactoryIdentifier registry, FactoryIdentifier location) {
			this.registry = registry;
			this.location = location;
		}

		public FactoryIdentifier method_41185() {
			return this.registry;
		}

		public FactoryIdentifier method_29177() {
			return this.location;
		}
	}

	public static final class FakeManager {
		public FakeStore get(String ignored) {
			return null;
		}

		public FakeStore get(int ignored) {
			return null;
		}

		public FakeStore get(FactoryIdentifier origin) {
			return new FakeStore(origin);
		}
	}

	public static final class FakeStore {
		final FactoryIdentifier origin;

		FakeStore(FactoryIdentifier origin) {
			this.origin = origin;
		}
	}

	public static final class StringOnlyManager {
		public FakeStore get(String ignored) {
			return null;
		}
	}
}
