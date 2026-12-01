package com.sergio.calculadorapvpc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CalculadoraPvpcApplication {

    public static void main(String[] args) {
        SpringApplication.run(CalculadoraPvpcApplication.class, args);
    }
}
