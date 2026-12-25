package com.shahn.reminders.repo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * TODO Part 1: keep the items in the order they were saved, keyed by idOf.apply(item).
 * Saving a second item with the same id replaces the first one. findAll() returns a list the caller cannot change.
 * Example: Repository<Customer, String> customers = new InMemoryRepository<>(Customer::customerId);
 */
public class InMemoryRepository<T, ID> implements Repository<T, ID> {

    private final Function<T, ID> idOf;

    
    public InMemoryRepository(Function<T, ID> idOf) {
        this.idOf = idOf;
    }

    private final Map <ID,T> items = new LinkedHashMap<>();
    @Override
    public void save(T item) {

        ID id = idOf.apply(item);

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
