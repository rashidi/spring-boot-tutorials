package zin.rashidi.boot.test.awsemulator.database;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/database")
class DatabaseResource {

    private final DatabaseInspector databaseInspector;

    DatabaseResource(DatabaseInspector databaseInspector) {
        this.databaseInspector = databaseInspector;
    }

    @GetMapping
    DatabaseInstanceInfo primaryInstance() {
        return databaseInspector.describePrimaryInstance();
    }

}
