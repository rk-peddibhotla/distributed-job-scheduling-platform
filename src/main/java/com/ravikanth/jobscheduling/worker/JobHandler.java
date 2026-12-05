package com.ravikanth.jobscheduling.worker;

import com.ravikanth.jobscheduling.job.JobType;

import java.util.Map;

public interface JobHandler {

    JobType supportedType();

    void execute(Map<String, Object> payload) throws Exception;
}