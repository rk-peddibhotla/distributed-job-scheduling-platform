package com.ravikanth.jobscheduling.api;

import com.ravikanth.jobscheduling.monitoring.JobEventService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Profile("control-plane")
@RestController
@RequestMapping("/api/events")
public class JobEventController {

    private final JobEventService jobEventService;

    public JobEventController(JobEventService jobEventService) {
        this.jobEventService = jobEventService;
    }

    @GetMapping
    public List<JobEventResponse> getRecentEvents(
            @RequestParam(defaultValue = "20") int limit
    ) {
        if (limit < 1 || limit > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limit must be between 1 and 100"
            );
        }

        return jobEventService.getRecentEvents(limit);
    }
}