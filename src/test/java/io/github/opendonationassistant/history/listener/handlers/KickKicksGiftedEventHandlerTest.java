package io.github.opendonationassistant.history.listener.handlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.opendonationassistant.events.kick.events.KickKicksGiftedEvent;
import io.github.opendonationassistant.history.repository.HistoryItemDataRepository;
import io.github.opendonationassistant.history.repository.HistoryItemRepository;
import io.micronaut.serde.ObjectMapper;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import java.io.IOException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

@MicronautTest(environments = "allinone", transactional = false)
public class KickKicksGiftedEventHandlerTest {

  @Inject
  ObjectMapper objectMapper;

  @Inject
  HistoryItemRepository repository;

  @Inject
  HistoryItemDataRepository dataRepository;

  @Test
  public void testHandlingKickKicksGiftedEvent() throws IOException {
    var event = new KickKicksGiftedEvent(
      "kick-kicks-gifted-created",
      "recipient",
      "viewer",
      "Kicks",
      "type",
      "tier",
      5,
      Instant.parse("2026-01-01T00:00:00Z")
    );

    var handler = new KickKicksGiftedEventHandler(objectMapper, repository);
    handler.handle(objectMapper.writeValueAsBytes(event));

    var saved = repository.findByOriginId("kick-kicks-gifted-created");
    assertTrue(saved.isPresent());
    var data = saved.get().data();
    assertEquals("kick-gift", data.type());
    assertEquals("Kick", data.system());
    assertEquals("recipient", data.recipientId());
    assertEquals("viewer", data.nickname());
    assertEquals(Instant.parse("2026-01-01T00:00:00Z"), data.timestamp());
    assertEquals(5, data.count());
    assertEquals("Kicks type tier", data.message());
  }

}
