package com.shahn.reminders.repo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Keeps items in the order they were saved, keyed by {@code idOf.apply(item)}.
 * Saving a second item with the same id replaces the first one. {@link #findAll()} returns an unmodifiable list.
 * Example: {@code Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);}
 */
public class InMemoryRepository<T, ID> implements Repository<T, ID> {

    private final Function<T, ID> idOf;
    private final Map<ID, T> items = new LinkedHashMap<>();

    public InMemoryRepository(Function<T, ID> idOf) {
        this.idOf = Objects.requireNonNull(idOf, "idOf must not be null");
    }

    @Override
    public void save(T item) {
        Objects.requireNonNull(item, "item must not be null");
        ID id = Objects.requireNonNull(idOf.apply(item), "item id must not be null");
        items.put(id, item);
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(items.get(id));
    }

    @Override
    public List<T> findAll() {
        return List.copyOf(items.values());
    }

    @Override
    public int size() {
        return items.size();
    }
}
