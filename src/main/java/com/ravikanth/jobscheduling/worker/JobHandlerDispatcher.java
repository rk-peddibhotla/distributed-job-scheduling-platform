package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class JobHandlerDispatcher {

    private final Map<JobType, JobHandler> handlers;

    public JobHandlerDispatcher(List<JobHandler> jobHandlers) {
        this.handlers = new EnumMap<>(JobType.class);

        for (JobHandler handler : jobHandlers) {
            JobHandler previous = handlers.put(
                    handler.supportedType(),
                    handler
            );

            if (previous != null) {
                throw new IllegalStateException(
                        "Multiple handlers registered for job type: "
                                + handler.supportedType()
                );
            }
        }
    }

    public void execute(
            JobType jobType,
            Map<String, Object> payload
    ) throws Exception {

        JobHandler handler = handlers.get(jobType);

        if (handler == null) {
            throw new IllegalArgumentException(
                    "No handler registered for job type: " + jobType
            );
        }

        handler.execute(payload);
    }
}