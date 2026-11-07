package io.github.opendonationassistant.history.repository;

import io.github.opendonationassistant.commons.logging.ODALogger;
import io.github.opendonationassistant.events.history.HistoryFacade;
import io.github.opendonationassistant.events.history.event.HistoryItemEvent;
import io.github.opendonationassistant.history.model.DonatePayEuPaymentHistoryItem;
import io.github.opendonationassistant.history.model.DonatePayPaymentHistoryItem;
import io.github.opendonationassistant.history.model.DonateStreamPaymentHistoryItem;
import io.github.opendonationassistant.history.model.DonateXPaymentHistoryItem;
import io.github.opendonationassistant.history.model.DonationAlertsPaymentHistoryItem;
import io.github.opendonationassistant.history.model.HistoryItem;
import io.github.opendonationassistant.history.model.KickFollowHistoryItem;
import io.github.opendonationassistant.history.model.KickKicksGiftedHistoryItem;
import io.github.opendonationassistant.history.model.KickSubscriptionGiftHistoryItem;
import io.github.opendonationassistant.history.model.KickSubscriptionHistoryItem;
import io.github.opendonationassistant.history.model.ODAPaymentHistoryItem;
import io.github.opendonationassistant.history.model.TributePaymentHistoryItem;
import io.github.opendonationassistant.history.model.TwitchBanHistoryItem;
import io.github.opendonationassistant.history.model.TwitchCheerHistoryItem;
import io.github.opendonationassistant.history.model.TwitchFollowHistoryItem;
import io.github.opendonationassistant.history.model.TwitchRaidHistoryItem;
import io.github.opendonationassistant.history.model.TwitchSubscriptionGiftHistoryItem;
import io.github.opendonationassistant.history.model.TwitchSubscriptionHistoryItem;
import io.github.opendonationassistant.history.model.VKLiveFollowHistoryItem;
import io.github.opendonationassistant.history.model.VKLiveSubscriptionHistoryItem;
import io.github.opendonationassistant.history.metrics.HistoryMetrics;
import io.github.opendonationassistant.rabbit.RabbitClient;
import io.micronaut.context.annotation.Mapper;
import io.micronaut.core.annotation.NonNull;
import io.micronaut.data.model.Page;
import io.micronaut.data.model.Pageable;
import io.micronaut.data.repository.jpa.criteria.PredicateSpecification;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import jakarta.persistence.criteria.Predicate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.jspecify.annotations.Nullable;

@Singleton
public class HistoryItemRepository {

  private final ODALogger log = new ODALogger(this);
  private final HistoryItemDataRepository repository;
  private final HistoryFacade facade;
  private final RabbitClient commands;
  private final TwitchIdMappingRepository twitchIdMappingRepository;
  private final HistoryMetrics metrics;

  @Inject
  public HistoryItemRepository(
    HistoryItemDataRepository repository,
    HistoryFacade facade,
    @Named("commands") RabbitClient commands,
    TwitchIdMappingRepository twitchIdMappingRepository,
    HistoryMetrics metrics
  ) {
    this.repository = repository;
    this.facade = facade;
    this.commands = commands;
    this.twitchIdMappingRepository = twitchIdMappingRepository;
    this.metrics = metrics;
  }

  public Optional<HistoryItem> findById(@Nullable String historyItemId) {
    return Optional.ofNullable(historyItemId)
      .flatMap(id -> repository.findByIdAndDeletedFalse(id))
      .map(this::convert);
  }

  /**
   * Loads a history item scoped to its owner. This is the only accessor that item-scoped API
   * endpoints may use: a foreign item must be indistinguishable from a missing one.
   */
  public Optional<HistoryItem> findByIdAndRecipientId(
    String historyItemId,
    String recipientId
  ) {
    return repository
      .findByIdAndRecipientIdAndDeletedFalse(historyItemId, recipientId)
      .map(this::convert);
  }

  public Page<HistoryItem> findByRecipientId(
    String recipientId,
    Pageable pageable
  ) {
    return repository
      .findByRecipientIdAndDeletedFalseOrderByTimestampDesc(
        recipientId,
        pageable
      )
      .map(this::convert);
  }

