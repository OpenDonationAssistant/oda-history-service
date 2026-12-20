package io.github.opendonationassistant.history.listener.handlers;

import io.github.opendonationassistant.commons.logging.ODALogger;
import io.github.opendonationassistant.events.AbstractMessageHandler;
import io.github.opendonationassistant.events.token.TokenSettingsChanged;
import io.github.opendonationassistant.history.repository.TwitchIdMappingRepository;
import io.micronaut.serde.ObjectMapper;
import io.micronaut.validation.Validated;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Singleton
@Validated
public class TokenSettingsChangedHandler
  extends AbstractMessageHandler<TokenSettingsChanged> {

  private final ODALogger log = new ODALogger(this);
  private final TwitchIdMappingRepository repository;

  @Inject
  public TokenSettingsChangedHandler(
    ObjectMapper mapper,
    TwitchIdMappingRepository repository
  ) {
    super(mapper);
    this.repository = repository;
  }

  @Override
  public void handle(@Valid TokenSettingsChanged message) throws IOException {
    if (!"Twitch".equals(message.system())) {
      return;
    }
    var recipientId = message.recipientId();
    if (repository.findByRecipientId(recipientId).isPresent()) {
      return;
    }
    log.info(
      "Linking Twitch token for recipient",
      Map.of("recipientId", recipientId, "tokenId", message.id())
    );
    repository.link(recipientId, UUID.fromString(message.id()));
  }

  @Override
  public Class<TokenSettingsChanged> payloadClass() {
    return TokenSettingsChanged.class;
  }
}
