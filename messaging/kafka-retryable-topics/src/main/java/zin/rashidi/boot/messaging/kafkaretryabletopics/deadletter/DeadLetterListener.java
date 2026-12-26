package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.messaging.kafkaretryabletopics.settlement.DeadLetterCapturedEvent;

@Component
class DeadLetterListener {

    private final DeadLetterRepository repository;

    DeadLetterListener(DeadLetterRepository repository) {
        this.repository = repository;
    }

    @EventListener
    void on(DeadLetterCapturedEvent event) {
        repository.save(new DeadLetterEntry(
                null,
                event.paymentId(),
                event.reference(),
                event.amount(),
                event.currency(),
                event.originalTopic(),
                event.exceptionType(),
                event.errorMessage(),
                DeadLetterStatus.OPEN,
                event.capturedAt(),
                null
        ));
    }

}
