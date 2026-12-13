package com.supplierops.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parametri del seeder dimostrativo.
 *
 * <p>{@code seed} arriva da {@code SUPPLIEROPS_DEMO_SEED} (default {@code false}); {@code password}
 * arriva da {@code SUPPLIEROPS_DEMO_PASSWORD} ed è la password delle utenze finte pubblicate nel
 * README. Se la password non è impostata il seeder usa un valore dimostrativo noto: non protegge
 * dati reali, quindi non è un segreto da custodire.</p>
 *
 * @param seed se creare i dati dimostrativi all'avvio
 * @param password password comune delle utenze demo, oppure vuota per il valore predefinito
 */
@ConfigurationProperties(prefix = "supplierops.demo")
public record DemoSeedProperties(boolean seed, String password) {
}
