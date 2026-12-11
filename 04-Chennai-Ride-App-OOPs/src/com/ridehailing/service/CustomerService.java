package com.ridehailing.service;

import com.ridehailing.model.user.Customer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class CustomerService {

    private final List<Customer> customers = new ArrayList<>();

    public Customer register(Customer customer) {
        customers.add(Objects.requireNonNull(customer, "Customer cannot be null"));
        return customer;
    }

    public List<Customer> getAll() {
        return Collections.unmodifiableList(customers);
    }

    public Customer findById(String id) {
        return customers.stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Customer not found: " + id));
    }
}
