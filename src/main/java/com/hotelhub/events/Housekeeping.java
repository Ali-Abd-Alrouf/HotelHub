package com.hotelhub.events;

import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;
import com.hotelhub.repository.CleaningTaskRepository;
import com.hotelhub.repository.RoomRepository;

import java.util.List;
import java.util.UUID;

public final class Housekeeping implements BookingListener {
    private final RoomRepository rooms;
    private final CleaningTaskRepository tasks;

    public Housekeeping(RoomRepository rooms, CleaningTaskRepository tasks) {
        this.rooms = rooms;
        this.tasks = tasks;
    }

    @Override
    public void onEvent(BookingEvent event) {
        if (event.action() != BookingEvent.Action.CHECKED_OUT || tasks.findById(event.eventId()).isPresent()) {
            return;
        }
        Room room = registeredRoom(event.roomNumber());
        if (room.getStatus() != RoomStatus.DIRTY) {
            throw new CleaningTaskException("Expected dirty room " + event.roomNumber() + " after checkout");
        }
        tasks.add(new CleaningTask(event));
    }

    public List<CleaningTask> listTasks() {
        return tasks.findAll();
    }

    public List<CleaningTask> pendingTasks() {
        return tasks.findAll().stream().filter(task -> !task.isCompleted()).toList();
    }

    public CleaningTask findTask(UUID id) {
        return tasks.findById(id).orElseThrow(() -> new CleaningTaskException("Unknown cleaning task " + id));
    }

    public void withdrawCheckoutTask(UUID id, long bookingId, Room room) {
        CleaningTask task = findTask(id);
        if (task.getBookingId() != bookingId || registeredRoom(task.getRoomNumber()) != room
                || room.getStatus() != RoomStatus.DIRTY || task.isCompleted()) {
            throw new CleaningTaskException("Checkout no longer has a matching pending task for this room");
        }
        tasks.removePending(task);
    }

    public void completeTask(UUID id) {
        CleaningTask task = findTask(id);
        task.complete(registeredRoom(task.getRoomNumber()));
    }

    private Room registeredRoom(int number) {
        return rooms.findByNumber(number)
                .orElseThrow(() -> new CleaningTaskException("Unknown room " + number));
    }
}
