package io.github.opendonationassistant.history.command;

import io.github.opendonationassistant.commons.logging.ODALogger;
import io.github.opendonationassistant.commons.micronaut.BaseController;
import io.github.opendonationassistant.events.alerts.AlertCommand;
import io.github.opendonationassistant.history.repository.HistoryItemRepository;
import io.github.opendonationassistant.rabbit.RabbitClient;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Controller;
import io.micronaut.security.authentication.Authentication;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Controller
public class RepeatAlert extends BaseController implements RepeatAlertApi {

  private final HistoryItemRepository repository;
  private final ODALogger log = new ODALogger(this);
  private final RabbitClient rabbit;

  @Inject
  public RepeatAlert(
    HistoryItemRepository repository,
    @Named("commands") RabbitClient rabbit
  ) {
    this.repository = repository;
    this.rabbit = rabbit;
  }

  @Override
  public CompletableFuture<HttpResponse<Void>> repeatAlert(
    Authentication auth,
    RepeatAlertApi.RepeatAlertCommand command
  ) {
    var recipientId = getOwnerId(auth);
    if (recipientId.isEmpty()) {
      return CompletableFuture.completedFuture(HttpResponse.unauthorized());
    }

    final var historyItemId = command.historyItemId();

    var historyItem = repository.findByIdAndRecipientId(
      historyItemId,
      recipientId.get()
    );
    if (historyItem.isEmpty()) {
      log.warn(
        "History item not found or not owned by recipient",
        Map.of("historyItemId", historyItemId, "recipientId", recipientId.get())
      );
      return CompletableFuture.completedFuture(HttpResponse.notFound());
    }

    var item = historyItem.get();
    String originId = item.data().originId();
    if (originId == null) {
      log.warn(
        "History item has no origin id, alert cannot be repeated",
        Map.of("historyItemId", historyItemId, "recipientId", recipientId.get())
      );
      return CompletableFuture.completedFuture(HttpResponse.notFound());
    }

    log.info(
      "RepeatAlert: Sending RepeatAlertCommand",
      Map.of(
        "historyItemId",
        historyItemId,
        "originId",
        originId,
        "recipientId",
        recipientId.get()
      )
    );

    return CompletableFuture.supplyAsync(() -> {
      rabbit.sendCommand(
        new AlertCommand.RepeatAlertCommand(null, originId)
      );
      return HttpResponse.ok();
    });
  }
}
