package com.emirates.smartbadge.mobilebff;

import com.emirates.smartbadge.mobilebff.config.BffProfileProperties;
import com.emirates.smartbadge.mobilebff.config.GatewayProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableConfigurationProperties({BffProfileProperties.class, GatewayProperties.class})
public class SmartBadgeMobileBffApplication {
    public static void main(String[] args) {
        SpringApplication.run(SmartBadgeMobileBffApplication.class, args);
    }
}
