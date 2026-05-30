// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.ai.ExtractionService;
import bentech.app.applicationops.core.domain.ProjectOffer;
import bentech.app.applicationops.core.domain.enums.OfferOrigin;
import bentech.app.applicationops.core.domain.enums.OfferStatus;
import bentech.app.applicationops.core.repository.ProjectOfferRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectOfferServiceTest {

  @Mock
  private ProjectOfferRepository repository;

  @Mock
  private ExtractionService extractionService;

  @Mock
  private MatchingService matchingService;

  private ProjectOfferService service;
  private final UUID offerId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new ProjectOfferService(
      repository,
      extractionService,
      matchingService
    );
  }

  @Test
  @DisplayName("ProjectOffer anlegen")
  void createOffer() {
    var offer = new ProjectOffer()
      .setTitle("Backend Engineer")
      .setDescription("Java backend role")
      .setOrigin(OfferOrigin.INBOUND);
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var created = service.create(offer);

    assertThat(created.getTitle()).isEqualTo("Backend Engineer");
    assertThat(created.getDescription()).isEqualTo("Java backend role");
    assertThat(created.getOrigin()).isEqualTo(OfferOrigin.INBOUND);
    verify(repository).save(offer);
  }

  @Test
  @DisplayName("ProjectOffer per ID finden — gefunden")
  void findByIdFound() {
    var offer = new ProjectOffer().setId(offerId).setTitle("Backend Engineer");
    when(repository.findById(offerId)).thenReturn(Optional.of(offer));

    var result = service.findById(offerId);

    assertThat(result).isPresent();
    assertThat(result.get().getTitle()).isEqualTo("Backend Engineer");
  }

  @Test
  @DisplayName("ProjectOffer per ID finden — nicht gefunden")
  void findByIdNotFound() {
    when(repository.findById(offerId)).thenReturn(Optional.empty());

    var result = service.findById(offerId);

    assertThat(result).isEmpty();
  }

  @Test
  @DisplayName("Alle ProjectOffers abrufen")
  void findAll() {
    var o1 = new ProjectOffer().setTitle("Role A");
    var o2 = new ProjectOffer().setTitle("Role B");
    when(repository.findAll()).thenReturn(List.of(o1, o2));

    var results = service.findAll();

    assertThat(results).hasSize(2);
    assertThat(results)
      .extracting(ProjectOffer::getTitle)
      .containsExactly("Role A", "Role B");
  }

  @Test
  @DisplayName("ProjectOffer nach Status finden")
  void findByStatus() {
    var offer = new ProjectOffer().setStatus(OfferStatus.NEW);
    when(repository.findByStatus(OfferStatus.NEW)).thenReturn(List.of(offer));

    var results = service.findByStatus(OfferStatus.NEW);

    assertThat(results).hasSize(1);
    assertThat(results.get(0).getStatus()).isEqualTo(OfferStatus.NEW);
  }

  @Test
  @DisplayName("Status auf MATCHING updaten")
  void updateStatusToMatching() {
    var offer = new ProjectOffer().setId(offerId).setStatus(OfferStatus.NEW);
    when(repository.findById(offerId)).thenReturn(Optional.of(offer));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var updated = service.updateStatus(offerId, OfferStatus.MATCHING);

    assertThat(updated.getStatus()).isEqualTo(OfferStatus.MATCHING);
  }

  @Test
  @DisplayName("Update-Status — nicht existentes Offer wirft Exception")
  void updateStatusNonExistentThrows() {
    when(repository.findById(offerId)).thenReturn(Optional.empty());

    assertThatThrownBy(() ->
      service.updateStatus(offerId, OfferStatus.MATCHING)
    )
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("ProjectOffer not found");
  }

  @Test
  @DisplayName("Mark WON setzt Status auf WON")
  void markWon() {
    var offer = new ProjectOffer()
      .setId(offerId)
      .setStatus(OfferStatus.IN_PROGRESS);
    when(repository.findById(offerId)).thenReturn(Optional.of(offer));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var result = service.markWon(offerId);

    assertThat(result.getStatus()).isEqualTo(OfferStatus.WON);
  }

  @Test
  @DisplayName("Mark LOST setzt Status auf LOST")
  void markLost() {
    var offer = new ProjectOffer()
      .setId(offerId)
      .setStatus(OfferStatus.IN_PROGRESS);
    when(repository.findById(offerId)).thenReturn(Optional.of(offer));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var result = service.markLost(offerId);

    assertThat(result.getStatus()).isEqualTo(OfferStatus.LOST);
  }
}
