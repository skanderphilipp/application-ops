package bentech.app.applicationops.core.service;

import bentech.app.applicationops.core.domain.*;
import bentech.app.applicationops.core.domain.enums.*;
import java.util.List;
import java.util.UUID;

/**
 * Golden Dataset — realistische Testdaten für alle Provider-Typen.
 * Deckt ab: INDIVIDUAL_FREELANCER, CONSULTING_COMPANY, AGENCY,
 *           SOFTWARE_SOLUTION, DELIVERY_TEAM.
 *
 * Verwendung: in GoldenPipelineTest, MatchingServiceTest, CaseServiceTest
 */
public final class GoldenFixtures {

  private GoldenFixtures() {}

  // ─── Providers ───────────────────────────────────────────

  /** Senior Java/Spring Architect — 12 Jahre Erfahrung */
  public static ProviderProfile skanderFreelancer() {
    return new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Skander Ben Abdelmalak")
      .setCurrentRole("Senior Software Architect")
      .setSeniority("SENIOR")
      .setSkills(List.of(
        "java", "spring", "spring-boot", "microservices", "kubernetes",
        "postgresql", "elasticsearch", "kafka", "api-design", "ddd",
        "event-sourcing", "gitops", "terraform", "aws", "azure",
        "typescript", "react", "angular", "graphql", "grpc"
      ))
      .setCertifications(List.of(
        "AWS Solutions Architect Professional",
        "CKAD: Certified Kubernetes Application Developer",
        "TOGAF 9 Certified"
      ))
      .setYearsOfExperience(12)
      .setSummary(
        "Full-stack architect with 12+ years building enterprise platforms. " +
        "Deep expertise in Spring ecosystem, cloud-native architectures, " +
        "and event-driven systems. Led multiple greenfield projects."
      )
      .setIndustries(List.of("FinTech", "AdTech", "GovTech"))
      .setTags(List.of("java", "spring", "cloud", "architecture"));
  }

  /** Mid-level Frontend Developer — 4 Jahre Erfahrung */
  public static ProviderProfile mariaFrontend() {
    return new ProviderProfile()
      .setType(ProviderType.INDIVIDUAL_FREELANCER)
      .setFullName("Maria Schmidt")
      .setCurrentRole("Frontend Developer")
      .setSeniority("MID")
      .setSkills(List.of(
        "react", "typescript", "css", "html", "nextjs",
        "jest", "storybook", "figma", "tailwind"
      ))
      .setYearsOfExperience(4)
      .setSummary(
        "Frontend developer focused on React and TypeScript. " +
        "Experience building design systems and accessible UIs."
      )
      .setIndustries(List.of("E-Commerce", "SaaS"));
  }

  /** Beratungsunternehmen — 25 Mitarbeiter */
  public static ProviderProfile bentechConsulting() {
    return new ProviderProfile()
      .setType(ProviderType.CONSULTING_COMPANY)
      .setCompanyName("bentech.app")
      .setCompanyDescription(
        "Boutique consulting firm specializing in enterprise Java, " +
        "cloud migration, and AI/LLM integration."
      )
      .setCompanyWebsite("https://bentech.app")
      .setTeamSize(25)
      .setServiceCategories(List.of(
        "Architecture Consulting", "Cloud Migration",
        "AI/LLM Integration", "Custom Development"
      ))
      .setIndustries(List.of("FinTech", "HealthTech", "GovTech"))
      .setSummary(
        "bentech.app delivers enterprise-grade software solutions " +
        "with a focus on cloud-native architectures and AI integration."
      )
      .setTags(List.of("java", "spring", "cloud", "ai", "consulting"));
  }

  /** Digitalagentur — 80 Mitarbeiter */
  public static ProviderProfile digitalAgency() {
    return new ProviderProfile()
      .setType(ProviderType.AGENCY)
      .setCompanyName("Creanum Digital GmbH")
      .setCompanyDescription(
        "Full-service digital agency with 80+ experts across " +
        "design, development, and marketing."
      )
      .setTeamSize(80)
      .setServiceCategories(List.of(
        "UX/UI Design", "Web Development", "Mobile Apps",
        "Digital Marketing", "Brand Strategy"
      ))
      .setIndustries(List.of("Retail", "Automotive", "Media"))
      .setSummary(
        "Creanum Digital creates award-winning digital experiences " +
        "for leading brands across DACH region."
      )
      .setTags(List.of("design", "web", "mobile", "marketing"));
  }

