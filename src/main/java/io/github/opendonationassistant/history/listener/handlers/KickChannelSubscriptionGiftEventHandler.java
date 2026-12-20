package io.github.opendonationassistant.history.listener.handlers;

import com.fasterxml.uuid.Generators;
import io.github.opendonationassistant.events.AbstractMessageHandler;
import io.github.opendonationassistant.events.kick.events.KickChannelSubscriptionGiftEvent;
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
public class KickChannelSubscriptionGiftEventHandler
  extends AbstractMessageHandler<KickChannelSubscriptionGiftEvent> {

  private final HistoryItemRepository repository;

  public KickChannelSubscriptionGiftEventHandler(
    ObjectMapper mapper,
    HistoryItemRepository repository
  ) {
    super(mapper);
    this.repository = repository;
  }

  @Override
  public void handle(@Valid KickChannelSubscriptionGiftEvent event)
    throws IOException {
    var alreadyExists = repository
      .findByOriginId(event.id())
      .filter(item -> "Kick".equals(item.data().system()))
      .isPresent();
    if (alreadyExists) {
      return;
    }
    final HistoryItemData data = new HistoryItemData(
      Generators.timeBasedEpochGenerator().generate().toString(),
      "subscription-gift",
      event.recipientId(),
      "Kick",
      event.id(),
      event.createdAt(),
      event.username(),
      null,
      null,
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
  public Class<KickChannelSubscriptionGiftEvent> payloadClass() {
    return KickChannelSubscriptionGiftEvent.class;
  }
}
