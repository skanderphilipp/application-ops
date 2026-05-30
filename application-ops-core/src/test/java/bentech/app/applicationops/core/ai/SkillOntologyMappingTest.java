// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core.ai;

import static org.assertj.core.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.*;

@DisplayName("SkillOntologyMapping")
class SkillOntologyMappingTest {

  private SkillOntologyMapping mapping;

  @BeforeEach
  void setUp() {
    mapping = new SkillOntologyMapping(null);
  }

  @Test
  @DisplayName("Alias-Lookup: 'aws' → 'amazon_web_services'")
  void aliasLookupAws() {
    var result = mapping.map("aws");

    assertThat(result).isEqualTo("amazon_web_services");
  }

  @Test
  @DisplayName("Alias-Lookup: 'k8s' → 'kubernetes'")
  void aliasLookupK8s() {
    var result = mapping.map("k8s");

    assertThat(result).isEqualTo("kubernetes");
  }

  @Test
  @DisplayName("Alias-Lookup: 'gcp' → 'google_cloud_platform'")
  void aliasLookupGcp() {
    var result = mapping.map("gcp");

    assertThat(result).isEqualTo("google_cloud_platform");
  }

  @Test
  @DisplayName("Alias-Lookup: 'spring boot' → 'spring_boot'")
  void aliasLookupSpringBoot() {
    var result = mapping.map("spring boot");

    assertThat(result).isEqualTo("spring_boot");
  }

  @Test
  @DisplayName("Alias-Lookup: 'react' → 'react_js'")
  void aliasLookupReact() {
    var result = mapping.map("react");

    assertThat(result).isEqualTo("react_js");
  }

  @Test
  @DisplayName("Alias-Lookup: 'nodejs' → 'node_js'")
  void aliasLookupNodejs() {
    var result = mapping.map("nodejs");

    assertThat(result).isEqualTo("node_js");
  }

  @Test
  @DisplayName("Alias-Lookup: 'ai' → 'artificial_intelligence'")
  void aliasLookupAi() {
    var result = mapping.map("ai");

    assertThat(result).isEqualTo("artificial_intelligence");
  }

  @Test
  @DisplayName("Unbekannter Skill → Slug-Fallback")
  void unknownSkillSlugFallback() {
    var result = mapping.map("Unbekannte Technologie");

    assertThat(result).isEqualTo("unbekannte_technologie");
  }

  @Test
  @DisplayName("Unbekannter Skill mit Sonderzeichen → bereinigter Slug")
  void unknownSkillSpecialChars() {
    var result = mapping.map("C++ Developer");

    assertThat(result).isEqualTo("c_developer");
  }

  @Test
  @DisplayName("Case-Insensitive Alias-Lookup")
  void caseInsensitiveLookup() {
    var result = mapping.map("AWS");

    assertThat(result).isEqualTo("amazon_web_services");
  }

  @Test
  @DisplayName("Trim von Whitespace")
  void trimWhitespace() {
    var result = mapping.map("  aws  ");

    assertThat(result).isEqualTo("amazon_web_services");
  }

  @Test
  @DisplayName("mapAll — Batch-Mapping mit Deduplizierung")
  void mapAllBatch() {
    var raw = List.of("aws", "k8s", "aws", "Java Framework");

    var results = mapping.mapAll(raw);

    assertThat(results).hasSize(3);
    assertThat(results).containsExactlyInAnyOrder(
      "amazon_web_services",
      "kubernetes",
      "java_framework"
    );
  }

  @Test
  @DisplayName("mapAll — leere Liste")
  void mapAllEmptyList() {
    var results = mapping.mapAll(List.of());

    assertThat(results).isEmpty();
  }

  @Test
  @DisplayName("Null/Empty-Handling: null wirft NullPointerException")
  void nullInput() {
    assertThatThrownBy(() -> mapping.map(null)).isInstanceOf(
      NullPointerException.class
    );
  }

  @Test
  @DisplayName("Leerer String → leerer Slug")
  void emptyInput() {
    var result = mapping.map("");

    assertThat(result).isEmpty();
  }
}
