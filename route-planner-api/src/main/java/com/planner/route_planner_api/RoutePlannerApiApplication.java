package com.planner.route_planner_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableAsync 
@EnableScheduling     // runs @Scheduled methods, e.g. GpsRetentionJob
public class RoutePlannerApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(RoutePlannerApiApplication.class, args);
	}

}
