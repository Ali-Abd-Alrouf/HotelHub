package com.hotelhub.repository;

import com.hotelhub.events.CleaningTask;
import com.hotelhub.events.CleaningTaskException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class InMemoryCleaningTaskRepository implements CleaningTaskRepository {
    private final Map<UUID, CleaningTask> tasks = new LinkedHashMap<>();

    @Override
    public void add(CleaningTask task) {
        tasks.putIfAbsent(task.getId(), task);
    }

    @Override
    public void removePending(CleaningTask task) {
        if (task.isCompleted() || !tasks.remove(task.getId(), task)) {
            throw new CleaningTaskException("Cannot remove completed or missing task " + task.getId());
        }
    }

    @Override
    public Optional<CleaningTask> findById(UUID id) {
        return Optional.ofNullable(tasks.get(id));
    }

    @Override
    public List<CleaningTask> findAll() {
        return List.copyOf(tasks.values());
    }
}
