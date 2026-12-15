package com.hotelhub.repository;

import com.hotelhub.events.CleaningTask;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CleaningTaskRepository {
    void add(CleaningTask task);
    void removePending(CleaningTask task);
    Optional<CleaningTask> findById(UUID id);
    List<CleaningTask> findAll();
}
