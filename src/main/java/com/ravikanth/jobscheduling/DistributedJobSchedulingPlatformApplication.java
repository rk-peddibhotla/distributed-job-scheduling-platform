package com.ravikanth.jobscheduling;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableScheduling
public class DistributedJobSchedulingPlatformApplication {

	public static void main(String[] args) {
		SpringApplication.run(DistributedJobSchedulingPlatformApplication.class, args);
	}

}
