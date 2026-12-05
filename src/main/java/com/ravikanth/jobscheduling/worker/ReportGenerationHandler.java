package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobType;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ReportGenerationHandler implements JobHandler {

    @Override
    public JobType supportedType() {
        return JobType.REPORT_GENERATION;
    }

    @Override
    public void execute(Map<String, Object> payload) {
        Object value = payload.get("reportName");

        if (!(value instanceof String reportName)
                || reportName.isBlank()) {
            throw new IllegalArgumentException(
                    "reportName is required");
        }

        // Safe built-in operation for the demo platform.
        System.out.println("Generated report: " + reportName);
    }
}
