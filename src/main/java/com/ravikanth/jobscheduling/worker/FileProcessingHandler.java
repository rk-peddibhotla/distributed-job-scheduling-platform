package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobType;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class FileProcessingHandler implements JobHandler {

    @Override
    public JobType supportedType() {
        return JobType.FILE_PROCESSING;
    }

    @Override
    public void execute(Map<String, Object> payload) {
        String fileName = String.valueOf(payload.getOrDefault("fileName", "input.dat"));

        // Safe built-in operation for the demo platform.
        System.out.println("Processed file: " + fileName);
    }
}