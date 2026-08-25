package org.example.ex_01.controller;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class PaymentTransactionController {

    private final Tracer tracer;

    @PostMapping("/process")
    public ResponseEntity<Map<String, Object>> processTransaction(@RequestBody(required = false) Map<String, Object> request) {
        String txId = "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        double amount = request != null && request.containsKey("amount") ? 
                Double.parseDouble(request.get("amount").toString()) : 500000.0;
        String accountFrom = request != null && request.containsKey("from") ? 
                request.get("from").toString() : "ACC-10029384";
        String accountTo = request != null && request.containsKey("to") ? 
                request.get("to").toString() : "ACC-88992211";

        // Bắt đầu Trace Span cho giao dịch RikkeiPay
        Span parentSpan = tracer.spanBuilder("RikkeiPay.ProcessTransaction")
                .setAttribute("rikkeipay.transaction.id", txId)
                .setAttribute("rikkeipay.amount", amount)
                .setAttribute("rikkeipay.account.from", accountFrom)
                .setAttribute("rikkeipay.account.to", accountTo)
                .startSpan();

        try {
            log.info("Bắt đầu xử lý giao dịch {} từ {} đến {} số tiền: {}", txId, accountFrom, accountTo, amount);

            // Giả lập bước 1: Kiểm tra số dư & Anti-Fraud
            Span fraudCheckSpan = tracer.spanBuilder("RikkeiPay.AntiFraudCheck")
                    .setParent(io.opentelemetry.context.Context.current().with(parentSpan))
                    .startSpan();
            try {
                fraudCheckSpan.setAttribute("fraud.score", 0.02);
                fraudCheckSpan.setStatus(StatusCode.OK);
            } finally {
                fraudCheckSpan.end();
            }

            // Giả lập bước 2: Ghi sổ Core Banking
            Span coreBankingSpan = tracer.spanBuilder("RikkeiPay.CoreBankingTransfer")
                    .setParent(io.opentelemetry.context.Context.current().with(parentSpan))
                    .startSpan();
            try {
                coreBankingSpan.setAttribute("banking.status", "SUCCESS");
                coreBankingSpan.setStatus(StatusCode.OK);
            } finally {
                coreBankingSpan.end();
            }

            parentSpan.setStatus(StatusCode.OK);
            log.info("Giao dịch {} hoàn tất thành công. Span đã được đẩy vào BatchSpanProcessor Queue.", txId);

            return ResponseEntity.ok(Map.of(
                    "status", "SUCCESS",
                    "transactionId", txId,
                    "amount", amount,
                    "message", "Giao dịch thanh toán RikkeiPay thành công. Trace span đã được ghi nhận bất đồng bộ."
            ));
        } catch (Exception e) {
            parentSpan.recordException(e);
            parentSpan.setStatus(StatusCode.ERROR, e.getMessage());
            log.error("Lỗi khi xử lý giao dịch {}: {}", txId, e.getMessage());
            return ResponseEntity.internalServerError().body(Map.of("status", "FAILED", "error", e.getMessage()));
        } finally {
            // Kết thúc Span -> Đưa vào ArrayBlockingQueue của BatchSpanProcessor
            parentSpan.end();
        }
    }
}
