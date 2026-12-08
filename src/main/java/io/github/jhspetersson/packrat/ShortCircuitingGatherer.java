package io.github.jhspetersson.packrat;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Supplier;
import java.util.stream.Gatherer;

/**
 * A composed gatherer that keeps relaying downstream short-circuit signals to its first stage.
 * <p>The JDK composition ignores the {@code false} returned by a greedy stateful integrator on the right-hand side,
 * so a left-hand stage that pushes many elements per integration (like {@code flatMapIf}) never learns
 * that the downstream stopped accepting elements. Composing with non-greedy views of the following gatherers
 * preserves that signal, here and in every subsequent {@link #andThen(Gatherer)}.
 *
 * @param <T> input element type
 * @param <A> state type
 * @param <R> result element type
 * @author jhspetersson
 */
class ShortCircuitingGatherer<T, A, R> implements Gatherer<T, A, R> {
    private final Gatherer<T, A, R> delegate;

    private ShortCircuitingGatherer(Gatherer<T, A, R> delegate) {
        this.delegate = delegate;
    }

    static <T, A, R> Gatherer<T, ?, R> of(Gatherer<T, A, R> composed) {
        return new ShortCircuitingGatherer<>(composed);
    }

    /**
     * Returns a view of the gatherer whose integrator is not marked as greedy,
     * so that its short-circuit signal survives composition.
     */
    static <T, A, R> Gatherer<T, A, R> nonGreedy(Gatherer<T, A, R> gatherer) {
        Objects.requireNonNull(gatherer, "gatherer cannot be null");
        var integrator = gatherer.integrator();
        if (!(integrator instanceof Integrator.Greedy)) {
            return gatherer;
        }
        return Gatherer.of(
                gatherer.initializer(),
                Integrator.of((state, element, downstream) -> integrator.integrate(state, element, downstream)),
                gatherer.combiner(),
                gatherer.finisher());
    }

    @Override
    public Supplier<A> initializer() {
        return delegate.initializer();
    }

    @Override
    public Integrator<A, T, R> integrator() {
        return delegate.integrator();
    }

    @Override
    public BinaryOperator<A> combiner() {
        return delegate.combiner();
    }

    @Override
    public BiConsumer<A, Downstream<? super R>> finisher() {
        return delegate.finisher();
    }

    @Override
    public <RR> Gatherer<T, ?, RR> andThen(Gatherer<? super R, ?, ? extends RR> that) {
        return of(delegate.andThen(nonGreedy(that)));
    }
}
