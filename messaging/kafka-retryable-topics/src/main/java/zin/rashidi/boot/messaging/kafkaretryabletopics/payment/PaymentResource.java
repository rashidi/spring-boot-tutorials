package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
class PaymentResource {

    private final PaymentOperations paymentOperations;

    PaymentResource(PaymentOperations paymentOperations) {
        this.paymentOperations = paymentOperations;
    }

    @PostMapping
    ResponseEntity<PaymentRecord> submit(@Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.accepted().body(paymentOperations.submit(request));
    }

    @GetMapping("/{id}")
    PaymentRecord findById(@PathVariable Long id) {
        return paymentOperations.findById(id);
    }

}
