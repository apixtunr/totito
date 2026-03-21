package com.totito;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Clase main de la aplicación.
 * Arranca el backend, la API REST y los archivos estáticos del frontend.
 */
@SpringBootApplication
public class TotitoApplication {

    public static void main(String[] args) {
        SpringApplication.run(TotitoApplication.class, args);
    }
}
