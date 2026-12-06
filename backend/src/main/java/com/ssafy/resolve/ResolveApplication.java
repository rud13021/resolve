package com.ssafy.resolve;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ResolveApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResolveApplication.class, args);
    }
}
