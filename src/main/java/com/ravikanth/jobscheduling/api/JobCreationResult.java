
package com.ravikanth.jobscheduling.api;

public record JobCreationResult(
        JobResponse job,
        boolean created
) {
}
