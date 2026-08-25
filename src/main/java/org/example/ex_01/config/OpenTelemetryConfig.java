package org.example.ex_01.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import io.opentelemetry.semconv.ResourceAttributes;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Slf4j
@Configuration
public class OpenTelemetryConfig {

    @Value("${spring.application.name:rikkeipay-assistant}")
    private String serviceName;

    @Value("${management.opentelemetry.tracing.export.otlp.endpoint:${otel.exporter.otlp.endpoint:http://localhost:3000/api/public/otel/v1/traces}}")
    private String otlpEndpoint;

    @Value("${management.opentelemetry.tracing.export.otlp.headers.Authorization:${otel.exporter.otlp.headers.Authorization:Basic cGstbGYtNjJhMDRhMDctM2E0Ni00MzA5LWEzNmQtZTQ3NWRiN2VlOGU1OnNrLWxmLWNmNzM4YmM1LTRiYmMtNDk0ZC04NDQ3LWNkZTU4MDdkYzVjMw==}}")
    private String authHeader;

    @Value("${management.opentelemetry.tracing.export.otlp.headers.x-langfuse-ingestion-version:4}")
    private String ingestionVersion;

    @Value("${management.opentelemetry.tracing.export.max-queue-size:${otel.bsp.max-queue-size:2048}}")
    private int maxQueueSize;

    @Value("${management.opentelemetry.tracing.export.schedule-delay:${otel.bsp.schedule-delay:5s}}")
    private Duration scheduleDelay;

    @Value("${management.opentelemetry.tracing.export.max-batch-size:${otel.bsp.max-export-batch-size:512}}")
    private int maxBatchSize;

    @Value("${management.opentelemetry.tracing.export.timeout:${otel.bsp.export-timeout:30s}}")
    private Duration exportTimeout;

    @Value("${management.tracing.sampling.probability:1.0}")
    private double samplingProbability;

    @Bean
    public SpanExporter otlpHttpSpanExporter() {
        log.info("Khởi tạo OtlpHttpSpanExporter kết nối tới Langfuse OTLP endpoint: {}", otlpEndpoint);
        return OtlpHttpSpanExporter.builder()
                .setEndpoint(otlpEndpoint)
                .addHeader("Authorization", authHeader)
                .addHeader("x-langfuse-ingestion-version", ingestionVersion)
                .setTimeout(exportTimeout)
                .build();
    }

    @Bean
    public BatchSpanProcessor batchSpanProcessor(SpanExporter spanExporter) {
        log.info("Cấu hình BatchSpanProcessor (Non-blocking & Safe Queue Defense): " +
                        "[maxQueueSize={}, scheduleDelay={}, maxBatchSize={}, exportTimeout={}]",
                maxQueueSize, scheduleDelay, maxBatchSize, exportTimeout);

        return BatchSpanProcessor.builder(spanExporter)
                .setMaxQueueSize(maxQueueSize)
                .setScheduleDelay(scheduleDelay)
                .setMaxExportBatchSize(maxBatchSize)
                .setExporterTimeout(exportTimeout)
                .build();
    }

    @Bean
    public SdkTracerProvider sdkTracerProvider(BatchSpanProcessor batchSpanProcessor) {
        Resource serviceNameResource = Resource.getDefault().merge(
                Resource.create(Attributes.builder()
                        .put(ResourceAttributes.SERVICE_NAME, serviceName)
                        .put("environment", "production")
                        .put("system", "RikkeiPay Assistant")
                        .build())
        );

        Sampler sampler = samplingProbability >= 1.0 ? Sampler.alwaysOn() : 
                (samplingProbability <= 0.0 ? Sampler.alwaysOff() : Sampler.traceIdRatioBased(samplingProbability));

        return SdkTracerProvider.builder()
                .addSpanProcessor(batchSpanProcessor)
                .setResource(serviceNameResource)
                .setSampler(sampler)
                .build();
    }

    @Bean
    public OpenTelemetry openTelemetry(SdkTracerProvider sdkTracerProvider) {
        OpenTelemetrySdk openTelemetrySdk = OpenTelemetrySdk.builder()
                .setTracerProvider(sdkTracerProvider)
                .build();

        log.info("OpenTelemetry SDK đã được kích hoạt thành công cho dịch vụ: {}", serviceName);
        return openTelemetrySdk;
    }

    @Bean
    public Tracer tracer(OpenTelemetry openTelemetry) {
        return openTelemetry.getTracer("rikkeipay.assistant.tracer", "1.0.0");
    }
}
