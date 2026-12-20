package io.github.opendonationassistant.history.listener.handlers;

import com.fasterxml.uuid.Generators;
import io.github.opendonationassistant.events.AbstractMessageHandler;
import io.github.opendonationassistant.events.twitch.events.TwitchUserBannedEvent;
import io.github.opendonationassistant.history.repository.HistoryItemData;
import io.github.opendonationassistant.history.repository.HistoryItemRepository;
import io.micronaut.serde.ObjectMapper;
import io.micronaut.validation.Validated;
import jakarta.inject.Singleton;
import jakarta.validation.Valid;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Singleton
@Validated
public class TwitchUserBannedEventHandler
  extends AbstractMessageHandler<TwitchUserBannedEvent> {

  private final HistoryItemRepository repository;

  public TwitchUserBannedEventHandler(
    ObjectMapper mapper,
    HistoryItemRepository repository
  ) {
    super(mapper);
    this.repository = repository;
  }

  @Override
  public void handle(@Valid TwitchUserBannedEvent event) throws IOException {
    var alreadyExists = repository
      .findByOriginId(event.id())
      .filter(item -> "Twitch".equals(item.data().system()))
      .isPresent();
    if (alreadyExists) {
      return;
    }
    final HistoryItemData data = new HistoryItemData(
      Generators.timeBasedEpochGenerator().generate().toString(),
      "ban",
      event.recipientId(),
      "Twitch",
      event.id(),
      Instant.now(),
      event.nickname(),
      null,
      event.permanent()
        ? "Permanent ban for %s".formatted(event.nickname())
        : "Temporary ban for %s".formatted(event.nickname()),
      List.of(),
      List.of(),
      List.of(),
      List.of(),
      null,
      List.of(),
      null,
      null,
      null,
      HistoryItemData.NOT_DELETED,
      Map.of(),
      Instant.now()
    );
    repository.create(data).join();
  }

  @Override
  public Class<TwitchUserBannedEvent> payloadClass() {
    return TwitchUserBannedEvent.class;
  }
}
