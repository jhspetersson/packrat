package io.github.jhspetersson.packrat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Supplier;
import java.util.stream.Gatherer;

class ShuffleGatherer<T> implements Gatherer<T, List<T>, T> {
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
            var random = ThreadLocalRandom.current();
            for (var i = state.size() - 1; i >= 0; i--) {
                var j = random.nextInt(i + 1);
                var element = state.get(j);
                state.set(j, state.get(i));
                if (!downstream.push(element)) {
                    return;
                }
            }
        };
    }
}