  /** Software-Lösung — Low-Code-Plattform */
  public static ProviderProfile reaktlySolution() {
    return new ProviderProfile()
      .setType(ProviderType.SOFTWARE_SOLUTION)
      .setCompanyName("Reaktly")
      .setCompanyDescription(
        "Low-Code-Plattform für Enterprise-Workflow-Automatisierung " +
        "mit integrierter KI-Engine."
      )
      .setCompanyWebsite("https://reaktly.io")
      .setServiceCategories(List.of(
        "Workflow Automation", "Process Mining", "Low-Code Platform"
      ))
      .setSummary(
        "Reaktly accelerates enterprise digitalization through " +
        "intelligent workflow automation."
      )
      .setTags(List.of("low-code", "automation", "bpmn", "ai"));
  }

  /** Delivery Team — 5 Entwickler */
  public static ProviderProfile deliveryTeam() {
    return new ProviderProfile()
      .setType(ProviderType.DELIVERY_TEAM)
      .setCompanyName("Team Phoenix")
      .setFullName("Dr. Anna Weber") // Team Lead
      .setTeamSize(5)
      .setSkills(List.of(
        "java", "spring", "angular", "postgresql", "docker", "kubernetes"
      ))
      .setYearsOfExperience(10)
      .setSummary(
        "Dedicated delivery team led by Dr. Anna Weber. " +
        "Full-stack capability, agile (Scrum), CI/CD pipeline."
      )
      .setTags(List.of("java", "angular", "agile", "devops"));
  }

  // ─── Offers ──────────────────────────────────────────────

  /** Konkrete Senior-API-Architect-Rolle */
  public static ProjectOffer seniorApiArchitectOffer() {
    return new ProjectOffer()
      .setTitle("Senior API Architect — Enterprise Integration Platform")
      .setDescription("""
        We are building a next-generation enterprise integration platform
        connecting 50+ internal services. Need a senior architect with deep
        experience in Java, Spring Boot, GraphQL, gRPC, Kafka, and API design.
        Cloud-native deployment on AWS. Event-driven architecture.
        Contract: 6-12 months, remote-friendly.
        """)
      .setOrigin(OfferOrigin.INBOUND)
      .setStatus(OfferStatus.NEW);
  }

  /** Mid-level Frontend Rolle */
  public static ProjectOffer frontendDeveloperOffer() {
    return new ProjectOffer()
      .setTitle("Frontend Developer — E-Commerce Platform")
      .setDescription("""
        Join our team building a modern e-commerce frontend.
        React, TypeScript, Next.js, Tailwind CSS.
        Design system implementation, accessibility (WCAG 2.1).
        3-6 month contract, fully remote.
        """)
      .setOrigin(OfferOrigin.INBOUND)
      .setStatus(OfferStatus.NEW);
  }

  /** Role with very niche skills — designed for partial match */
  public static ProjectOffer nicheDataScienceOffer() {
    return new ProjectOffer()
      .setTitle("MLOps Engineer — Computer Vision Platform")
      .setDescription("""
        Build and maintain ML pipelines for real-time computer vision.
        Required: Python, PyTorch, TensorFlow, CUDA, ONNX, Triton Inference Server.
        Plus: Kubernetes, Docker, MLflow.
        Contract: 12 months, on-site preferred.
        """)
      .setOrigin(OfferOrigin.INBOUND)
      .setStatus(OfferStatus.NEW);
  }

  /** Agency offering — wide scope */
  public static ProjectOffer digitalTransformationOffer() {
    return new ProjectOffer()
      .setTitle("Enterprise Digital Transformation — Full Rebrand + Platform")
      .setDescription("""
        Complete digital transformation for a traditional manufacturing company.
        Includes: brand redesign, web platform, mobile app, CMS integration,
        marketing automation. Budget: €500k+. Timeline: 18 months.
        Looking for a full-service agency with DACH experience.
        """)
      .setOrigin(OfferOrigin.INBOUND)
      .setStatus(OfferStatus.NEW);
  }

  // ─── Evidence Items ──────────────────────────────────────

