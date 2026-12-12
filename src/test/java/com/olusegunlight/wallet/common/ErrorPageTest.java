package com.olusegunlight.wallet.common;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import com.olusegunlight.wallet.ledger.InMemoryLedgerGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ErrorPageTest {

    @LocalServerPort
    int port;

    @Autowired
    InMemoryLedgerGateway ledger;

    @AfterEach
    void repairTheLedger() {
        ledger.repair();
    }

    @Test
    void anUnexpectedErrorOnAPublicEndpointIsA500NotA401() {
        ledger.breakWith(new IllegalStateException("something nobody planned for"));
        RestClient http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(status -> true, (request, response) -> {
                })
                .build();

        ResponseEntity<String> response = http.post().uri("/api/v1/users")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"email": "user-%s@example.com", "password": "correct-horse-battery", "fullName": "Ada Obi"}
                        """.formatted(UUID.randomUUID()))
                .retrieve()
                .toEntity(String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(500);
    }
}
