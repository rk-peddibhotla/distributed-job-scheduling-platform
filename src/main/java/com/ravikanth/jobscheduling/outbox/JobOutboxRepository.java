package com.ravikanth.jobscheduling.outbox;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface JobOutboxRepository extends JpaRepository<JobOutbox, UUID> {

    List<JobOutbox> findTop50ByStatusOrderByCreatedAtAsc(
            JobOutbox.Status status
    );
}