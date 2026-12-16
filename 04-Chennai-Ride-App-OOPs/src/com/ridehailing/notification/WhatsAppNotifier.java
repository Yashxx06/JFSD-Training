package com.ridehailing.notification;

import com.ridehailing.model.user.User;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public final class WhatsAppNotifier implements Notifier {

    private static final Set<RideEvent> WHATSAPP_EVENTS = EnumSet.of(
            RideEvent.CAPTAIN_ASSIGNED,
            RideEvent.RIDE_COMPLETED,
            RideEvent.PAYMENT_SUCCESS
    );

    private final NotificationLog log;

    public WhatsAppNotifier(NotificationLog log) {
        this.log = Objects.requireNonNull(log);
    }

    @Override
    public boolean handles(RideEvent event) {
        return WHATSAPP_EVENTS.contains(event);
    }

    @Override
    public void notify(User recipient, RideEvent event, String message) {
        if (handles(event)) {
            log.record("WHATSAPP", recipient, event, message);
        }
    }
}
