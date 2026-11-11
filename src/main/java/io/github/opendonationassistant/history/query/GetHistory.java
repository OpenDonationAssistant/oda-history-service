package io.github.opendonationassistant.history.query;

import static io.micronaut.data.repository.jpa.criteria.PredicateSpecification.*;

import io.github.opendonationassistant.commons.micronaut.BaseController;
import io.github.opendonationassistant.history.model.HistoryItem;
import io.github.opendonationassistant.history.repository.HistoryItemData;
import io.github.opendonationassistant.history.repository.HistoryItemRepository;
import io.github.opendonationassistant.history.repository.HistoryItemSpecifications;
import io.micronaut.data.model.Page;
import io.micronaut.data.model.Pageable;
import io.micronaut.data.repository.jpa.criteria.PredicateSpecification;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.security.authentication.Authentication;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.jspecify.annotations.Nullable;

@Controller
public class GetHistory extends BaseController implements GetHistoryApi {

  private final HistoryItemRepository repository;

  @Inject
  public GetHistory(HistoryItemRepository repository) {
    this.repository = repository;
  }

  @Override
  public HttpResponse<Page<HistoryItemData>> deprecatedGetHistory(
    Authentication auth,
    Pageable pageable,
    @Body GetHistoryApi.GetHistoryCommand command
  ) {
    var recipientId = getOwnerId(auth);
    if (recipientId.isEmpty()) {
      return HttpResponse.unauthorized();
    }
    return HttpResponse.ok(
      Optional.ofNullable(command.systems())
        .filter(list -> !list.isEmpty())
        .map(list ->
          repository.findByRecipientIdAndSystemIn(
            recipientId.get(),
            list,
            pageable
          )
        )
        .orElseGet(() ->
          repository.findByRecipientId(recipientId.get(), pageable)
        )
        .map(HistoryItem::data)
    );
  }

  @Override
  public CompletableFuture<HttpResponse<Page<HistoryItemData>>> getHistory(
    Authentication auth,
    Pageable pageable,
    @Nullable List<String> systems,
    @Nullable List<String> events,
    @Nullable Instant after,
    @Nullable Instant before,
    @Nullable Instant lastModifiedAfter,
    @Nullable Instant lastModifiedBefore
  ) {
    var recipientId = getOwnerId(auth);
    if (recipientId.isEmpty()) {
      return CompletableFuture.completedFuture(HttpResponse.unauthorized());
    }
    final ArrayList<PredicateSpecification<HistoryItemData>> conditions =
      new ArrayList<>();
    conditions.add(
      where((root, builder) ->
        builder.equal(root.get("recipientId"), recipientId.get())
      )
    );
    conditions.add(HistoryItemSpecifications.notDeleted());
    if (systems != null && systems.size() > 0) {
      conditions.add(where((root, builder) -> root.get("system").in(systems)));
    }
    if (events != null && events.size() > 0) {
      conditions.add(where((root, builder) -> root.get("type").in(events)));
    }
    if (after != null) {
      conditions.add(
        where((root, builder) ->
          builder.greaterThan(root.get("timestamp"), after)
        )
      );
    }
    if (before != null) {
      conditions.add(
        where((root, builder) -> builder.lessThan(root.get("timestamp"), before)
        )
      );
    }
    if (lastModifiedAfter != null) {
      conditions.add(
        HistoryItemSpecifications.lastModifiedAfter(lastModifiedAfter)
      );
    }
    if (lastModifiedBefore != null) {
      conditions.add(
        HistoryItemSpecifications.lastModifiedBefore(lastModifiedBefore)
      );
    }
    return CompletableFuture.supplyAsync(() -> {
      return HttpResponse.ok(
        repository.findAll(conditions, pageable).map(HistoryItem::data)
      );
    });
  }
}
