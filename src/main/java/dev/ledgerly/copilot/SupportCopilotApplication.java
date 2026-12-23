package dev.ledgerly.copilot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableAsync
public class SupportCopilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(SupportCopilotApplication.class, args);
    }
}
