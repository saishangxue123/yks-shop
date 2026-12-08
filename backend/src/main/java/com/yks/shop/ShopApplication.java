package com.yks.shop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ShopApplication {

    public static void main(String[] args) {
        com.yks.shop.agent.DotEnvLoader.applyToSystemProperties();
        SpringApplication.run(ShopApplication.class, args);
    }
}
