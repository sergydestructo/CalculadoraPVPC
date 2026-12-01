package com.sergio.calculadorapvpc.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RelojConfig {

    public static final ZoneId ZONA_MADRID = ZoneId.of("Europe/Madrid");

    @Bean
    public Clock reloj() {
        return Clock.system(ZONA_MADRID);
    }
}
