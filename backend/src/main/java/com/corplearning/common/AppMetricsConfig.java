package com.corplearning.common;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppMetricsConfig {

    @Bean
    Counter ingestRecordsFailed(MeterRegistry registry) {
        return Counter.builder("ingest.records.failed").description("Ingestion records rejected").register(registry);
    }

    @Bean
    Timer riskBatchDuration(MeterRegistry registry) {
        return Timer.builder("risk.batch.duration").description("Risk evaluation batch duration").register(registry);
    }

    @Bean
    Counter riskAtRiskCount(MeterRegistry registry) {
        return Counter.builder("risk.at_risk.count").description("At-risk employees after batch").register(registry);
    }
}
