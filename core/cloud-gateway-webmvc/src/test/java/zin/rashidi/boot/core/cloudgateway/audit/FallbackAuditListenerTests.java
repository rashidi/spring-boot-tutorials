package zin.rashidi.boot.core.cloudgateway.audit;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import zin.rashidi.boot.core.cloudgateway.resilience.GatewayFallbackEvent;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Given FallbackAuditListener persisting gateway fallback incidents")
class FallbackAuditListenerTests {

    @Test
    @DisplayName("When the audit database throws a RuntimeException during save, Then the listener logs and absorbs the failure without breaking the fallback response")
    void absorbsDatabaseExceptionsDuringAuditPersistence() {
        var repository = mock(FallbackIncidentRepository.class);
        when(repository.save(any(FallbackIncident.class)))
                .thenThrow(new DataAccessResourceFailureException("Database unavailable"));

        var listener = new FallbackAuditListener(repository);
        var event = new GatewayFallbackEvent(
                "inventory",
                "/api/inventory/items/SKU-DOWN",
                "corr-db-down",
                "CallNotPermittedException",
                Instant.now()
        );

        assertThatCode(() -> listener.on(event)).doesNotThrowAnyException();
        verify(repository).save(any(FallbackIncident.class));
    }

}
