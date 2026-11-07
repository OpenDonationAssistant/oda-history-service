package io.github.opendonationassistant.history.command;

import static org.instancio.Select.field;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.opendonationassistant.events.HasRecipientId;
import io.github.opendonationassistant.events.history.HistoryFacade;
import io.github.opendonationassistant.events.history.event.DeletedHistoryItem;
import io.github.opendonationassistant.history.metrics.HistoryMetrics;
import io.github.opendonationassistant.history.repository.HistoryItemData;
import io.github.opendonationassistant.history.repository.HistoryItemData.TargetGoal;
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
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

public class DeleteHistoryItemTest {

  private static final String ITEM_ID = "history-item-1";
  private static final List<TargetGoal> GOALS = List.of(
    new TargetGoal("goal-1", "Goal 1"),
    new TargetGoal("goal-2", "Goal 2")
  );

  private final HistoryItemDataRepository dataRepository = mock(
    HistoryItemDataRepository.class
  );
  private final HistoryFacade facade = mock(HistoryFacade.class);
  private final HistoryItemRepository repository = new HistoryItemRepository(
    dataRepository,
    facade,
    mock(RabbitClient.class),
    mock(TwitchIdMappingRepository.class),
    new HistoryMetrics(new SimpleMeterRegistry())
  );
  private final DeleteHistoryItem controller = new DeleteHistoryItem(repository);

  @Test
  public void testOwnerCanDeleteOwnItem() {
    when(
      dataRepository.findByIdAndRecipientIdAndDeletedFalse(ITEM_ID, "alice")
    ).thenReturn(Optional.of(item("alice")));
    when(dataRepository.existsById(ITEM_ID)).thenReturn(true);

    var response = delete("alice", ITEM_ID);

    assertEquals(HttpStatus.OK, response.getStatus());
    verify(dataRepository).update(
      argThat(data -> ITEM_ID.equals(data.id()) && data.deleted())
    );
  }

  @Test
  public void testDeletePublishesDeletedHistoryItemEvent() {
    when(
      dataRepository.findByIdAndRecipientIdAndDeletedFalse(ITEM_ID, "alice")
    ).thenReturn(Optional.of(item("alice", GOALS)));
    when(dataRepository.existsById(ITEM_ID)).thenReturn(true);

    assertEquals(HttpStatus.OK, delete("alice", ITEM_ID).getStatus());

    var event = ArgumentCaptor.forClass(HasRecipientId.class);
    verify(facade).sendEvent(event.capture());
    assertEquals(
      new DeletedHistoryItem(
        ITEM_ID,
        "alice",
        "ODA",
        "origin-1",
        List.of(
          new DeletedHistoryItem.Goal("goal-1"),
          new DeletedHistoryItem.Goal("goal-2")
        )
      ),
      event.getValue()
    );
  }

  @Test
  public void testDeleteReturnsNotFoundForUnknownItem() {
    when(
      dataRepository.findByIdAndRecipientIdAndDeletedFalse(ITEM_ID, "alice")
    ).thenReturn(Optional.empty());

    var response = delete("alice", ITEM_ID);

    assertEquals(HttpStatus.NOT_FOUND, response.getStatus());
    verifyNoInteractions(facade);
  }

  @Test
  public void testDeleteReturnsUnauthorizedWithoutOwner() {
    var response = controller
      .deleteItem(
        Authentication.build("unknown", Map.of()),
        new DeleteHistoryItemApi.DeleteHistoryItemCommand(ITEM_ID)
      )
      .join();

    assertEquals(HttpStatus.UNAUTHORIZED, response.getStatus());
    verifyNoInteractions(dataRepository);
  }

  private HttpResponse<Void> delete(
    String recipientId,
    String historyItemId
  ) {
    return controller
      .deleteItem(
        AuthenticationGenerator.forUser(recipientId),
        new DeleteHistoryItemApi.DeleteHistoryItemCommand(historyItemId)
      )
      .join();
  }

  private HistoryItemData item(String recipientId) {
    return item(recipientId, List.of());
  }

  private HistoryItemData item(
    String recipientId,
    List<TargetGoal> goals
  ) {
    return Instancio.of(HistoryItemData.class)
      .set(field(HistoryItemData::id), ITEM_ID)
      .set(field(HistoryItemData::type), "payment")
      .set(field(HistoryItemData::recipientId), recipientId)
      .set(field(HistoryItemData::system), "ODA")
      .set(field(HistoryItemData::originId), "origin-1")
      .set(
        field(HistoryItemData::timestamp),
        Instant.parse("2024-01-01T00:00:00Z")
      )
      .set(field(HistoryItemData::attachments), List.of())
      .set(field(HistoryItemData::goals), goals)
      .set(field(HistoryItemData::reelResults), List.of())
      .set(field(HistoryItemData::actions), List.of())
      .set(field(HistoryItemData::alerts), List.of())
      .set(field(HistoryItemData::vote), null)
      .set(field(HistoryItemData::metadata), Map.of())
      .set(field(HistoryItemData::deleted), false)
      .create();
  }
}
