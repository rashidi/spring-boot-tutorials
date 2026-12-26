package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

interface DeadLetterRepository extends ListCrudRepository<DeadLetterEntry, Long> {

    List<DeadLetterEntry> findAllByOrderByIdAsc();

}
