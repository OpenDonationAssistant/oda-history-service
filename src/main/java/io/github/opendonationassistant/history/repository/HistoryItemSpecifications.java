package io.github.opendonationassistant.history.repository;

import static io.micronaut.data.repository.jpa.criteria.PredicateSpecification.where;

import io.micronaut.data.repository.jpa.criteria.PredicateSpecification;
import java.time.Instant;

public final class HistoryItemSpecifications {

  private HistoryItemSpecifications() {}

  public static PredicateSpecification<HistoryItemData> notDeleted() {
    return where((root, builder) ->
      builder.equal(root.get("deleted"), HistoryItemData.NOT_DELETED)
    );
  }

  public static PredicateSpecification<HistoryItemData> lastModifiedAfter(
    Instant lastModifiedAfter
  ) {
    return where((root, builder) ->
      builder.greaterThan(root.get("lastModified"), lastModifiedAfter)
    );
  }

  public static PredicateSpecification<HistoryItemData> lastModifiedBefore(
    Instant lastModifiedBefore
  ) {
    return where((root, builder) ->
      builder.lessThan(root.get("lastModified"), lastModifiedBefore)
    );
  }
}
