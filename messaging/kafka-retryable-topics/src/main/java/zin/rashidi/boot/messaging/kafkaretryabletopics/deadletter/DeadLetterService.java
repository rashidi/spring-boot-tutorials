package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import zin.rashidi.boot.messaging.kafkaretryabletopics.payment.PaymentOperations;

@Service
class DeadLetterService implements DeadLetterOperations {

    private final DeadLetterRepository repository;
    private final PaymentOperations paymentOperations;

    DeadLetterService(DeadLetterRepository repository, PaymentOperations paymentOperations) {
        this.repository = repository;
        this.paymentOperations = paymentOperations;
    }

    @Override
    public List<DeadLetterSummary> findAll() {
        return repository.findAllByOrderByIdAsc().stream()
                .map(DeadLetterEntry::toSummary)
                .toList();
    }

    @Override
    public DeadLetterSummary replay(Long id) {
        var entry = repository.findById(id)
                .orElseThrow(() -> new DeadLetterNotFoundException(id));

        if (entry.status() == DeadLetterStatus.REPLAYED) {
            throw new DeadLetterAlreadyReplayedException(id);
        }

        var replayed = repository.save(entry.asReplayed(Instant.now()));
        paymentOperations.republishForReplay(entry.paymentId());
        return replayed.toSummary();
    }

}
