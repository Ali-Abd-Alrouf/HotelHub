package com.hotelhub.events;

@FunctionalInterface
public interface BookingListener {
    void onEvent(BookingEvent event);
}
