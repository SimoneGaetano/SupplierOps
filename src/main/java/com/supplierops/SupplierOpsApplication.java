package com.supplierops;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Punto di ingresso di SupplierOps.
 *
 * <p>{@code @SpringBootApplication} equivale a {@code @Configuration} + {@code @EnableAutoConfiguration}
 * + {@code @ComponentScan}: Boot scansiona {@code com.supplierops} e i suoi sottopackage, quindi ogni
 * modulo ({@code user}, {@code supplier}, ...) viene registrato automaticamente man mano che si aggiungono
 * componenti. Il monolite modulare non richiede configurazioni per modulo.</p>
 */
@SpringBootApplication
@EnableScheduling
public class SupplierOpsApplication {

    public static void main(String[] args) {
        SpringApplication.run(SupplierOpsApplication.class, args);
    }
}
