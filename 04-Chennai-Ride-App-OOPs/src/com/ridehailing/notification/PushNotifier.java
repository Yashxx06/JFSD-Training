package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.Objects;

public final class PushNotifier implements Notifier {

    private final NotificationLog log;

    public PushNotifier(NotificationLog log) {
        this.log = Objects.requireNonNull(log);
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        log.record("PUSH", recipient, event, message);
    }
}
