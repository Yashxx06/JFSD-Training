package com.ridehailing.service;

import com.ridehailing.model.user.Captain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class CaptainService {

    private final List<Captain> captains = new ArrayList<>();

    public Captain register(Captain captain) {
        captains.add(Objects.requireNonNull(captain, "Captain cannot be null"));
        return captain;
    }

    public List<Captain> getAll() {
        return Collections.unmodifiableList(captains);
    }

    public Captain findById(String id) {
        return captains.stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Captain not found: " + id));
    }
}
