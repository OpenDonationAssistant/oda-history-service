package io.github.opendonationassistant.history.repository;

import io.micronaut.data.jdbc.annotation.JdbcRepository;
import io.micronaut.data.model.Page;
import io.micronaut.data.model.Pageable;
import io.micronaut.data.model.query.builder.sql.Dialect;
import io.micronaut.data.repository.CrudRepository;
import io.micronaut.data.repository.jpa.JpaSpecificationExecutor;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@JdbcRepository(dialect = Dialect.POSTGRES)
public interface HistoryItemDataRepository
  extends
    CrudRepository<HistoryItemData, String>,
    JpaSpecificationExecutor<HistoryItemData> {
  public Page<HistoryItemData> findByRecipientIdAndDeletedFalseOrderByTimestampDesc(
    String recipientId,
    Pageable pageable
  );

  public Page<HistoryItemData> findByRecipientIdAndSystemInAndDeletedFalseOrderByTimestampDesc(
    String recipientId,
    List<String> system,
    Pageable pageable
  );

  public Optional<HistoryItemData> findByIdAndDeletedFalse(String id);

  public Optional<HistoryItemData> findByIdAndRecipientIdAndDeletedFalse(
    String id,
    String recipientId
  );

  public Optional<HistoryItemData> findByOriginId(String originId);

  public List<HistoryItemData> findByRecipientIdAndTypeInAndTimestampGreaterThanEqualAndDeletedFalseOrderByTimestampAsc(
    String recipientId,
    List<String> type,
    Instant from
  );

  public List<HistoryItemData> findByRecipientIdAndTimestampGreaterThanEqualAndDeletedFalseOrderByTimestampAsc(
    String recipientId,
    Instant from
  );
}
