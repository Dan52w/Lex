package com.example.lexcloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * {@code @EnableScheduling}: revisión horaria de alertas de
 * vencimientos (AlertaVencimientoServiceImpl, 11-dic-2026). Es el
 * primer trabajo programado del proyecto; las purgas oportunistas
 * existentes no cambian.
 */
@SpringBootApplication
@EnableScheduling
public class LexCloudApplication {

    public static void main(String[] args) {
        SpringApplication.run(LexCloudApplication.class, args);
    }

}
