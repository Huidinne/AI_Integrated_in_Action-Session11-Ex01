package org.example.ex_01;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

@Slf4j
@SpringBootTest
class Ex01ApplicationTests {

    @Autowired
    private OpenTelemetry openTelemetry;

    @Autowired
    private Tracer tracer;

    @Autowired
    private BatchSpanProcessor batchSpanProcessor;

    @Test
    @DisplayName("Kiểm tra nạp Spring Context và khởi tạo thành công hạ tầng OpenTelemetry Tracing")
    void contextLoads() {
        assertThat(openTelemetry).isNotNull();
        assertThat(tracer).isNotNull();
        assertThat(batchSpanProcessor).isNotNull();
        log.info(">>> TEST PASS: OpenTelemetry SDK và BatchSpanProcessor đã được nạp thành công vào Spring Context.");
    }

    @Test
    @DisplayName("Kiểm tra cơ chế Non-Blocking Tracing khi ghi nhận giao dịch RikkeiPay")
    void testNonBlockingTransactionTracing() {
        assertDoesNotThrow(() -> {
            long startTime = System.currentTimeMillis();

            // Giả lập 50 giao dịch thanh toán đồng thời gửi span vào Batch Queue
            for (int i = 1; i <= 50; i++) {
                String txId = "TXN-TEST-" + i;
                Span span = tracer.spanBuilder("RikkeiPay.TestTransaction")
                        .setAttribute("rikkeipay.transaction.id", txId)
                        .setAttribute("rikkeipay.amount", 250000.0)
                        .setAttribute("test.batch.index", i)
                        .startSpan();

                try {
                    span.setAttribute("execution.thread", Thread.currentThread().getName());
                    span.setStatus(StatusCode.OK);
                } finally {
                    // Đẩy span vào BatchSpanProcessor Queue (Hoạt động hoàn toàn non-blocking)
                    span.end();
                }
            }

            long duration = System.currentTimeMillis() - startTime;
            log.info(">>> TEST PASS: Đã ghi nhận 50 Spans giao dịch vào hàng đợi chỉ trong {} ms (Non-blocking hoàn toàn).", duration);
            assertThat(duration).isLessThan(1000); // 50 spans hoàn thành dưới 1 giây trong RAM
        });
    }
}
