package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.api.WorkerResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class WorkerService {

    private static final long HEARTBEAT_TIMEOUT_SECONDS = 30;

    private final WorkerRepository workerRepository;

    public WorkerService(WorkerRepository workerRepository) {
        this.workerRepository = workerRepository;
    }

    @Transactional
    public Worker register(String workerName, UUID workerId) {
        Worker worker = new Worker(workerId, workerName);

        return workerRepository.save(worker);
    }

    @Transactional
    public void updateHeartbeat(UUID workerId) {
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Worker not found: " + workerId
                ));

        worker.updateHeartbeat(Instant.now());
    }

    @Transactional(readOnly = true)
    public List<WorkerResponse> getWorkers() {
        Instant now = Instant.now();

        return workerRepository.findAll()
                .stream()
                .map(worker -> WorkerResponse.from(
                        worker,
                        now,
                        HEARTBEAT_TIMEOUT_SECONDS
                ))
                .toList();
    }
}