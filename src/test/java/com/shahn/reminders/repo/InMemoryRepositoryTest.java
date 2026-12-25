package com.shahn.reminders.repo;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
 class InMemoryRepositoryTest {

    record Customer(String id , String name){}


    @Test
    void shouldSaveAndFindCustomer(){
        InMemoryRepository<Customer,String> repository =
        new InMemoryRepository<>(Customer::id);

        Customer customer = new Customer("C-1", "Mahmoud");

        repository.save(customer);

        assertEquals(Optional.of(customer), repository.findById("C-1"));
    }


    @Test
    void shouldReturnEmptyWhenCustomerNotFound(){
        InMemoryRepository<Customer,String> repository =
        new InMemoryRepository<>(Customer::id);

        assertEquals(Optional.empty(), repository.findById("C-999"));
    }

      @Test
    void shouldReturnAllCustomersInInsertionOrder(){
         InMemoryRepository<Customer,String> repository =
        new InMemoryRepository<>(Customer::id);

        Customer first = new Customer("C-1", "Mahmoud");
        Customer second = new Customer("C-2", "Ahmed");

        repository.save(first);
        repository.save(second);

        assertEquals(List.of(first,second), repository.findAll());
    }

    @Test
    void shouldReturnUnmodifiableList(){
        InMemoryRepository<Customer, String> repository =
                new InMemoryRepository<>(Customer::id);
                repository.save(new Customer("C-1", "Mahmoud"));

                List<Customer> customers = repository.findAll();

                assertThrows(UnsupportedOperationException.class,
                ()-> customers.add(new Customer("C-2", "Ahmed")));
    }
    @Test
    void shouldReplaceCustomerWithSameId() {
        InMemoryRepository<Customer, String> repository =
                new InMemoryRepository<>(Customer::id);

        Customer oldCustomer = new Customer("C-1", "Mahmoud");
        Customer newCustomer = new Customer("C-1", "Ahmed");

        repository.save(oldCustomer);
        repository.save(newCustomer);

        assertEquals(1, repository.size());
        assertEquals(Optional.of(newCustomer), repository.findById("C-1"));
    }

    @Test
    void shouldRejectNullKeyFunctionAndNullItem() {
        assertThrows(NullPointerException.class, () -> new InMemoryRepository<Customer, String>(null));

        InMemoryRepository<Customer, String> repository = new InMemoryRepository<>(Customer::id);
        assertThrows(NullPointerException.class, () -> repository.save(null));
        assertThrows(NullPointerException.class, () -> repository.save(new Customer(null, "No ID")));
    }
}
