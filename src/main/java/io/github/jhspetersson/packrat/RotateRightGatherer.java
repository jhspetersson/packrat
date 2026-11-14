package io.github.jhspetersson.packrat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Supplier;
import java.util.stream.Gatherer;

class RotateRightGatherer<T> implements Gatherer<T, List<T>, T> {
    private final int distance;

    RotateRightGatherer(int distance) {
        this.distance = distance;
    }

    @Override
    public Supplier<List<T>> initializer() {
        return ArrayList::new;
    }

    @Override
    public Integrator<List<T>, T, T> integrator() {
        return Integrator.ofGreedy((state, element, _) -> {
            state.add(element);
            return true;
        });
    }

    @Override
    public BinaryOperator<List<T>> combiner() {
        return (state, state2) -> {
            state.addAll(state2);
            return state;
        };
    }

    @Override
    public BiConsumer<List<T>, Downstream<? super T>> finisher() {
        return (state, downstream) -> {
            var size = state.size();
            if (size == 0) {
                return;
            }

            var start = (int) Math.floorMod(-(long) distance, (long) size);

            for (var i = start; i < size; i++) {
                if (!downstream.push(state.get(i))) {
                    return;
                }
            }
            for (var i = 0; i < start; i++) {
                if (!downstream.push(state.get(i))) {
                    return;
                }
            }
        };
    }
}
