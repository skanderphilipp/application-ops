// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import bentech.app.applicationops.core.domain.ProviderProfile;
import bentech.app.applicationops.core.domain.enums.ProfileStatus;
import bentech.app.applicationops.core.domain.enums.ProviderType;
import bentech.app.applicationops.core.repository.ProviderProfileRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class ProviderProfileServiceTest {

  @Mock
  private ProviderProfileRepository repository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  private ProviderProfileService service;
  private final UUID profileId = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new ProviderProfileService(repository, eventPublisher);
  }

  @Test
  @DisplayName("Neues ProviderProfile anlegen")
  void createProfile() {
    var profile = new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Jane Doe")
      .setSkills(List.of("Java", "Spring Boot"));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var created = service.create(profile);

    assertThat(created.getType()).isEqualTo(ProviderType.INDIVIDUAL_FREELANCER);
    assertThat(created.getFullName()).isEqualTo("Jane Doe");
    assertThat(created.getSkills()).containsExactly("Java", "Spring Boot");
    verify(repository).save(profile);
  }

  @Test
  @DisplayName("ProviderProfile per ID finden — gefunden")
  void findByIdFound() {
    var profile = new ProviderProfile()
      .setId(profileId)
      .setFullName("Jane Doe");
    when(repository.findById(profileId)).thenReturn(Optional.of(profile));

    var result = service.findById(profileId);

    assertThat(result).isPresent();
    assertThat(result.get().getFullName()).isEqualTo("Jane Doe");
  }

  @Test
  @DisplayName("ProviderProfile per ID finden — nicht gefunden")
  void findByIdNotFound() {
    when(repository.findById(profileId)).thenReturn(Optional.empty());

    var result = service.findById(profileId);

    assertThat(result).isEmpty();
  }

  @Test
  @DisplayName("ProviderProfile nach Typ finden")
  void findByType() {
    var profile = new ProviderProfile()
      .setType(ProviderType.CONSULTING_COMPANY)
      .setCompanyName("Acme Corp");
    when(repository.findByType(ProviderType.CONSULTING_COMPANY)).thenReturn(
      List.of(profile)
    );

    var results = service.findByType(ProviderType.CONSULTING_COMPANY);

    assertThat(results).hasSize(1);
    assertThat(results.get(0).getCompanyName()).isEqualTo("Acme Corp");
  }

  @Test
  @DisplayName("Aktive ProviderProfile abrufen")
  void findActive() {
    var profile = new ProviderProfile()
      .setId(profileId)
      .setStatus(ProfileStatus.ACTIVE);
    when(repository.findByStatus(ProfileStatus.ACTIVE)).thenReturn(
      List.of(profile)
    );

    var results = service.findActive();

    assertThat(results).hasSize(1);
    assertThat(results.get(0).getStatus()).isEqualTo(ProfileStatus.ACTIVE);
  }

  @Test
  @DisplayName("Alle ProviderProfile abrufen")
  void findAll() {
    var p1 = new ProviderProfile().setId(UUID.randomUUID());
    var p2 = new ProviderProfile().setId(UUID.randomUUID());
    when(repository.findAll()).thenReturn(List.of(p1, p2));

    var results = service.findAll();

    assertThat(results).hasSize(2);
  }

  @Test
  @DisplayName("ProviderProfile updaten")
  void updateProfile() {
    var existing = new ProviderProfile()
      .setId(profileId)
      .setFullName("Old Name")
      .setSkills(List.of("Java"));
    var update = new ProviderProfile()
      .setFullName("New Name")
      .setSeniority("SENIOR");
    when(repository.findById(profileId)).thenReturn(Optional.of(existing));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    var result = service.update(profileId, update);

    assertThat(result.getFullName()).isEqualTo("New Name");
    assertThat(result.getSeniority()).isEqualTo("SENIOR");
    assertThat(result.getSkills()).containsExactly("Java");
  }

  @Test
  @DisplayName("Update — nicht existentes Profil wirft Exception")
  void updateNonExistentThrows() {
    when(repository.findById(profileId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.update(profileId, new ProviderProfile()))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("ProviderProfile not found");
  }

  @Test
  @DisplayName("ProviderProfile deaktivieren → Status INACTIVE")
  void deactivateProfile() {
    var profile = new ProviderProfile()
      .setId(profileId)
      .setStatus(ProfileStatus.ACTIVE);
    when(repository.findById(profileId)).thenReturn(Optional.of(profile));
    when(repository.save(any())).thenAnswer(i -> i.getArgument(0));

    service.deactivate(profileId);

    assertThat(profile.getStatus()).isEqualTo(ProfileStatus.INACTIVE);
    verify(repository).save(profile);
  }

  @Test
  @DisplayName("Deaktivieren — nicht existentes Profil wirft Exception")
  void deactivateNonExistentThrows() {
    when(repository.findById(profileId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deactivate(profileId))
      .isInstanceOf(IllegalArgumentException.class)
      .hasMessageContaining("ProviderProfile not found");
  }
}
