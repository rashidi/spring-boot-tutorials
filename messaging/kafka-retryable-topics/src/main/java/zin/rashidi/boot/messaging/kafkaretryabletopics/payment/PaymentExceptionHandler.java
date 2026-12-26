package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class PaymentExceptionHandler {

    private static final URI PAYMENT_NOT_FOUND_TYPE = URI.create("https://rashidi.zin.my/problems/payment-not-found");

    @ExceptionHandler(PaymentNotFoundException.class)
    ProblemDetail handlePaymentNotFound(PaymentNotFoundException ex) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setType(PAYMENT_NOT_FOUND_TYPE);
        problem.setTitle("Payment Not Found");
        return problem;
    }

}
