package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobType;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class WebhookDeliveryHandler implements JobHandler {

    @Override
    public JobType supportedType() {
        return JobType.WEBHOOK_DELIVERY;
    }

    @Override
    public void execute(Map<String, Object> payload) {
        String destination = String.valueOf(
                payload.getOrDefault("destination", "http://example.local/webhook")
        );

        // Intentionally no real external HTTP call yet.
        // This keeps execution deterministic and safe for tests.
        System.out.println("Delivered webhook to: " + destination);
    }
}