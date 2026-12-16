package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class NotificationLog {

    public record Entry(String channel, String recipientId, RideEvent event, String message) {
        @Override
        public String toString() {
            return "[" + channel + "] -> " + recipientId + " (" + event + "): " + message;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public void record(String channel, User recipient, RideEvent event, String message) {
        entries.add(new Entry(channel, recipient.getId(), event, message));
    }

    public List<Entry> getAll() {
        return Collections.unmodifiableList(entries);
    }

    public List<Entry> forUser(String userId) {
        return entries.stream()
                .filter(e -> e.recipientId().equals(userId))
                .toList();
    }
}
