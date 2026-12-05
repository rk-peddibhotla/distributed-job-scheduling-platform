
package com.ravikanth.jobscheduling.worker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("worker")
public class WorkerRuntime implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(WorkerRuntime.class);

    private final WorkerService workerService;
    private final String workerName;
    private final UUID workerId = UUID.randomUUID();

    private volatile boolean registered = false;

    public WorkerRuntime(
            WorkerService workerService,
            @Value("${worker.name:worker}") String workerName
    ) {
        this.workerService = workerService;
        this.workerName = workerName;
    }

    @Override
    public void run(ApplicationArguments args) {
        workerService.register(workerName, workerId);

        registered = true;

        log.info(
                "WORKER_REGISTERED name={} id={}",
                workerName,
                workerId
        );
    }

    public UUID getWorkerId() {
        return workerId;
    }

    @Scheduled(fixedDelayString = "${worker.heartbeat.fixed-delay-ms:10000}")
    public void sendHeartbeat() {
        if (!registered) {
            return;
        }

        workerService.updateHeartbeat(workerId);

        log.debug(
                "WORKER_HEARTBEAT id={}",
                workerId
        );
    }
}