  public CompletableFuture<HistoryItem> create(HistoryItemData data) {
    log.debug("Saving history item", Map.of("data", data));
    repository.save(data);
    metrics.itemCreated(data.system(), data.type());
    return facade
      .sendEvent(
        new HistoryItemEvent(
          data.id(),
          data.type(),
          data.recipientId(),
          data.system(),
          data.originId(),
          data.timestamp(),
          data.nickname(),
          data.amount(),
          data.message(),
          data.goals().stream().map(it -> it.goalId()).toList(),
          data
            .actions()
            .stream()
            .map(it ->
              new HistoryItemEvent.ActionRequest(
                it.id(),
                it.actionId(),
                it.name(),
                it.amount(),
                it.payload()
              )
            )
            .toList(),
          Optional.ofNullable(data.vote())
            .map(it -> new HistoryItemEvent.Vote(it.id(), it.name(), it.isNew())
            )
            .orElse(null)
        )
      )
      .thenApply(it -> convert(data));
  }

  public Page<HistoryItem> findByRecipientIdAndSystemIn(
    String recipientId,
    List<String> system,
    Pageable pageable
  ) {
    return repository
      .findByRecipientIdAndSystemInAndDeletedFalseOrderByTimestampDesc(
        recipientId,
        system,
        pageable
      )
      .map(this::convert);
  }

  public Optional<HistoryItem> findByOriginId(String originId) {
    return repository.findByOriginId(originId).map(this::convert);
  }

  public @NonNull Page<HistoryItem> findAll(
    List<PredicateSpecification<HistoryItemData>> predicates,
    Pageable pageable
  ) {
    return repository
      .findAll(
        (root, builder) -> {
          return builder.and(
            predicates
              .stream()
              .map(it -> it.toPredicate(root, builder))
              .toArray(Predicate[]::new)
          );
        },
        pageable
      )
      .map(this::convert);
  }

  private HistoryItem convert(HistoryItemData data) {
    return switch (data.system() + ":" + data.type()) {
      case "ODA:payment" -> new ODAPaymentHistoryItem(repository, data, facade);
      case "Twitch:follow" -> new TwitchFollowHistoryItem(
        repository,
        data,
        facade
      );
      case "Twitch:raid" -> new TwitchRaidHistoryItem(
        repository,
        data,
        facade,
        commands,
        twitchIdMappingRepository
      );
      case "Twitch:cheer" -> new TwitchCheerHistoryItem(
        repository,
        data,
        facade
      );
      case "Twitch:subscription-gift" -> new TwitchSubscriptionGiftHistoryItem(
        repository,
        data,
        facade
      );
      case "Twitch:subscription" -> new TwitchSubscriptionHistoryItem(
        repository,
        data,
        facade
      );
      case "Twitch:ban" -> new TwitchBanHistoryItem(repository, data, facade);
      case "kick:follow" -> new KickFollowHistoryItem(repository, data, facade);
      case "Kick:subscription" -> new KickSubscriptionHistoryItem(
        repository,
        data,
        facade
      );
      case "Kick:subscription-gift" -> new KickSubscriptionGiftHistoryItem(
        repository,
        data,
        facade
      );
      case "Kick:kick-gift" -> new KickKicksGiftedHistoryItem(
        repository,
        data,
        facade
      );
      case "VKLive:follow" -> new VKLiveFollowHistoryItem(
        repository,
        data,
        facade
      );
      case "VKLive:subscription" -> new VKLiveSubscriptionHistoryItem(
        repository,
        data,
        facade
      );
      case "Donate.Stream:payment" -> new DonateStreamPaymentHistoryItem(
        repository,
        data,
        facade
      );
      case "DonationAlerts:payment" -> new DonationAlertsPaymentHistoryItem(
        repository,
        data,
        facade
      );
      case "DonateX:payment" -> new DonateXPaymentHistoryItem(
        repository,
        data,
        facade
      );
      case "DonatePay:payment" -> new DonatePayPaymentHistoryItem(
        repository,
        data,
        facade
      );
      case "DonatePay.eu:payment" -> new DonatePayEuPaymentHistoryItem(
        repository,
        data,
        facade
      );
      case "Tribute:payment" -> new TributePaymentHistoryItem(
        repository,
        data,
        facade
      );
      default -> new HistoryItem(repository, data, facade);
    };
  }

  public static interface HistoryItemDataToEventMapper {
    @Mapper
    HistoryItemEvent map(HistoryItemData data);
  }
}
