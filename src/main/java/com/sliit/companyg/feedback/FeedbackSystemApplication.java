package com.sliit.companyg.feedback;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FeedbackSystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(FeedbackSystemApplication.class, args);
    }
}