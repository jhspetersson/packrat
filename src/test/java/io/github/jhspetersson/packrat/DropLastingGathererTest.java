package io.github.jhspetersson.packrat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Gatherer;
import java.util.stream.Stream;

import static io.github.jhspetersson.packrat.TestUtils.getEmployees;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DropLastingGathererTest {

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void shouldRetainMetadataForOnlyLastUniqueKeys(boolean dropAllOccurrences) {
        var gatherer = new DropLastingGatherer<Integer>(3, dropAllOccurrences, Function.identity());
        var state = gatherer.initializer().get();
        var integrator = gatherer.integrator();
        Gatherer.Downstream<Integer> downstream = _ -> true;
        var lastKeys = dropAllOccurrences ? state.lastKeys : state.lastIndexByKey.keySet();

        for (var i = 0; i < 10_000; i++) {
            assertTrue(integrator.integrate(state, i, downstream));
            assertEquals(Math.min(i + 1, 3), lastKeys.size());
        }

        assertEquals(List.of(9_997, 9_998, 9_999), List.copyOf(lastKeys));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void shouldSupportLongMaxValueCapacity(boolean dropAllOccurrences) {
        var result = Stream.of(1, 2, 1, 2)
                .gather(new DropLastingGatherer<>(Long.MAX_VALUE, dropAllOccurrences, Function.identity()))
                .toList();

        assertEquals(dropAllOccurrences ? List.of() : List.of(1, 2), result);
    }

    @Test
    public void dropLastUniqueShouldDropOnlyFinalOccurrencesWithNulls() {
        var result = Stream.of(null, 1, null, 2, null, 2, 2)
                .gather(Packrat.dropLastUnique(3))
                .toList();

        assertEquals(Arrays.asList(null, null, 2, 2), result);
    }

    @Test
    public void dropLastUniqueByShouldDropOnlyFinalOccurrencesWithNullKeys() {
        var result = Stream.of("a1", "n1", "a2", "b1", "a3", "b2", "b3")
                .gather(Packrat.dropLastUniqueBy(3, s -> s.startsWith("n") ? null : s.charAt(0)))
                .toList();

        assertEquals(List.of("a1", "a2", "b1", "b2"), result);
    }

    @ParameterizedTest
    @ValueSource(longs = {3, Long.MAX_VALUE})
    public void dropLastUniqueShouldDropAllDistinctElements(long n) {
        var result = Stream.of(1, 2, 3)
                .gather(Packrat.dropLastUnique(n))
                .toList();

        assertTrue(result.isEmpty());
    }

    @Test
    public void dropLastUniqueFinisherShouldStopWhenDownstreamRejects() {
        var gatherer = new DropLastingGatherer<Integer>(3, false, Function.identity());
        var state = gatherer.initializer().get();
        var integrator = gatherer.integrator();
        for (var element : List.of(1, 2, 3, 2, 3, 2)) {
            integrator.integrate(state, element, _ -> true);
        }

        var pushed = new ArrayList<Integer>();
        gatherer.finisher().accept(state, element -> {
            pushed.add(element);
            return false;
        });

        assertEquals(List.of(2), pushed);
    }

    @Test
    public void dropLastUniqueShouldHandleEvictedKeysReturning() {
        var result = Stream.of(1, 2, 1, 3, 2, 4)
                .gather(Packrat.dropLastUnique(2))
                .toList();

        assertEquals(List.of(1, 2, 1, 3), result);
    }

    @Test
    public void dropLastUniqueByShouldHandleEvictedNullKeysReturning() {
        var result = Stream.of("a1", "b1", "a2", "c1", "b2", "d1")
                .gather(Packrat.dropLastUniqueBy(2, s -> s.startsWith("b") ? null : s.charAt(0)))
                .toList();

        assertEquals(List.of("a1", "b1", "a2", "c1"), result);
    }

    @Test
    public void dropLastByShouldHandleEvictedNullKeysReturning() {
        var result = Stream.of("a1", "b1", "a2", "c1", "b2", "d1")
                .gather(Packrat.dropLastBy(2, s -> s.startsWith("b") ? null : s.charAt(0)))
                .toList();

        assertEquals(List.of("a1", "a2", "c1"), result);
    }

    @Test
    public void dropLastUniqueTest() {
        var result = Stream.of(1, 2, 3, 4, 5, 4, 1, 1, 1, 2, 2, 6)
                .gather(Packrat.dropLastUnique(3))
                .toList();

        assertEquals(List.of(1, 2, 3, 4, 5, 4, 1, 1, 2), result);
    }

    @Test
    public void dropLastUniqueSingleTest() {
        var result = Stream.of(1, 2, 3, 4)
                .gather(Packrat.dropLastUnique(1))
                .toList();

        assertEquals(List.of(1, 2, 3), result);
    }

    @Test
    public void dropLastUniqueOneShouldShortCircuitUnboundedStream() {
        var consumed = new AtomicInteger();

        var result = Stream.iterate(0, i -> i + 1)
                // Fail on overconsumption instead of hanging if short-circuiting regresses.
                .peek(_ -> assertTrue(consumed.incrementAndGet() <= 2, "Only two inputs should be consumed"))
                .gather(Packrat.dropLastUnique(1))
                .limit(1)
                .toList();

        assertEquals(List.of(0), result);
        assertEquals(2, consumed.get());
    }

    @Test
    public void dropLastUniqueByOneShouldShortCircuitUnboundedStream() {
        var consumed = new AtomicInteger();

        var result = Stream.iterate(0, i -> i + 1)
                .peek(_ -> assertTrue(consumed.incrementAndGet() <= 2, "Only two inputs should be consumed"))
                .gather(Packrat.dropLastUniqueBy(1, i -> i % 2))
                .limit(1)
                .toList();

        assertEquals(List.of(0), result);
        assertEquals(2, consumed.get());
    }

    @Test
    public void dropLastUniqueMoreThanUniqueCountTest() {
        var result = Stream.of(1, 2, 1, 2)
                .gather(Packrat.dropLastUnique(10))
                .toList();

        assertEquals(List.of(1, 2), result);
    }

    @Test
    public void dropLastUniqueZeroTest() {
        var result = Stream.of(1, 2, 3)
                .gather(Packrat.dropLastUnique(0))
                .toList();

        assertEquals(List.of(1, 2, 3), result);
    }

    @Test
    public void dropLastUniqueZeroShouldStreamLazily() {
        var result = org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(java.time.Duration.ofSeconds(2), () ->
                Stream.iterate(0, i -> i + 1).gather(Packrat.dropLastUnique(0)).limit(3).toList());

        assertEquals(List.of(0, 1, 2), result);
    }

    @Test
    public void dropLastByZeroShouldStreamLazily() {
        var result = org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(java.time.Duration.ofSeconds(2), () ->
                Stream.iterate(0, i -> i + 1).gather(Packrat.dropLastBy(0, Function.identity())).limit(3).toList());

        assertEquals(List.of(0, 1, 2), result);
    }

    @Test
    public void dropLastUniqueEmptyTest() {
        var result = Stream.<Integer>of()
                .gather(Packrat.dropLastUnique(3))
                .toList();

        assertTrue(result.isEmpty());
    }

    @Test
    public void dropLastUniqueByTest() {
        var result = getEmployees()
                .gather(Packrat.dropLastUniqueBy(3, Employee::age))
                .toList();

        assertEquals(List.of(
                new Employee("Ann Smith", 35),
                new Employee("Mark Bloom", 21)
        ), result);
    }

    @Test
    public void dropLastByShouldInvokeMapperOncePerElement() {
        var count = new java.util.concurrent.atomic.AtomicInteger();

        var result = Stream.of("a", "b", "c", "a", "b")
                .gather(Packrat.dropLastBy(1, s -> {
                    count.incrementAndGet();
                    return s;
                }))
                .toList();

        assertEquals(List.of("a", "c", "a"), result);
        assertEquals(5, count.get());
    }

    @Test
    public void dropLastUniqueByOneTest() {
        var result = getEmployees()
                .gather(Packrat.dropLastUniqueBy(1, Employee::age))
                .toList();

        assertEquals(List.of(
                new Employee("Ann Smith", 35),
                new Employee("John Rodgers", 40),
                new Employee("Mark Bloom", 21),
                new Employee("Rebecca Schneider", 24)
        ), result);
    }

    @Test
    public void dropLastByTest() {
        var result = Stream.of(1, 2, 3, 4, 5, 4, 1, 1, 1, 2, 2, 6)
                .gather(Packrat.dropLastBy(3, Function.identity()))
                .toList();

        assertEquals(List.of(3, 4, 5, 4), result);
    }

    @Test
    public void dropLastByEmployeeAgeTest() {
        var result = getEmployees()
                .gather(Packrat.dropLastBy(2, Employee::age))
                .toList();

        assertEquals(List.of(
                new Employee("Ann Smith", 35),
                new Employee("John Rodgers", 40)
        ), result);
    }

    @Test
    public void dropLastByZeroTest() {
        var result = Stream.of(1, 2, 3)
                .gather(Packrat.dropLastBy(0, Function.identity()))
                .toList();

        assertEquals(List.of(1, 2, 3), result);
    }

    @Test
    public void dropLastByMoreThanUniqueCountTest() {
        var result = Stream.of(1, 2, 1, 2)
                .gather(Packrat.dropLastBy(10, Function.identity()))
                .toList();

        assertTrue(result.isEmpty());
    }

    @Test
    public void negativeNThrows() {
        assertThrows(IllegalArgumentException.class, () -> Packrat.dropLastUnique(-1));
        assertThrows(IllegalArgumentException.class, () -> Packrat.dropLastUniqueBy(-1, Function.identity()));
        assertThrows(IllegalArgumentException.class, () -> Packrat.dropLastBy(-1, Function.identity()));
    }

    @Test
    public void nullMapperThrows() {
        assertThrows(NullPointerException.class, () -> Packrat.dropLastUniqueBy(1, null));
        assertThrows(NullPointerException.class, () -> Packrat.dropLastUniqueBy(3, null));
        assertThrows(NullPointerException.class, () -> Packrat.dropLastBy(3, null));
    }

    @Test
    public void dropLastUniqueShouldStreamLazily() {
        var consumed = new AtomicInteger();
        var result = Stream.iterate(0, i -> i + 1).limit(100_000)
                .peek(_ -> consumed.incrementAndGet())
                .gather(Packrat.dropLastUnique(2))
                .limit(1)
                .toList();

        assertEquals(List.of(0), result);
        assertEquals(3, consumed.get());
    }

    @Test
    public void dropLastUniqueByShouldShortCircuitUnboundedStream() {
        var result = org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(java.time.Duration.ofSeconds(2), () ->
                Stream.iterate(0, i -> i + 1).gather(Packrat.dropLastUniqueBy(3, i -> i / 2)).limit(4).toList());

        assertEquals(List.of(0, 1, 2, 3), result);
    }

    @Test
    public void dropLastUniqueShouldKeepBufferBoundedForDistinctElements() {
        var gatherer = new DropLastingGatherer<Integer>(3, false, Function.identity());
        var state = gatherer.initializer().get();
        var integrator = gatherer.integrator();

        for (var i = 0; i < 100_000; i++) {
            assertTrue(integrator.integrate(state, i, _ -> true));
            assertTrue(state.elements.size() <= 2 * 1024 + 3);
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 5, 50})
    public void dropLastUniqueLazyResultShouldMatchReference(long n) {
        var random = new java.util.Random(42);
        for (var round = 0; round < 200; round++) {
            var input = new ArrayList<Integer>();
            var size = random.nextInt(60);
            for (var i = 0; i < size; i++) {
                input.add(random.nextInt(8) == 0 ? null : random.nextInt(6));
            }

            // reference: drop the final occurrence of each of the last n unique elements
            var lastIndexByKey = new java.util.LinkedHashMap<Integer, Integer>();
            for (var i = 0; i < input.size(); i++) {
                lastIndexByKey.putLast(input.get(i), i);
            }
            var dropped = new java.util.HashSet<>(lastIndexByKey.sequencedValues().reversed().stream().limit(n).toList());
            var expected = new ArrayList<Integer>();
            for (var i = 0; i < input.size(); i++) {
                if (!dropped.contains(i)) {
                    expected.add(input.get(i));
                }
            }

            assertEquals(expected, input.stream().gather(new DropLastingGatherer<>(n, false, Function.identity())).toList());
            for (var limit = 0; limit <= expected.size(); limit++) {
                assertEquals(expected.subList(0, limit),
                        input.stream().gather(new DropLastingGatherer<>(n, false, Function.identity())).limit(limit).toList());
            }
        }
    }

    @Test
    public void dropLastUniqueShouldReplaceOversizedBufferAfterBacklogDrains() {
        var gatherer = new DropLastingGatherer<Integer>(2, false, Function.identity());
        var state = gatherer.initializer().get();
        var integrator = gatherer.integrator();
        var original = state.elements;
        var pushed = new AtomicInteger();
        Gatherer.Downstream<Integer> downstream = _ -> {
            pushed.incrementAndGet();
            return true;
        };

        integrator.integrate(state, 0, downstream);
        for (var i = 0; i < 1_000_000; i++) {
            integrator.integrate(state, 1, downstream);
        }
        assertEquals(0, pushed.get());
        assertEquals(1_000_001, state.elements.size());

        integrator.integrate(state, 2, downstream);

        assertEquals(1_000_000, pushed.get());
        assertTrue(state.elements.size() - state.head == 2);
        assertTrue(state.elements != original);

        var rest = new ArrayList<Integer>();
        integrator.integrate(state, 3, rest::add);
        integrator.integrate(state, 4, rest::add);
        gatherer.finisher().accept(state, rest::add);
        assertEquals(List.of(1, 2), rest);
    }

    @Test
    public void dropLastUniqueShouldReuseBufferInSteadyState() {
        var gatherer = new DropLastingGatherer<Integer>(3, false, Function.identity());
        var state = gatherer.initializer().get();
        var integrator = gatherer.integrator();
        var original = state.elements;

        for (var i = 0; i < 100_000; i++) {
            integrator.integrate(state, i, _ -> true);
        }

        assertTrue(state.elements == original);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void shouldNotAllocatePerInputForRecurringKeys(boolean dropAllOccurrences) {
        var gatherer = new DropLastingGatherer<Integer>(64, dropAllOccurrences, Function.identity());
        var state = gatherer.initializer().get();
        var integrator = gatherer.integrator();
        Gatherer.Downstream<Integer> downstream = _ -> true;
        var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        var thread = Thread.currentThread().threadId();

        for (var i = 0; i < 1_000_000; i++) {
            integrator.integrate(state, i & 63, downstream);
        }

        var before = threads.getThreadAllocatedBytes(thread);
        for (var i = 0; i < 200_000; i++) {
            integrator.integrate(state, i & 63, downstream);
        }
        var allocated = threads.getThreadAllocatedBytes(thread) - before;

        assertTrue(allocated < 1_000_000, "allocated " + allocated + " bytes");
    }
}
