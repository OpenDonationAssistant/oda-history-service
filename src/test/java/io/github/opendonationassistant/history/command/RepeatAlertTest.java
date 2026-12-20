package io.github.opendonationassistant.history.command;

import static org.instancio.Select.field;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.opendonationassistant.events.alerts.AlertCommand.RepeatAlertCommand;
import io.github.opendonationassistant.events.history.HistoryFacade;
import io.github.opendonationassistant.history.metrics.HistoryMetrics;
import io.github.opendonationassistant.history.repository.HistoryItemData;
import io.github.opendonationassistant.history.repository.HistoryItemDataRepository;
import io.github.opendonationassistant.history.repository.HistoryItemRepository;
import io.github.opendonationassistant.history.repository.TwitchIdMappingRepository;
import io.github.opendonationassistant.rabbit.RabbitClient;
import io.github.opendonationassistant.testutils.AuthenticationGenerator;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.security.authentication.Authentication;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.instancio.Instancio;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

public class RepeatAlertTest {

  private static final String ITEM_ID = "history-item-1";
  private static final String ORIGIN_ID = "origin-1";

  private final HistoryItemDataRepository dataRepository = mock(
    HistoryItemDataRepository.class
  );
  private final RabbitClient rabbit = mock(RabbitClient.class);
  private final HistoryItemRepository repository = new HistoryItemRepository(
    dataRepository,
    mock(HistoryFacade.class),
    mock(RabbitClient.class),
    mock(TwitchIdMappingRepository.class),
    new HistoryMetrics(new SimpleMeterRegistry())
  );
  private final RepeatAlert controller = new RepeatAlert(repository, rabbit);

  @Test
  public void testOwnerCanRepeatOwnAlert() {
    when(
      dataRepository.findByIdAndRecipientIdAndDeletedFalse(ITEM_ID, "alice")
    ).thenReturn(Optional.of(item("alice", ORIGIN_ID)));

    var response = repeat("alice", ITEM_ID);

    assertEquals(HttpStatus.OK, response.getStatus());
    verify(rabbit).sendCommand(new RepeatAlertCommand(null, ORIGIN_ID));
    verify(dataRepository).findByIdAndRecipientIdAndDeletedFalse(ITEM_ID, "alice");
    verify(dataRepository, never()).findByIdAndDeletedFalse(ITEM_ID);
  }

  @Test
  public void testRepeatReturnsNotFoundWhenOriginIdIsMissing() {
    when(
      dataRepository.findByIdAndRecipientIdAndDeletedFalse(ITEM_ID, "alice")
    ).thenReturn(Optional.of(item("alice", null)));

    var response = repeat("alice", ITEM_ID);

    assertEquals(HttpStatus.NOT_FOUND, response.getStatus());
    verifyNoInteractions(rabbit);
  }

  @Test
  public void testRepeatReturnsUnauthorizedWithoutOwner() {
    var response = controller
      .repeatAlert(
        Authentication.build("unknown", Map.of()),
        new RepeatAlertApi.RepeatAlertCommand(ITEM_ID)
      )
      .join();

    assertEquals(HttpStatus.UNAUTHORIZED, response.getStatus());
    verifyNoInteractions(dataRepository);
    verifyNoInteractions(rabbit);
  }

  private HttpResponse<Void> repeat(
    String recipientId,
    String historyItemId
  ) {
    return controller
      .repeatAlert(
        AuthenticationGenerator.forUser(recipientId),
        new RepeatAlertApi.RepeatAlertCommand(historyItemId)
      )
      .join();
  }

  private HistoryItemData item(
    String recipientId,
    @Nullable String originId
  ) {
    return Instancio.of(HistoryItemData.class)
      .set(field(HistoryItemData::id), ITEM_ID)
      .set(field(HistoryItemData::type), "payment")
      .set(field(HistoryItemData::recipientId), recipientId)
      .set(field(HistoryItemData::system), "ODA")
      .set(field(HistoryItemData::originId), originId)
      .set(
        field(HistoryItemData::timestamp),
        Instant.parse("2024-01-01T00:00:00Z")
      )
      .set(field(HistoryItemData::attachments), List.of())
      .set(field(HistoryItemData::goals), List.of())
      .set(field(HistoryItemData::reelResults), List.of())
      .set(field(HistoryItemData::actions), List.of())
      .set(field(HistoryItemData::alerts), List.of())
      .set(field(HistoryItemData::vote), null)
      .set(field(HistoryItemData::metadata), Map.of())
      .set(field(HistoryItemData::deleted), false)
      .create();
  }
}
