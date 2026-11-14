package io.github.jhspetersson.packrat;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Gatherer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static io.github.jhspetersson.packrat.TestUtils.isOrderedSequence;
import static io.github.jhspetersson.packrat.TestUtils.isReverseOrderedSequence;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class IntoListTest {
    @Test
    void shuffleTest() {
        var before = new ArrayList<Integer>();
        IntStream.range(0, 100).forEach(before::add);

        assertTrue(isOrderedSequence(before));

        var after = before.stream().gather(Packrat.shuffle()).toList();

        assertFalse(isOrderedSequence(after));
    }

    @Test
    void parallelShuffleTest() {
        var size = 100000;
        var before = new ArrayList<Integer>();
        IntStream.range(0, size).forEach(before::add);

        assertTrue(isOrderedSequence(before));
        assertEquals(size, before.size());

        var after = before.parallelStream().gather(Packrat.shuffle()).toList();

        assertFalse(isOrderedSequence(after));
        assertEquals(size, after.size());
        assertEquals(size, Set.copyOf(after).size());
    }

    @Test
    void reverseTest() {
        var before = new ArrayList<Integer>();
        IntStream.range(0, 100).forEach(before::add);

        assertTrue(isOrderedSequence(before));

        var after = before.stream().gather(Packrat.reverse()).toList();

        assertTrue(isReverseOrderedSequence(after));
    }

    @Test
    void rotateTest() {
        var before = new ArrayList<Integer>();
        IntStream.range(0, 10).forEach(before::add);

        assertTrue(isOrderedSequence(before));

        var after = before.stream().gather(Packrat.rotate(3)).toList();

        assertEquals(List.of(7, 8, 9, 0, 1, 2, 3, 4, 5, 6), after);

        var after2 = before.stream().gather(Packrat.rotate(-4)).toList();

        assertEquals(List.of(4, 5, 6, 7, 8, 9, 0, 1, 2, 3), after2);
    }

    @Test
    void rotateLeftByMoreThanStreamSize() {
        var result = Stream.of(1, 2, 3).gather(Packrat.rotate(-4)).toList();
        assertEquals(List.of(2, 3, 1), result);
    }

    @Test
    void rotateLeftByStreamSizePlusTwo() {
        var result = Stream.of(1, 2, 3, 4, 5).gather(Packrat.rotate(-7)).toList();
        assertEquals(List.of(3, 4, 5, 1, 2), result);
    }

    @Test
    void reverseShouldNotRearrangeBuffer() {
        assertEquals(List.of(4, 3, 2, 1), finishUnmodifiable(Packrat.reverse(), List.of(1, 2, 3, 4)));
    }

    @Test
    void rotateRightShouldNotRearrangeBuffer() {
        assertEquals(List.of(3, 4, 1, 2), finishUnmodifiable(Packrat.rotate(2), List.of(1, 2, 3, 4)));
    }

    @Test
    void reverseEmptyTest() {
        assertEquals(List.of(), Stream.of().gather(Packrat.reverse()).toList());
    }

    @Test
    void reverseWithLimitTest() {
        var result = IntStream.range(0, 10).boxed().gather(Packrat.reverse()).limit(3).toList();
        assertEquals(List.of(9, 8, 7), result);
    }

    @Test
    void parallelReverseTest() {
        var result = IntStream.range(0, 100000).boxed().parallel().gather(Packrat.reverse()).toList();
        assertEquals(100000, result.size());
        assertTrue(isReverseOrderedSequence(result));
    }

    @Test
    void rotateRightEmptyTest() {
        assertEquals(List.of(), Stream.of().gather(Packrat.rotate(3)).toList());
    }

    @Test
    void rotateRightByMoreThanStreamSize() {
        var result = Stream.of(1, 2, 3).gather(Packrat.rotate(4)).toList();
        assertEquals(List.of(3, 1, 2), result);
    }

    @Test
    void rotateRightByStreamSize() {
        var result = Stream.of(1, 2, 3).gather(Packrat.rotate(3)).toList();
        assertEquals(List.of(1, 2, 3), result);
    }

    @Test
    void rotateRightWithLimitTest() {
        var result = IntStream.range(0, 10).boxed().gather(Packrat.rotate(3)).limit(4).toList();
        assertEquals(List.of(7, 8, 9, 0), result);
    }

    @Test
    void parallelRotateRightTest() {
        var result = IntStream.range(0, 100000).boxed().parallel().gather(Packrat.rotate(3)).toList();
        var expected = new ArrayList<Integer>();
        IntStream.range(0, 100000).forEach(expected::add);
        Collections.rotate(expected, 3);
        assertEquals(expected, result);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shuffleShouldNotRearrangeBufferBeyondEmittedElements() {
        var state = new ArrayList<Integer>();
        IntStream.range(0, 1000).forEach(state::add);
        var pushed = new ArrayList<Integer>();

        var finisher = ((Gatherer<Integer, List<Integer>, Integer>) (Gatherer<Integer, ?, Integer>) Packrat.<Integer>shuffle()).finisher();
        finisher.accept(state, element -> {
            pushed.add(element);
            return false;
        });

        assertEquals(1, pushed.size());
        assertTrue(IntStream.range(0, 1000).filter(i -> state.get(i) != i).count() <= 2);
    }

    @Test
    void shuffleShouldEmitEveryElementOnce() {
        var result = IntStream.range(0, 1000).boxed().gather(Packrat.shuffle()).toList();
        assertEquals(1000, result.size());
        assertEquals(1000, Set.copyOf(result).size());
    }

    @Test
    void shuffleWithLimitShouldEmitDistinctElements() {
        var result = IntStream.range(0, 1000).boxed().gather(Packrat.shuffle()).limit(10).toList();
        assertEquals(10, result.size());
        assertEquals(10, Set.copyOf(result).size());
    }

    @Test
    void shuffleEmptyTest() {
        assertEquals(List.of(), Stream.of().gather(Packrat.shuffle()).toList());
    }

    @Test
    void shuffleShouldProduceEveryPermutationEvenly() {
        var counts = new java.util.HashMap<List<Integer>, Integer>();
        for (var i = 0; i < 6000; i++) {
            counts.merge(Stream.of(1, 2, 3).gather(Packrat.shuffle()).toList(), 1, Integer::sum);
        }

        assertEquals(6, counts.size());
        assertTrue(counts.values().stream().allMatch(count -> count > 800 && count < 1200), counts.toString());
    }

    @SuppressWarnings("unchecked")
    private static List<Integer> finishUnmodifiable(Gatherer<Integer, ?, Integer> gatherer, List<Integer> buffer) {
        var result = new ArrayList<Integer>();
        var finisher = ((Gatherer<Integer, List<Integer>, Integer>) gatherer).finisher();
        finisher.accept(Collections.unmodifiableList(new ArrayList<>(buffer)), new Gatherer.Downstream<>() {
            @Override
            public boolean push(Integer element) {
                return result.add(element);
            }
        });
        return result;
    }
}
