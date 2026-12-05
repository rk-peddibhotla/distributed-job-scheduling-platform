package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class JobHandlerDispatcherTests {

    @Test
    void dispatchesToRegisteredHandler() {

        JobHandler handler = new JobHandler() {

            @Override
            public JobType supportedType() {
                return JobType.REPORT_GENERATION;
            }

            @Override
            public void execute(Map<String, Object> payload) {
            }
        };

        JobHandlerDispatcher dispatcher =
                new JobHandlerDispatcher(List.of(handler));

        assertDoesNotThrow(() ->
                dispatcher.execute(
                        JobType.REPORT_GENERATION,
                        Map.of("reportName", "daily")
                )
        );
    }

    @Test
    void rejectsUnsupportedJobType() {

        JobHandler handler = new JobHandler() {

            @Override
            public JobType supportedType() {
                return JobType.REPORT_GENERATION;
            }

            @Override
            public void execute(Map<String, Object> payload) {
            }
        };

        JobHandlerDispatcher dispatcher =
                new JobHandlerDispatcher(List.of(handler));

        assertThrows(
                IllegalArgumentException.class,
                () -> dispatcher.execute(
                        JobType.WEBHOOK_DELIVERY,
                        Map.of()
                )
        );
    }

    @Test
    void rejectsDuplicateHandlersForSameType() {

        JobHandler first = new NoOpHandler(JobType.REPORT_GENERATION);
        JobHandler second = new NoOpHandler(JobType.REPORT_GENERATION);

        assertThrows(
                IllegalStateException.class,
                () -> new JobHandlerDispatcher(List.of(first, second))
        );
    }

    private static class NoOpHandler implements JobHandler {

        private final JobType type;

        private NoOpHandler(JobType type) {
            this.type = type;
        }

        @Override
        public JobType supportedType() {
            return type;
        }

        @Override
        public void execute(Map<String, Object> payload) {
        }
    }
}