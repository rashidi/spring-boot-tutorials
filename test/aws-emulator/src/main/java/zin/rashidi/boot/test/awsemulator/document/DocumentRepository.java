package zin.rashidi.boot.test.awsemulator.document;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

interface DocumentRepository extends ListCrudRepository<Document, Long> {

    List<Document> findAllByOrderByIdAsc();

}
