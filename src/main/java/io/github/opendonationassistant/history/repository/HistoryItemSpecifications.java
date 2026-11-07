package io.github.opendonationassistant.history.repository;

import static io.micronaut.data.repository.jpa.criteria.PredicateSpecification.where;

import io.micronaut.data.repository.jpa.criteria.PredicateSpecification;

public final class HistoryItemSpecifications {

  private HistoryItemSpecifications() {}

  public static PredicateSpecification<HistoryItemData> notDeleted() {
    return where((root, builder) ->
      builder.equal(root.get("deleted"), HistoryItemData.NOT_DELETED)
    );
  }
}
