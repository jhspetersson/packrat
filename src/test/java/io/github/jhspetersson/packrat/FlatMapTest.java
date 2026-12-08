package io.github.jhspetersson.packrat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Gatherer;
import java.util.stream.Gatherers;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class FlatMapTest {
    @Test
    void flatMapIfAcceptsMapperVariable() {
        Function<Integer, Stream<Integer>> mapper = i -> Stream.of(i, i * 10);
        Gatherer<Integer, ?, Integer> gatherer = Packrat.flatMapIf(mapper, i -> i % 2 == 0);

        var result = Stream.of(1, 2, 3).gather(gatherer).toList();

        assertEquals(List.of(1, 2, 20, 3), result);
    }

    @Test
    void flatMapIfAcceptsSupertypeMapperReturningSubtypeStream() {
        Function<Object, Stream<Integer>> mapper = _ -> Stream.of(10, 20);
        Gatherer<Number, ?, Number> gatherer = Packrat.flatMapIf(mapper, n -> n.intValue() == 2);

        var result = Stream.<Number>of(1.5, 2L, 3.5).gather(gatherer).toList();

        assertEquals(List.of(1.5, 10, 20, 3.5), result);
    }

    @Test
    public void nullMapperResultActsAsEmptyStream() {
        var result = Stream.of(1, 2, 3)
                .gather(Packrat.flatMapIf(_ -> null, e -> e % 2 == 0))
                .toList();

        assertEquals(List.of(1, 3), result);
    }

    @Test
    public void flatMapIfTest() {
        var strings = Stream.of("A", "B", "CDE", "FG", "H", "IJ", "KL", "M", "NOP");
        var result = strings.gather(Packrat.flatMapIf(s -> Arrays.stream(s.split("")), s -> s.length() >= 3)).toList();
        assertEquals(List.of("A", "B", "C", "D", "E", "FG", "H", "IJ", "KL", "M", "N", "O", "P"), result);
    }

    @Test
    public void emptyStreamTest() {
        var emptyStream = Stream.<String>empty();
        var result = emptyStream.gather(Packrat.flatMapIf(s -> Arrays.stream(s.split("")), s -> s.length() > 1)).toList();
        assertTrue(result.isEmpty(), "Result of empty stream should be empty");
    }

    @Test
    public void singleElementTest() {
        var singleElement = Stream.of("ABC");
        var result = singleElement.gather(Packrat.flatMapIf(s -> Arrays.stream(s.split("")), s -> s.length() > 1)).toList();
        assertEquals(List.of("A", "B", "C"), result, "Single multi-character element should be flattened");

        var singleCharElement = Stream.of("X");
        var resultSingleChar = singleCharElement.gather(Packrat.flatMapIf(s -> Arrays.stream(s.split("")), s -> s.length() > 1)).toList();
        assertEquals(List.of("X"), resultSingleChar, "Single character element should remain unchanged");
    }

    @Test
    public void alwaysTruePredicateTest() {
        var strings = Stream.of("AB", "CD", "EF");
        var result = strings.gather(Packrat.flatMapIf(s -> Arrays.stream(s.split("")), _ -> true)).toList();
        assertEquals(List.of("A", "B", "C", "D", "E", "F"), result, "With always true predicate, all elements should be flattened");
    }

    @Test
    public void alwaysFalsePredicateTest() {
        var strings = Stream.of("ABC", "DEF", "GHI");
        var result = strings.gather(Packrat.flatMapIf(s -> Arrays.stream(s.split("")), _ -> false)).toList();
        assertEquals(List.of("ABC", "DEF", "GHI"), result, "With always false predicate, no elements should be flattened");
    }

    @Test
    public void differentMapperTest() {
        var numbers = Stream.of(1, 2, 3, 4, 5);
        var result = numbers.gather(Packrat.flatMapIf(
            n -> Stream.of(n * 10, n * 100), 
            n -> n % 2 == 0
        )).toList();
        assertEquals(List.of(1, 20, 200, 3, 40, 400, 5), result, "Even numbers should be mapped to multiples");
    }

    @Test
    public void emptyResultTest() {
        var strings = Stream.of("A", "B", "C");

        var result = strings.gather(Packrat.flatMapIf(
                _ -> Stream.empty(),
            s -> s.equals("B")
        )).toList();

        assertEquals(List.of("A", "C"), result, 
            "When mapper returns empty stream, the element should be effectively removed");
    }

    @Test
    public void multipleElementsMapperTest() {
        var strings = Stream.of("A", "BB", "CCC");

        var result = strings.gather(Packrat.flatMapIf(
            s -> Stream.of(s, s.repeat(2)),
            s -> s.length() > 1
        )).toList();

        assertEquals(List.of("A", "BB", "BBBB", "CCC", "CCCCCC"), result,
            "Elements matching predicate should be duplicated with the mapper");
    }

    @Test
    public void nullChecksTest() {
        assertThrows(NullPointerException.class, () -> Packrat.flatMapIf(null, _ -> true), "Null mapper should throw NullPointerException");
        assertThrows(NullPointerException.class, () -> Packrat.flatMapIf(_ -> Stream.empty(), null), "Null predicate should throw NullPointerException");
    }

    @Test
    void flatMapIfShouldCloseStreams() {
        var closeCount = new AtomicInteger(0);

        Stream.of(1, 2, 3)
                .gather(Packrat.flatMapIf(
                        i -> Stream.of(i, i * 10).onClose(closeCount::incrementAndGet),
                        i -> true
                ))
                .toList();

        assertEquals(3, closeCount.get());
    }

    @Test
    public void resultElementTypeIsPreservedTest() {
        var result = Stream.of("ABC", "D")
                .gather(Packrat.flatMapIf(s -> Arrays.stream(s.split("")), s -> s.length() > 1))
                .map(String::toLowerCase)
                .toList();
        assertEquals(List.of("a", "b", "c", "d"), result);
    }

    @Test
    public void gathererTypeIsAssignableTest() {
        Gatherer<String, ?, String> gatherer =
                Packrat.flatMapIf(s -> Arrays.stream(s.split("")), s -> s.length() > 1);
        var result = Stream.of("ABC", "D").gather(gatherer).toList();
        assertEquals(List.of("A", "B", "C", "D"), result);
    }

    @Test
    void flatMapIfShouldShortCircuitNestedFlatMap() {
        var consumed = new AtomicInteger();

        var result = Stream.of(1, 2, 3)
                .gather(Packrat.flatMapIf(
                        i -> Stream.of(i).flatMap(_ -> IntStream.range(0, 1_000)
                                .peek(_ -> consumed.incrementAndGet())
                                .boxed()),
                        _ -> true
                ))
                .limit(1)
                .toList();

        assertEquals(List.of(0), result);
        assertEquals(1, consumed.get(), "Only the first nested element should be consumed");
    }

    @Test
    void flatMapIfShouldShortCircuitThroughGreedyStatefulGatherer() {
        var consumed = new AtomicInteger();

        var result = Stream.of(1, 2, 3)
                .gather(Packrat.flatMapIf(
                        _ -> Stream.iterate(0, i -> i + 1).peek(_ -> consumed.incrementAndGet()),
                        _ -> true
                ))
                .gather(Packrat.peekWithIndex((_, _) -> { }))
                .limit(1)
                .toList();

        assertEquals(List.of(0), result);
        assertEquals(1, consumed.get(), "Only the first inner element should be consumed");
    }

    @Test
    void flatMapIfShouldShortCircuitThroughJdkScan() {
        var consumed = new AtomicInteger();

        var result = Stream.of(1, 2, 3)
                .gather(Packrat.flatMapIf(
                        _ -> Stream.iterate(1, i -> i + 1).peek(_ -> consumed.incrementAndGet()),
                        _ -> true
                ))
                .gather(Gatherers.scan(() -> 0, Integer::sum))
                .limit(3)
                .toList();

        assertEquals(List.of(1, 3, 6), result);
        assertEquals(3, consumed.get());
    }

    @Test
    void flatMapIfShouldShortCircuitThroughChainOfGatherers() {
        var consumed = new AtomicInteger();
        Gatherer<Integer, ?, Integer> stateless = Gatherer.of(Gatherer.Integrator.ofGreedy((_, e, d) -> d.push(e * 2)));

        var result = Stream.of(1, 2, 3)
                .gather(Packrat.flatMapIf(
                        _ -> Stream.iterate(0, i -> i + 1).peek(_ -> consumed.incrementAndGet()),
                        _ -> true
                ))
                .gather(stateless)
                .gather(Packrat.peekWithIndex((_, _) -> { }))
                .gather(Gatherers.scan(() -> 0, Integer::sum))
                .limit(3)
                .toList();

        assertEquals(List.of(0, 2, 6), result);
        assertEquals(3, consumed.get());
    }

    @Test
    void flatMapIfAndThenShouldShortCircuit() {
        var consumed = new AtomicInteger();
        var indices = new ArrayList<Long>();

        var gatherer = Packrat.<Integer>flatMapIf(
                        _ -> Stream.iterate(0, i -> i + 1).peek(_ -> consumed.incrementAndGet()),
                        i -> i == 2)
                .andThen(Packrat.peekWithIndex((index, _) -> indices.add(index)));

        var result = Stream.of(1, 2, 3).gather(gatherer).limit(3).toList();

        assertEquals(List.of(1, 0, 1), result);
        assertEquals(List.of(0L, 1L, 2L), indices);
        assertEquals(2, consumed.get());
    }

    @Test
    void flatMapIfComposedWithGathererKeepsAllElements() {
        var input = IntStream.range(0, 1_000).boxed().toList();
        var expected = input.stream().flatMap(i -> i % 2 == 0 ? Stream.of(i, -i) : Stream.of(i)).toList();

        for (var parallel : new boolean[] { false, true }) {
            var stream = parallel ? input.parallelStream() : input.stream();
            var result = stream
                    .gather(Packrat.flatMapIf(i -> Stream.of(i, -i), i -> i % 2 == 0))
                    .gather(Packrat.peekWithIndex((_, _) -> { }))
                    .gather(Gatherers.windowFixed(3))
                    .flatMap(List::stream)
                    .toList();
            assertEquals(expected, result);
        }
    }

    @Test
    void flatMapIfShouldCloseStreamOnEarlyTermination() {
        var closeCount = new AtomicInteger(0);

        Stream.of(1, 2, 3)
                .gather(Packrat.flatMapIf(
                        i -> Stream.of(i, i * 10).onClose(closeCount::incrementAndGet),
                        i -> true
                ))
                .limit(1)
                .toList();

        assertEquals(1, closeCount.get());
    }
}