  public static List<EvidenceItem> skanderEmploymentEvidence(UUID providerId) {
    return List.of(
      new EvidenceItem()
        .setProviderProfileId(providerId)
        .setEvidenceType(EvidenceType.EMPLOYMENT)
        .setTitle("Senior Architect")
        .setDescription("bentech.app — 4 years. Led architecture for FinTech platforms.")
        .setRelatedSkillConceptIds(List.of("java", "spring", "kubernetes", "kafka")),
      new EvidenceItem()
        .setProviderProfileId(providerId)
        .setEvidenceType(EvidenceType.EMPLOYMENT)
        .setTitle("Platform Engineer")
        .setDescription("MuleSoft/Salesforce — 3 years. API-led connectivity, iPaaS.")
        .setRelatedSkillConceptIds(List.of("api-design", "integration")),
      new EvidenceItem()
        .setProviderProfileId(providerId)
        .setEvidenceType(EvidenceType.CERTIFICATION)
        .setTitle("AWS Solutions Architect Professional")
        .setDescription("Valid through 2027")
        .setRelatedSkillConceptIds(List.of("aws")),
      new EvidenceItem()
        .setProviderProfileId(providerId)
        .setEvidenceType( EvidenceType.CERTIFICATION)
        .setTitle("CKAD: Certified Kubernetes Application Developer")
        .setDescription("CNCF certification")
        .setRelatedSkillConceptIds(List.of("kubernetes"))
    );
  }

  // ─── Valid / Invalid CV Data for Schema Testing ──────────

  /** Gültiges CV JSON nach cv-v2 Schema */
  public static String validCvV2(UUID providerId) {
    return """
      {
        "headline": "Senior Software Architect",
        "summary": "Experienced architect with 12 years in enterprise Java.",
        "skills": ["java", "spring", "kubernetes"],
        "experience": [
          {"title": "Senior Architect", "company": "bentech.app",
           "period": "2022–present", "description": "Led architecture for FinTech platforms."},
          {"title": "Platform Engineer", "company": "MuleSoft",
           "period": "2019–2022", "description": "API-led connectivity and iPaaS solutions."}
        ],
        "projects": [
          {"title": "ApplicationOps Engine", "description": "Headless matching engine",
           "technologies": ["Java 21", "Spring Boot", "pgvector"]}
        ],
        "certifications": ["AWS Solutions Architect Professional", "CKAD"],
        "tailoring": {"projectTitle": "Senior API Architect", "rationale": "Strong match"}
      }
      """;
  }

  /** Ungültiges CV — fehlende experience in cv-v2 */
  public static String invalidCvV2_MissingExperience() {
    return """
      {
        "headline": "Senior Developer",
        "summary": "Short summary.",
        "skills": ["java"]
      }
      """;
  }

  /** Ungültiges CV — leere headline */
  public static String invalidCvV2_EmptyHeadline() {
    return """
      {
        "headline": "",
        "summary": "Some summary",
        "skills": ["java"],
        "experience": [
          {"title": "Dev", "company": "ACME", "period": "2020–2023",
           "description": "Did development work there."}
        ]
      }
      """;
  }

  /** Gültiges Company Profile */
  public static String validCompanyProfile() {
    return """
      {
        "companyName": "bentech.app",
        "description": "Boutique consulting firm specializing in enterprise Java and cloud migration.",
        "serviceCategories": ["Architecture Consulting", "Cloud Migration"],
        "industries": ["FinTech", "HealthTech"],
        "teamSize": 25,
        "founded": "2020",
        "valueProposition": "Enterprise-grade solutions with startup agility"
      }
      """;
  }

  /** Gültiges Proposal */
  public static String validProposal() {
    return """
      {
        "projectTitle": "API Integration Platform",
        "providerName": "bentech.app",
        "executiveSummary": "We propose a cloud-native integration platform built on Spring Boot and Kafka. Our approach ensures scalability, resilience, and fast time-to-market through event-driven architecture and CI/CD pipelines.",
        "sections": [
          {"title": "Architecture", "content": "Event-driven microservices architecture with Kafka as the backbone, deployed on AWS EKS. API Gateway pattern for external connectivity."},
          {"title": "Timeline", "content": "Phase 1 (6 weeks): Core platform. Phase 2 (4 weeks): Service integration. Phase 3 (2 weeks): Handover and documentation."},
          {"title": "Team", "content": "2 senior architects, 3 senior developers, 1 DevOps engineer. Combined 50+ years of enterprise Java experience."}
        ],
        "pricing": {"currency": "EUR", "amount": 180000, "type": "fixed"},
        "timeline": "12 weeks"
      }
      """;
  }
}
