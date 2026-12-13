package com.lostgifts.server;

import com.lostgifts.server.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class LostGiftsServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(LostGiftsServerApplication.class, args);
    }
}
