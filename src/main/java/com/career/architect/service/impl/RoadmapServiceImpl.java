package com.career.architect.service.impl;

import com.career.architect.entity.RoadmapCache;
import com.career.architect.repository.RoadmapCacheRepository;
import com.career.architect.service.GeminiClient;
import com.career.architect.service.RoadmapResponse;
import com.career.architect.service.RoadmapResponse.RoadmapGraphEdge;
import com.career.architect.service.RoadmapResponse.RoadmapGraphItem;
import com.career.architect.service.RoadmapResponse.RoadmapGraphPhase;
import com.career.architect.service.RoadmapService;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.*;

@Service
public class RoadmapServiceImpl implements RoadmapService {

    private static final Map<String, RoadmapResponse> PRESET_ROADMAPS = createPresets();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final GeminiClient geminiClient;
    private final RoadmapCacheRepository roadmapCacheRepository;

    public RoadmapServiceImpl(GeminiClient geminiClient, RoadmapCacheRepository roadmapCacheRepository) {
        this.geminiClient = geminiClient;
        this.roadmapCacheRepository = roadmapCacheRepository;
    }

    @Override
    public RoadmapResponse generateRoadmap(String skillOrRole) {
        if (skillOrRole == null || skillOrRole.isBlank()) {
            skillOrRole = "Software Developer";
        }

        String normalized = skillOrRole.trim().toLowerCase();

        // 1. Check preset (instant, no API call)
        if (PRESET_ROADMAPS.containsKey(normalized)) {
            return PRESET_ROADMAPS.get(normalized);
        }

        // 2. Check cache
        RoadmapResponse cachedRoadmap = getCachedRoadmap(normalized, skillOrRole);
        if (cachedRoadmap != null) {
            return cachedRoadmap;
        }

        // 3. Call Gemini AI
        RoadmapResponse aiRoadmap = buildAIDrivenRoadmap(skillOrRole, normalized);
        if (aiRoadmap != null) {
            return aiRoadmap;
        }

        // 4. Generic fallback
        return buildCustomRoadmap(skillOrRole);
    }

    private RoadmapResponse getCachedRoadmap(String normalized, String skillOrRole) {
        if (normalized == null) return null;
        return roadmapCacheRepository.findById(normalized)
                .flatMap(cache -> Optional.ofNullable(cache.getJson()))
                .map(json -> {
                    try {
                        return parseRoadmapJson(json, skillOrRole);
                    } catch (JsonProcessingException e) {
                        return null;
                    }
                })
                .orElse(null);
    }

    private RoadmapResponse buildAIDrivenRoadmap(String skillOrRole, String normalizedSkill) {
        try {
            Optional<String> optionalOutput = geminiClient.generateText(buildGeminiPrompt(skillOrRole));
            if (optionalOutput.isEmpty()) return null;

            String rawOutput = optionalOutput.get();
            String jsonPayload = extractFirstJsonBlock(rawOutput);
            if (jsonPayload == null) return null;

            RoadmapResponse aiResponse = parseRoadmapJson(jsonPayload, skillOrRole);
            if (aiResponse == null) return null;

            aiResponse.setTitle(skillOrRole + " Roadmap");
            aiResponse.setDescription("AI-generated structured roadmap for " + skillOrRole + " from beginner to advanced.");
            saveRoadmapToCache(normalizedSkill, jsonPayload);
            return aiResponse;
        } catch (Exception ex) {
            return null;
        }
    }

    private void saveRoadmapToCache(String normalizedSkill, String jsonPayload) {
        try {
            roadmapCacheRepository.save(new RoadmapCache(normalizedSkill, jsonPayload));
        } catch (Exception ignored) {}
    }

    private static String buildGeminiPrompt(String skillName) {
        return "You are a Senior Curriculum Architect. Generate a comprehensive beginner-to-advanced learning roadmap for: \"" + skillName + "\".\n\n"
             + "Rules:\n"
             + "- Exactly 3 phases: 'Level 1: Foundation (Weeks 1-4)', 'Level 2: Core Proficiency (Weeks 5-10)', 'Level 3: Advanced & Professional (Weeks 11+)'\n"
             + "- Each phase must have 5-8 items with unique IDs (f1-f8, c1-c8, a1-a8)\n"
             + "- Edges connect sequential items across phases (f1->c1, f2->c2, etc.)\n"
             + "- Items must be specific technical topics for \"" + skillName + "\", not generic\n\n"
             + "Return ONLY this JSON (no markdown, no extra text):\n"
             + "{\n"
             + "  \"skill\": \"" + skillName + "\",\n"
             + "  \"roadmap\": [\n"
             + "    { \"phase\": \"Level 1: Foundation (Weeks 1-4)\", \"items\": ["
             + "{ \"id\": \"f1\", \"label\": \"Topic\", \"description\": \"What and why\", \"type\": \"prerequisite\" }] },\n"
             + "    { \"phase\": \"Level 2: Core Proficiency (Weeks 5-10)\", \"items\": ["
             + "{ \"id\": \"c1\", \"label\": \"Topic\", \"description\": \"What and why\", \"type\": \"must-learn\" }] },\n"
             + "    { \"phase\": \"Level 3: Advanced & Professional (Weeks 11+)\", \"items\": ["
             + "{ \"id\": \"a1\", \"label\": \"Topic\", \"description\": \"What and why\", \"type\": \"advanced\" }] }\n"
             + "  ],\n"
             + "  \"edges\": [{ \"from\": \"f1\", \"to\": \"c1\" }]\n"
             + "}";
    }

    private static @Nullable String extractFirstJsonBlock(@Nullable String text) {
        if (text == null) return null;
        int start = text.indexOf('{');
        if (start < 0) return null;
        int depth = 0;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return text.substring(start, i + 1).trim();
            }
        }
        return null;
    }

    private static RoadmapResponse parseRoadmapJson(String jsonPayload, String skillName) throws JsonProcessingException {
        Map<String, Object> root = OBJECT_MAPPER.readValue(jsonPayload, new TypeReference<>() {});
        Object roadmapValue = root.get("roadmap");
        List<RoadmapGraphPhase> roadmap = new ArrayList<>();

        if (roadmapValue instanceof List<?> roadmapList) {
            for (Object rawPhase : roadmapList) {
                if (!(rawPhase instanceof Map<?, ?> phaseMap)) continue;
                RoadmapGraphPhase phase = new RoadmapGraphPhase();
                phase.setPhase(asText(phaseMap.get("phase"), "Phase"));
                List<RoadmapGraphItem> items = new ArrayList<>();
                Object rawItems = phaseMap.get("items");
                if (rawItems instanceof List<?> itemList) {
                    for (Object rawItem : itemList) {
                        if (!(rawItem instanceof Map<?, ?> itemMap)) continue;
                        RoadmapGraphItem item = new RoadmapGraphItem();
                        item.setId(asText(itemMap.get("id"), "item-" + items.size()));
                        item.setLabel(asText(itemMap.get("label"), "Untitled topic"));
                        item.setDescription(asText(itemMap.get("description"), ""));
                        item.setType(asText(itemMap.get("type"), "must-learn"));
                        items.add(item);
                    }
                }
                phase.setItems(items);
                roadmap.add(phase);
            }
        }

        if (roadmap.isEmpty()) return null;

        // Auto-generate edges if none provided
        List<RoadmapGraphEdge> edges = new ArrayList<>();
        Object edgesValue = root.get("edges");
        if (edgesValue instanceof List<?> edgeList) {
            for (Object rawEdge : edgeList) {
                if (!(rawEdge instanceof Map<?, ?> edgeMap)) continue;
                RoadmapGraphEdge edge = new RoadmapGraphEdge();
                edge.setFrom(asText(edgeMap.get("from"), null));
                edge.setTo(asText(edgeMap.get("to"), null));
                String edgeId = asText(edgeMap.get("id"), null);
                if (edgeId == null && edge.getFrom() != null && edge.getTo() != null) {
                    edgeId = edge.getFrom() + "-" + edge.getTo();
                }
                edge.setId(edgeId);
                if (edge.getFrom() != null && edge.getTo() != null) edges.add(edge);
            }
        }
        // If no edges returned, auto-connect phases sequentially
        if (edges.isEmpty() && roadmap.size() > 1) {
            for (int p = 0; p < roadmap.size() - 1; p++) {
                List<RoadmapGraphItem> curItems = roadmap.get(p).getItems();
                List<RoadmapGraphItem> nextItems = roadmap.get(p + 1).getItems();
                int count = Math.min(curItems.size(), nextItems.size());
                for (int i = 0; i < count; i++) {
                    RoadmapGraphEdge e = new RoadmapGraphEdge();
                    e.setFrom(curItems.get(i).getId());
                    e.setTo(nextItems.get(i).getId());
                    e.setId(curItems.get(i).getId() + "-" + nextItems.get(i).getId());
                    edges.add(e);
                }
            }
        }

        RoadmapResponse result = new RoadmapResponse();
        result.setTitle(skillName + " Roadmap");
        result.setDescription("Beginner to advanced roadmap for " + skillName + ".");
        result.setRoadmap(roadmap);
        result.setEdges(edges);
        return result;
    }

    private static String asText(Object value, String fallback) {
        return value instanceof String str && !str.isBlank() ? str : fallback;
    }

    // ───────────────────────── PRESETS (all 47 skills, graph format) ──────────────────────────

    private static Map<String, RoadmapResponse> createPresets() {
        Map<String, RoadmapResponse> p = new LinkedHashMap<>();

        // ── ROLE-BASED ──
        p.put("frontend", preset("Frontend Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","HTML5 Semantics","Structure web pages with semantic tags for accessibility and SEO"),
                    item("f2","CSS3 & Flexbox/Grid","Master layout systems used in every modern UI"),
                    item("f3","JavaScript ES6+","Core language: closures, promises, async/await, modules"),
                    item("f4","Browser DevTools","Debug, inspect network requests and DOM in Chrome"),
                    item("f5","Responsive Design","Media queries, mobile-first approach, viewport units"),
                    item("f6","Git & GitHub","Version control fundamentals for collaborative coding")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","React 18 & Hooks","useState, useEffect, custom hooks, context API"),
                    item("c2","TypeScript","Type safety in components, interfaces, generics"),
                    item("c3","State Management","Redux Toolkit / Zustand for scalable state"),
                    item("c4","REST & GraphQL APIs","Axios, fetch, React Query for server state"),
                    item("c5","Testing","Jest + React Testing Library, unit & integration tests"),
                    item("c6","Vite & Build Tools","Bundling, code splitting, environment variables")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Next.js / SSR","Server-side rendering, ISR, App Router"),
                    item("a2","Performance Optimization","Lighthouse, lazy loading, Web Vitals"),
                    item("a3","Micro-frontends","Module federation, monorepo with Turborepo"),
                    item("a4","CI/CD Pipelines","GitHub Actions, Vercel/Netlify automated deploys"),
                    item("a5","Accessibility (a11y)","WCAG 2.1, ARIA, screen reader testing"),
                    item("a6","WebSockets & Real-time","Socket.io, Server-Sent Events")))));

        p.put("backend", preset("Backend Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Core Language (Java/Node/Python)","Pick one backend language and master its runtime model"),
                    item("f2","HTTP & REST Fundamentals","Methods, status codes, headers, REST conventions"),
                    item("f3","Databases: SQL Basics","SELECT, JOIN, indexes, normalization in PostgreSQL"),
                    item("f4","Git & Version Control","Branching, merging, pull requests"),
                    item("f5","Linux CLI","Navigate filesystem, manage processes, write shell scripts"),
                    item("f6","Spring Boot / Express / FastAPI","Framework basics: routing, controllers, middleware")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","JPA / ORM","Hibernate entity mapping, lazy loading, N+1 prevention"),
                    item("c2","Authentication & Security","JWT, OAuth2, Spring Security / Passport.js"),
                    item("c3","Caching","Redis for session, query, and API response caching"),
                    item("c4","Message Queues","Kafka / RabbitMQ for async event-driven architecture"),
                    item("c5","API Design Patterns","Pagination, versioning, error handling, OpenAPI"),
                    item("c6","Testing","Unit + integration tests, Testcontainers")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Microservices Architecture","Service decomposition, inter-service communication"),
                    item("a2","Docker & Kubernetes","Containerization, Helm charts, HPA"),
                    item("a3","Observability","Prometheus, Grafana, distributed tracing with Zipkin"),
                    item("a4","Database Scaling","Read replicas, sharding, connection pooling"),
                    item("a5","Cloud Deployment","AWS ECS / GCP Cloud Run, IAM, VPC"),
                    item("a6","System Design","CAP theorem, consistent hashing, rate limiting")))));

        p.put("full stack", preset("Full Stack Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","HTML/CSS/JS Trio","Foundation of every web application"),
                    item("f2","React Fundamentals","Build reusable component-based UIs"),
                    item("f3","Node.js / Spring Boot","Server-side framework basics"),
                    item("f4","PostgreSQL Basics","CRUD operations, schema design"),
                    item("f5","Git & CLI","Collaborative coding and server management"),
                    item("f6","HTTP & APIs","Request/response cycle, REST design")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Full-Stack Auth","JWT sessions, protected routes front+back"),
                    item("c2","React + Backend Integration","Axios, CORS, env configs"),
                    item("c3","ORM & Migrations","JPA/Prisma, schema versioning"),
                    item("c4","File Uploads","Multipart forms, cloud storage (S3)"),
                    item("c5","WebSockets","Real-time features with STOMP/Socket.io"),
                    item("c6","Testing","Frontend unit tests + backend integration tests")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Docker Compose","Multi-service local + production orchestration"),
                    item("a2","CI/CD","Automated pipelines: build, test, deploy"),
                    item("a3","Next.js SSR + API Routes","Unified full-stack React framework"),
                    item("a4","Monitoring & Logging","Structured logs, error tracking, APM"),
                    item("a5","Scalability Patterns","Load balancing, caching layers, CDN"),
                    item("a6","System Design","Design scalable systems in interviews and real projects")))));

        p.put("devops", preset("DevOps Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Linux & Shell Scripting","bash, cron, process management, systemd"),
                    item("f2","Networking Fundamentals","TCP/IP, DNS, HTTP, firewalls, VPN"),
                    item("f3","Git & Branching Strategies","GitFlow, trunk-based development"),
                    item("f4","Docker","Images, containers, volumes, Compose"),
                    item("f5","YAML & JSON","Config file formats used in all DevOps tools"),
                    item("f6","Cloud Fundamentals","AWS/GCP/Azure: compute, storage, IAM basics")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","CI/CD Pipelines","GitHub Actions, Jenkins, ArgoCD"),
                    item("c2","Kubernetes","Pods, deployments, services, ingress, Helm"),
                    item("c3","Infrastructure as Code","Terraform, Pulumi for repeatable envs"),
                    item("c4","Monitoring & Alerting","Prometheus, Grafana, PagerDuty"),
                    item("c5","Log Management","ELK Stack, Loki, structured logging"),
                    item("c6","Secrets Management","HashiCorp Vault, AWS Secrets Manager")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","GitOps","ArgoCD / FluxCD for declarative deployments"),
                    item("a2","Service Mesh","Istio/Linkerd for observability and mTLS"),
                    item("a3","FinOps","Cost optimization, spot instances, autoscaling"),
                    item("a4","Security (DevSecOps)","SAST, DAST, vulnerability scanning in pipelines"),
                    item("a5","Multi-Cloud","Cross-cloud networking, failover, disaster recovery"),
                    item("a6","Platform Engineering","Internal developer platforms, golden paths")))));

        p.put("devsecops", preset("DevSecOps Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Security Fundamentals","OWASP Top 10, CVEs, threat modeling"),
                    item("f2","Linux Hardening","File permissions, sudoers, SELinux, auditing"),
                    item("f3","Docker Security","Non-root containers, image scanning, read-only FS"),
                    item("f4","Git & Secrets","Pre-commit hooks, git-secrets, .gitignore discipline"),
                    item("f5","Network Security","Firewalls, VPC, zero-trust, TLS/mTLS"),
                    item("f6","CI/CD Basics","GitHub Actions pipeline fundamentals")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","SAST Tools","SonarQube, Semgrep, Checkmarx integration in CI"),
                    item("c2","DAST Tools","OWASP ZAP, Burp Suite for dynamic testing"),
                    item("c3","Container Security","Trivy, Snyk, Anchore image scanning"),
                    item("c4","IaC Security","Checkov, tfsec for Terraform security"),
                    item("c5","Secrets Management","Vault, AWS Secrets Manager, sealed secrets"),
                    item("c6","Compliance as Code","OPA, Gatekeeper, policy enforcement")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Cloud Security Posture","AWS Security Hub, CSPM tools"),
                    item("a2","Zero Trust Architecture","SPIFFE, service mesh mTLS"),
                    item("a3","Incident Response","SIEM, SOAR, forensics playbooks"),
                    item("a4","Penetration Testing","Red teaming, ethical hacking certifications"),
                    item("a5","Supply Chain Security","SBOM, Sigstore, Cosign image signing"),
                    item("a6","SOC 2 / ISO 27001","Compliance frameworks for enterprise security")))));

        p.put("data analyst", preset("Data Analyst",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","SQL Mastery","Complex JOINs, window functions, CTEs in PostgreSQL"),
                    item("f2","Excel / Google Sheets","Pivot tables, VLOOKUP, data cleaning"),
                    item("f3","Statistics Basics","Mean, median, standard deviation, distributions"),
                    item("f4","Python Basics","Syntax, data types, file handling for data tasks"),
                    item("f5","Data Visualization","Matplotlib, Seaborn, Tableau/Power BI fundamentals"),
                    item("f6","Business Metrics","KPIs, funnels, cohort analysis")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Pandas & NumPy","DataFrame manipulation, aggregation, cleaning"),
                    item("c2","A/B Testing","Hypothesis testing, p-values, confidence intervals"),
                    item("c3","Advanced SQL","Query optimization, explain plans, indexing"),
                    item("c4","Dashboard Building","Tableau/Power BI/Metabase for stakeholder reports"),
                    item("c5","Data Pipeline Basics","ETL concepts, Airflow introduction"),
                    item("c6","Storytelling with Data","Presenting insights to non-technical audiences")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Machine Learning Basics","Regression, classification for predictive analytics"),
                    item("a2","Cloud Data Warehouses","BigQuery, Snowflake, Redshift"),
                    item("a3","dbt (Data Build Tool)","Transform data in warehouse with version control"),
                    item("a4","Real-time Analytics","Kafka + Spark Streaming, Flink"),
                    item("a5","Data Governance","Lineage, cataloging, data quality frameworks"),
                    item("a6","Advanced Visualization","D3.js, custom dashboards, geospatial analysis")))));

        p.put("ai engineer", preset("AI Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Python for AI","NumPy, pandas, Jupyter notebooks"),
                    item("f2","Math for ML","Linear algebra, calculus, probability"),
                    item("f3","Machine Learning Basics","Scikit-learn, regression, classification, evaluation"),
                    item("f4","Deep Learning Intro","Neural networks, backpropagation, activation functions"),
                    item("f5","PyTorch / TensorFlow","Framework basics, tensors, autograd"),
                    item("f6","Git & Experiment Tracking","MLflow, DVC for reproducible experiments")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","LLMs & Transformers","Architecture of GPT, BERT, attention mechanism"),
                    item("c2","Prompt Engineering","Few-shot, chain-of-thought, system prompts"),
                    item("c3","RAG (Retrieval Augmented Generation)","Vector DBs, embeddings, LangChain4j"),
                    item("c4","Fine-tuning","LoRA, PEFT, dataset preparation"),
                    item("c5","AI APIs","Gemini, OpenAI, Anthropic API integration"),
                    item("c6","Vector Databases","Pinecone, Weaviate, pgvector")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","AI Agents & Tool Use","Function calling, ReAct framework, multi-agent"),
                    item("a2","Model Evaluation","BLEU, ROUGE, human eval, red-teaming"),
                    item("a3","MLOps","Kubeflow, Vertex AI, model serving with TorchServe"),
                    item("a4","Multimodal AI","Vision-language models, audio-text, embeddings"),
                    item("a5","AI Safety & Alignment","RLHF, Constitutional AI, guardrails"),
                    item("a6","Production AI Systems","Latency optimization, batching, caching, observability")))));

        p.put("ai and data scientist", preset("AI & Data Scientist",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Python & Data Tools","Pandas, NumPy, Matplotlib, Jupyter"),
                    item("f2","Statistics & Probability","Distributions, Bayesian thinking, hypothesis tests"),
                    item("f3","ML Fundamentals","Supervised/unsupervised learning, scikit-learn"),
                    item("f4","Feature Engineering","Encoding, scaling, selection, imputation"),
                    item("f5","SQL for Data Science","Analytical queries, aggregations, window functions"),
                    item("f6","Data Wrangling","Cleaning, outliers, missing values, EDA")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Deep Learning","CNN, RNN, LSTM, attention with PyTorch"),
                    item("c2","NLP","Text preprocessing, transformers, sentiment analysis"),
                    item("c3","Computer Vision","Image classification, object detection, segmentation"),
                    item("c4","Model Evaluation & Tuning","Cross-validation, hyperparameter search, metrics"),
                    item("c5","Time Series Analysis","ARIMA, Prophet, LSTM forecasting"),
                    item("c6","Experiment Tracking","MLflow, Weights & Biases")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","LLMs & Generative AI","Fine-tuning, RAG, prompt engineering"),
                    item("a2","MLOps & Deployment","Docker, FastAPI serving, CI/CD for models"),
                    item("a3","Causal Inference","A/B testing, causal graphs, counterfactuals"),
                    item("a4","Reinforcement Learning","Q-learning, policy gradients, OpenAI Gym"),
                    item("a5","Big Data","Spark, Dask, distributed training"),
                    item("a6","Research & Publications","Paper reading, Arxiv, implementing SOTA models")))));

        p.put("data engineer", preset("Data Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Python for Data","pandas, boto3, file I/O, scripting"),
                    item("f2","SQL Advanced","Window functions, query optimization, DDL/DML"),
                    item("f3","Data Modeling","Star schema, snowflake, normalization"),
                    item("f4","Linux & Bash","File processing, cron jobs, data automation"),
                    item("f5","Cloud Basics","AWS S3, GCS, Azure Blob storage"),
                    item("f6","Git & CI Basics","Version control for data pipelines")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Apache Spark","PySpark, Spark SQL, RDD vs DataFrame"),
                    item("c2","Apache Kafka","Producers, consumers, topics, stream processing"),
                    item("c3","Airflow","DAGs, operators, scheduling, monitoring"),
                    item("c4","dbt","Data transformation, tests, documentation in warehouse"),
                    item("c5","Data Warehousing","Snowflake, BigQuery, Redshift design patterns"),
                    item("c6","ETL vs ELT","Pipeline patterns, Fivetran, Airbyte")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Lakehouse Architecture","Delta Lake, Apache Iceberg, data lake patterns"),
                    item("a2","Real-time Pipelines","Spark Structured Streaming, Flink"),
                    item("a3","Data Quality","Great Expectations, Monte Carlo, data contracts"),
                    item("a4","Infrastructure as Code","Terraform for data infra, Kubernetes for Spark"),
                    item("a5","Data Governance","Lineage, cataloging, GDPR compliance"),
                    item("a6","Cost Optimization","Query profiling, partition pruning, storage tiering")))));

        p.put("android", preset("Android Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Kotlin Basics","Syntax, null safety, coroutines, data classes"),
                    item("f2","Android Studio","IDE setup, emulator, Logcat, APK structure"),
                    item("f3","UI with XML / Compose","Views, ViewGroups, Jetpack Compose basics"),
                    item("f4","Activity & Fragment Lifecycle","Back stack, configuration changes"),
                    item("f5","RecyclerView & Adapters","List UIs with ViewHolder pattern"),
                    item("f6","Gradle & Dependency Management","Build configs, dependencies, flavors")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Jetpack Compose","Composables, state, recomposition, navigation"),
                    item("c2","MVVM Architecture","ViewModel, LiveData, StateFlow"),
                    item("c3","Room Database","SQLite abstraction, DAOs, migrations"),
                    item("c4","Retrofit & Networking","REST API calls, OkHttp, coroutines"),
                    item("c5","Hilt (Dependency Injection)","Module setup, @Inject, @HiltViewModel"),
                    item("c6","Testing","Unit tests with JUnit, UI tests with Espresso")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Performance Profiling","Memory leaks, ANR analysis, Systrace"),
                    item("a2","Offline-first Architecture","WorkManager, DataStore, sync strategies"),
                    item("a3","Firebase Integration","Auth, Firestore, Cloud Messaging"),
                    item("a4","Play Store Publishing","Signing, app bundles, staged rollouts"),
                    item("a5","Kotlin Multiplatform","Shared code with iOS via KMP"),
                    item("a6","Security","Keystore, biometric auth, certificate pinning")))));

        p.put("machine learning", preset("Machine Learning Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Python Essentials","NumPy, pandas, Matplotlib, Jupyter"),
                    item("f2","Linear Algebra & Calculus","Vectors, matrices, gradients for optimization"),
                    item("f3","Probability & Statistics","Distributions, Bayes theorem, MLE"),
                    item("f4","Scikit-learn","Pipelines, preprocessing, model selection"),
                    item("f5","Supervised Learning","Regression, classification, decision trees, SVM"),
                    item("f6","Model Evaluation","Confusion matrix, ROC-AUC, cross-validation")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Deep Learning with PyTorch","Tensors, autograd, custom layers"),
                    item("c2","CNN & Computer Vision","Image classification, transfer learning"),
                    item("c3","NLP & Transformers","BERT, tokenization, fine-tuning HuggingFace"),
                    item("c4","Feature Engineering","Encoding, selection, dimensionality reduction (PCA)"),
                    item("c5","Hyperparameter Tuning","Optuna, grid/random search, Bayesian opt"),
                    item("c6","Experiment Tracking","MLflow, Weights & Biases, reproducibility")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","LLMs & Generative Models","GPT fine-tuning, diffusion models, RAG"),
                    item("a2","Model Deployment","FastAPI, TorchServe, Docker, Kubernetes"),
                    item("a3","MLOps","Kubeflow, Vertex AI, automated retraining pipelines"),
                    item("a4","Reinforcement Learning","Markov Decision Processes, Q-learning, PPO"),
                    item("a5","Federated Learning","Privacy-preserving ML, differential privacy"),
                    item("a6","Research Skills","Paper implementation, Arxiv, conference contributions")))));

        p.put("postgresql", preset("PostgreSQL Expert",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","SQL Fundamentals","SELECT, INSERT, UPDATE, DELETE, WHERE, ORDER BY"),
                    item("f2","Data Types & Schemas","VARCHAR, JSONB, arrays, ENUM, UUID"),
                    item("f3","Table Design","Primary keys, foreign keys, constraints, normalization"),
                    item("f4","Indexes","B-tree, Hash, GIN, GiST - when and why to use each"),
                    item("f5","psql CLI","Connect, run queries, import/export data"),
                    item("f6","Transactions","ACID properties, BEGIN/COMMIT/ROLLBACK")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Advanced Queries","CTEs, window functions, LATERAL joins"),
                    item("c2","Query Optimization","EXPLAIN ANALYZE, seq scan vs index scan"),
                    item("c3","Stored Procedures & Functions","PL/pgSQL, triggers, event-driven logic"),
                    item("c4","Full-Text Search","tsvector, tsquery, ranking results"),
                    item("c5","JSONB Operations","Querying nested JSON, GIN indexes on JSONB"),
                    item("c6","Partitioning","Range, list, hash partitioning for large tables")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Replication","Streaming replication, logical replication, failover"),
                    item("a2","Connection Pooling","PgBouncer configuration and pool modes"),
                    item("a3","pgvector Extension","Vector similarity search for AI/ML workloads"),
                    item("a4","High Availability","Patroni, Pacemaker, automated failover"),
                    item("a5","Vacuuming & Bloat","autovacuum tuning, table bloat management"),
                    item("a6","Monitoring","pg_stat_*, pgBadger, Prometheus postgres_exporter")))));

        p.put("ios", preset("iOS Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Swift Basics","Optionals, closures, protocols, generics"),
                    item("f2","Xcode","Simulator, debugger, Interface Builder"),
                    item("f3","UIKit Fundamentals","View controllers, Auto Layout, storyboards"),
                    item("f4","SwiftUI Basics","Views, state, bindings, previews"),
                    item("f5","App Lifecycle","AppDelegate, SceneDelegate, background tasks"),
                    item("f6","Swift Package Manager","Adding and managing dependencies")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","SwiftUI Advanced","Navigation, lists, gestures, animations"),
                    item("c2","Combine Framework","Publishers, subscribers, reactive data flows"),
                    item("c3","Core Data","Persistent storage, NSManagedObject, migrations"),
                    item("c4","Networking","URLSession, Codable, async/await"),
                    item("c5","MVVM Architecture","ObservableObject, @StateObject, @Published"),
                    item("c6","Testing","XCTest, UI tests, snapshot testing")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","App Store Publishing","Certificates, provisioning, review guidelines"),
                    item("a2","Performance","Instruments, memory leaks, frame rate optimization"),
                    item("a3","Widgets & Extensions","WidgetKit, App Clips, Share Extensions"),
                    item("a4","CoreML & Vision","On-device ML inference, image recognition"),
                    item("a5","Security","Keychain, SSL pinning, biometric authentication"),
                    item("a6","Accessibility","VoiceOver, Dynamic Type, inclusive design")))));

        p.put("blockchain", preset("Blockchain Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Blockchain Fundamentals","Distributed ledger, consensus, immutability"),
                    item("f2","Cryptography Basics","Hash functions, digital signatures, public/private keys"),
                    item("f3","Bitcoin & Ethereum","Architecture differences, UTXO vs account model"),
                    item("f4","Web3 Concepts","Wallets, gas, transactions, blocks"),
                    item("f5","Solidity Basics","Variables, functions, modifiers, events"),
                    item("f6","Remix IDE","Browser-based Solidity development and testing")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Smart Contract Development","ERC-20, ERC-721 (NFT), access control"),
                    item("c2","Hardhat / Truffle","Local blockchain, testing, deployment scripts"),
                    item("c3","Web3.js / Ethers.js","Frontend interaction with contracts"),
                    item("c4","IPFS & Decentralized Storage","Content-addressed storage for NFT metadata"),
                    item("c5","DeFi Protocols","Uniswap, Aave, liquidity pools, AMM"),
                    item("c6","Security Auditing","Re-entrancy, overflow, flash loan attacks")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Layer 2 Solutions","Polygon, Optimism, Arbitrum, rollups"),
                    item("a2","Cross-chain Bridges","Interoperability, wrapped tokens"),
                    item("a3","DAOs","Governance tokens, voting mechanisms, Snapshot"),
                    item("a4","ZK Proofs","Zero-knowledge concepts, zkSNARKs, zkRollups"),
                    item("a5","Hyperledger Fabric","Enterprise blockchain for permissioned networks"),
                    item("a6","Tokenomics & Auditing","Economic design, formal verification")))));

        p.put("qa", preset("QA Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Testing Fundamentals","Test types: unit, integration, E2E, regression"),
                    item("f2","Test Case Design","Equivalence partitioning, boundary analysis"),
                    item("f3","Bug Reporting","Writing clear bug reports in Jira/GitHub Issues"),
                    item("f4","Manual Testing","Exploratory testing, test plans, checklists"),
                    item("f5","API Testing with Postman","REST API verification, assertions, collections"),
                    item("f6","Git Basics","Branching, PRs, understanding changelogs")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Selenium / Playwright","Browser automation, locators, page objects"),
                    item("c2","Test Frameworks","JUnit/TestNG, pytest, Mocha structure"),
                    item("c3","CI Integration","Running tests in GitHub Actions pipelines"),
                    item("c4","Performance Testing","JMeter, k6 for load and stress testing"),
                    item("c5","Mobile Testing","Appium, device farms, gestures"),
                    item("c6","Test Reporting","Allure, HTML reports, flaky test management")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Contract Testing","Pact for microservice consumer-driven contracts"),
                    item("a2","Security Testing","OWASP ZAP, DAST in CI pipelines"),
                    item("a3","Accessibility Testing","axe-core, screen reader automation"),
                    item("a4","AI-powered Testing","Testim, Mabl, visual regression with Percy"),
                    item("a5","Chaos Engineering","Chaos Monkey, fault injection testing"),
                    item("a6","QA Leadership","Test strategy, team mentoring, metrics dashboards")))));

        p.put("software architect", preset("Software Architect",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","SOLID Principles","SRP, OCP, LSP, ISP, DIP with real examples"),
                    item("f2","Design Patterns","GoF patterns: Factory, Strategy, Observer, Decorator"),
                    item("f3","Domain-Driven Design","Bounded contexts, aggregates, ubiquitous language"),
                    item("f4","REST & API Design","Resource modeling, versioning, HATEOAS"),
                    item("f5","Database Design","Relational vs NoSQL trade-offs, data modeling"),
                    item("f6","Distributed Systems Basics","CAP theorem, consistency models")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Microservices Architecture","Decomposition patterns, service mesh, API gateways"),
                    item("c2","Event-Driven Architecture","CQRS, Event Sourcing, Kafka"),
                    item("c3","Cloud Architecture","AWS/GCP Well-Architected Framework"),
                    item("c4","Security Architecture","Zero trust, defense in depth, threat modeling"),
                    item("c5","Performance & Scalability","Caching strategies, CDN, load balancing"),
                    item("c6","ADRs","Architecture Decision Records and documentation")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Platform Engineering","Internal developer platforms, golden paths"),
                    item("a2","Technical Debt Management","Refactoring strategies, strangler fig pattern"),
                    item("a3","C4 Model & Arc42","Communicating architecture to stakeholders"),
                    item("a4","SRE Practices","Error budgets, SLOs, chaos engineering"),
                    item("a5","Multi-tenant SaaS","Isolation models, tenant routing, data segregation"),
                    item("a6","Technology Radar","Evaluating emerging tech for adoption")))));

        p.put("cyber security", preset("Cyber Security Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Networking Fundamentals","OSI model, TCP/IP, DNS, HTTP, SSL/TLS"),
                    item("f2","Linux & Windows Security","Permissions, auditing, hardening guides"),
                    item("f3","Cryptography","Symmetric/asymmetric encryption, PKI, certificates"),
                    item("f4","OWASP Top 10","Injection, XSS, CSRF, IDOR, misconfiguration"),
                    item("f5","Security Concepts","CIA triad, authentication, authorization, AAA"),
                    item("f6","Basic Scripting","Python/Bash for automation and recon")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Penetration Testing","Metasploit, Burp Suite, Kali Linux, enumeration"),
                    item("c2","Vulnerability Assessment","Nessus, OpenVAS, CVE analysis"),
                    item("c3","SIEM & Log Analysis","Splunk, Elasticsearch, threat hunting"),
                    item("c4","Incident Response","Containment, eradication, forensics"),
                    item("c5","Cloud Security","AWS Security Hub, IAM policies, GuardDuty"),
                    item("c6","Malware Analysis","Static/dynamic analysis, sandbox environments")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Red Team Operations","Advanced TTPs, C2 frameworks, lateral movement"),
                    item("a2","Zero Trust Architecture","SPIFFE, BeyondCorp, micro-segmentation"),
                    item("a3","Security Architecture","Enterprise-wide security design"),
                    item("a4","Threat Intelligence","CTI platforms, IOCs, threat actor profiling"),
                    item("a5","Certifications Path","OSCP, CEH, CISSP, CISM roadmap"),
                    item("a6","Compliance & GRC","GDPR, ISO 27001, NIST framework")))));

        p.put("ux design", preset("UX Designer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Design Principles","Color theory, typography, layout, Gestalt principles"),
                    item("f2","User Research Methods","Interviews, surveys, contextual inquiry"),
                    item("f3","Wireframing","Lo-fi sketches, paper prototypes, Balsamiq"),
                    item("f4","Figma Basics","Frames, components, auto layout, styles"),
                    item("f5","Information Architecture","Sitemaps, card sorting, navigation patterns"),
                    item("f6","Accessibility Basics","WCAG 2.1, color contrast, keyboard nav")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Interaction Design","Microinteractions, transitions, feedback loops"),
                    item("c2","Prototyping","Hi-fi Figma prototypes, click-through demos"),
                    item("c3","Usability Testing","Moderated/unmoderated testing, SUS scores"),
                    item("c4","Design Systems","Component libraries, tokens, Storybook"),
                    item("c5","Mobile UX","iOS HIG, Material Design, touch targets"),
                    item("c6","UX Writing","Microcopy, error messages, onboarding flows")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Strategic UX","Jobs-to-be-done, journey mapping, service design"),
                    item("a2","Data-Driven Design","Analytics, heatmaps, A/B testing with Mixpanel"),
                    item("a3","Advanced Prototyping","ProtoPie, Framer, code-level interactions"),
                    item("a4","Design Leadership","Design critiques, stakeholder alignment, OKRs"),
                    item("a5","Voice & AR/VR UX","Conversational design, spatial computing"),
                    item("a6","Portfolio & Case Studies","Documenting process and impact metrics")))));

        p.put("technical writer", preset("Technical Writer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Writing Fundamentals","Clarity, conciseness, active voice, style guides"),
                    item("f2","Markdown & RST","Documentation markup formats"),
                    item("f3","Understanding APIs","REST concepts, reading OpenAPI/Swagger specs"),
                    item("f4","Git for Docs","Docs-as-code, PRs for documentation reviews"),
                    item("f5","Audience Analysis","Writing for developers, end users, admins"),
                    item("f6","Information Typing","Concept, task, reference, troubleshooting docs")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","API Documentation","Writing reference docs with Postman/Swagger"),
                    item("c2","Static Site Generators","Docusaurus, MkDocs, Sphinx"),
                    item("c3","Docs Testing","Testing code samples, link checking, CI integration"),
                    item("c4","Diagrams & Visuals","Mermaid, draw.io, sequence diagrams"),
                    item("c5","Localization","i18n considerations, working with translators"),
                    item("c6","Content Strategy","IA for docs, progressive disclosure, search SEO")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Developer Relations","SDK docs, tutorials, code samples at scale"),
                    item("a2","Docs Metrics","Page views, time-on-page, support ticket deflection"),
                    item("a3","AI-assisted Writing","GitHub Copilot for docs, GPT review workflows"),
                    item("a4","OpenAPI Automation","Auto-generating reference docs from specs"),
                    item("a5","Technical Leadership","Docs style guide ownership, team mentoring"),
                    item("a6","Specialized Domains","Cloud, ML, security documentation expertise")))));

        p.put("game developer", preset("Game Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Unity / Unreal Basics","Engine interface, scenes, GameObjects/Actors"),
                    item("f2","C# / C++ Fundamentals","Object-oriented programming for game logic"),
                    item("f3","2D Game Mechanics","Sprites, tilemaps, physics2D, collision"),
                    item("f4","Game Design Fundamentals","Core loop, player motivation, feedback"),
                    item("f5","Asset Pipeline","Importing models, textures, audio in engine"),
                    item("f6","Version Control for Games","Git LFS, Perforce basics")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","3D Game Development","3D physics, character controllers, cameras"),
                    item("c2","Animation Systems","Animator, blend trees, IK, cutscenes"),
                    item("c3","AI for Games","NavMesh, behavior trees, state machines"),
                    item("c4","Lighting & Shaders","Baked/real-time lighting, HLSL shader basics"),
                    item("c5","Audio Engineering","Spatial audio, FMOD/Wwise integration"),
                    item("c6","UI/UX for Games","HUD, menus, tooltip systems in Unity/Unreal")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Multiplayer & Networking","Photon, Mirror, lag compensation, P2P vs server"),
                    item("a2","Performance Optimization","Profiler, draw calls, LOD, occlusion culling"),
                    item("a3","Procedural Generation","Noise functions, dungeon generators, biomes"),
                    item("a4","Publishing","Steam, Google Play, App Store submission"),
                    item("a5","Advanced Shaders","VFX Graph, ray tracing, post-processing"),
                    item("a6","Game Engine Internals","Entity component systems, job system, DOTS")))));

        p.put("server side game developer", preset("Server-Side Game Developer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Networking Fundamentals","UDP vs TCP, latency, packet loss, jitter"),
                    item("f2","Backend Language","C++/Go/Java for high-performance servers"),
                    item("f3","Game Server Architecture","Authoritative servers, client prediction"),
                    item("f4","Data Structures for Games","Spatial indexing, quadtrees, octrees"),
                    item("f5","REST APIs","Game service APIs: auth, inventory, leaderboards"),
                    item("f6","Database Basics","Player data persistence, Redis for session state")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Real-time Networking","WebSockets, ENet, custom UDP protocols"),
                    item("c2","Game State Synchronization","Delta compression, interpolation, rollback"),
                    item("c3","Matchmaking Systems","Elo rating, skill-based matching, lobbies"),
                    item("c4","Anti-cheat Systems","Server-side validation, anomaly detection"),
                    item("c5","Game Economy Backend","Virtual currencies, in-app purchases, balance"),
                    item("c6","Analytics Pipeline","Event tracking, funnel analysis, A/B testing")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Scalable Game Servers","Kubernetes, Agones for game server orchestration"),
                    item("a2","Live Operations","Hot config updates, feature flags, LiveOps events"),
                    item("a3","Cloud Gaming","Game streaming infrastructure, input latency"),
                    item("a4","Fraud Detection","Payment fraud, account theft ML models"),
                    item("a5","Global Distribution","CDN for game assets, regional servers"),
                    item("a6","Performance at Scale","Millions of concurrent players, load testing")))));

        p.put("mlops", preset("MLOps Engineer",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Python & ML Basics","scikit-learn, PyTorch, model training pipeline"),
                    item("f2","Docker","Containerizing ML models and training environments"),
                    item("f3","Git & DVC","Version control for code AND data/models"),
                    item("f4","Cloud Basics","AWS SageMaker, GCP Vertex AI, Azure ML fundamentals"),
                    item("f5","Linux & Bash","Environment setup, cron jobs, automation scripts"),
                    item("f6","REST APIs","Serving models with FastAPI/Flask")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","MLflow","Experiment tracking, model registry, artifact storage"),
                    item("c2","Kubeflow Pipelines","ML workflow orchestration on Kubernetes"),
                    item("c3","Feature Stores","Feast, Tecton for feature sharing and serving"),
                    item("c4","Model Serving","TorchServe, Triton Inference Server, BentoML"),
                    item("c5","Monitoring ML Models","Data drift, concept drift, Evidently AI"),
                    item("c6","CI/CD for ML","Automated retraining, model promotion pipelines")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Large-Scale Training","Distributed training, FSDP, DeepSpeed"),
                    item("a2","LLMOps","Fine-tuning pipelines, prompt versioning, eval frameworks"),
                    item("a3","Cost Optimization","Spot instances, model compression, quantization"),
                    item("a4","Responsible AI","Bias detection, fairness metrics, audit trails"),
                    item("a5","Edge Deployment","TFLite, ONNX, CoreML for on-device inference"),
                    item("a6","Platform Engineering for ML","Self-serve ML platforms, internal tooling")))));

        p.put("product manager", preset("Product Manager",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Product Thinking","User problems, jobs-to-be-done, value proposition"),
                    item("f2","Agile & Scrum","Sprints, user stories, backlog grooming"),
                    item("f3","Market Research","Competitive analysis, TAM/SAM/SOM"),
                    item("f4","User Interviews","Qualitative research, synthesis, insights"),
                    item("f5","Wireframing","Lo-fi mockups in Figma, communicating concepts"),
                    item("f6","PRD Writing","Product requirements documents, acceptance criteria")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Product Metrics","DAU, retention, NPS, conversion funnels"),
                    item("c2","A/B Testing","Hypothesis design, statistical significance"),
                    item("c3","Roadmap Planning","Now/Next/Later, OKRs, prioritization frameworks"),
                    item("c4","Stakeholder Management","Engineering, design, sales, executive alignment"),
                    item("c5","Go-to-Market Strategy","Launch plans, positioning, pricing"),
                    item("c6","Technical Literacy","Reading code, understanding APIs, sprint planning")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Platform Product Strategy","Ecosystems, APIs as products, developer portals"),
                    item("a2","Growth Product Management","Virality, PLG, activation/monetization loops"),
                    item("a3","AI Product Management","Prompt design, model evaluation, AI feature ethics"),
                    item("a4","Global Product Strategy","Localization, multi-market launch"),
                    item("a5","Build vs Buy Analysis","Make/partner/acquire frameworks"),
                    item("a6","PM Leadership","Managing PMs, product culture, strategy communication")))));

        p.put("engineering manager", preset("Engineering Manager",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","People Management Basics","1:1s, feedback models, team trust building"),
                    item("f2","Agile Leadership","Sprint ceremonies, velocity, removing blockers"),
                    item("f3","Technical Context","Stay current with system architecture and stack"),
                    item("f4","Hiring & Interviews","Defining roles, structured interviews, leveling"),
                    item("f5","Communication","Written updates, stakeholder reporting, OKRs"),
                    item("f6","Conflict Resolution","Difficult conversations, mediation techniques")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Performance Management","Growth plans, PIPs, promotions, calibrations"),
                    item("c2","Delivery Management","Roadmap ownership, risk management, dependencies"),
                    item("c3","Team Building","Culture, diversity, onboarding, psychological safety"),
                    item("c4","Engineering Metrics","DORA metrics, cycle time, deployment frequency"),
                    item("c5","Cross-functional Collaboration","Product, design, QA, data science alignment"),
                    item("c6","Budget & Headcount","Cost center management, headcount planning")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Director-Level Leadership","Managing managers, org design"),
                    item("a2","Technical Strategy","Multi-year roadmaps, build vs buy, tech debt strategy"),
                    item("a3","Culture & Values","Defining engineering culture, principals alignment"),
                    item("a4","Executive Presence","Board presentations, investor relations"),
                    item("a5","Crisis Management","Incident response, layoffs, restructuring"),
                    item("a6","VP/CTO Path","P&L ownership, hiring executives, company strategy")))));

        p.put("developer relations", preset("Developer Relations (DevRel)",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Developer Empathy","Understanding developer pain points and workflows"),
                    item("f2","Technical Writing","Tutorials, guides, API docs, blog posts"),
                    item("f3","Public Speaking Basics","Meetups, webinars, structuring demos"),
                    item("f4","Community Platforms","Discord, Slack, GitHub Discussions, Stack Overflow"),
                    item("f5","API Fundamentals","REST, SDKs, developer experience design"),
                    item("f6","Social Media for Devs","Twitter/X, LinkedIn, DEV.to, Hashnode")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Sample Apps & Demos","Building compelling, reproducible code examples"),
                    item("c2","Developer Onboarding","Quickstarts, interactive tutorials, sandbox environments"),
                    item("c3","Conference Speaking","CFP process, slide design, live coding demos"),
                    item("c4","Community Programs","Ambassador programs, hackathons, bounties"),
                    item("c5","Metrics & Reporting","GitHub stars, Discord growth, doc page views"),
                    item("c6","Feedback Loops","Translating developer feedback to product teams")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Developer Marketing","Positioning, SEO for developer content"),
                    item("a2","Partner Ecosystem","Integration partnerships, co-marketing"),
                    item("a3","Open Source Strategy","Governance, contribution programs, CNCF"),
                    item("a4","DevRel Leadership","Team building, budget, program ownership"),
                    item("a5","AI Developer Experience","Prompt playgrounds, AI SDK design"),
                    item("a6","Revenue Attribution","Tracing DevRel activities to pipeline and ARR")))));

        p.put("bi analyst", preset("Business Intelligence Analyst",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","SQL Mastery","Complex queries, CTEs, window functions"),
                    item("f2","Excel Advanced","PivotTables, Power Query, VLOOKUP, macros"),
                    item("f3","Business Metrics","Revenue, margin, churn, LTV, CAC"),
                    item("f4","Data Modeling","Star schema, fact/dimension tables"),
                    item("f5","Tableau / Power BI","Connect data, build basic dashboards"),
                    item("f6","Stakeholder Communication","Translating data into business language")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Advanced Tableau / Power BI","Calculated fields, LOD expressions, DAX"),
                    item("c2","dbt for Analytics","Transforming raw data with version-controlled SQL"),
                    item("c3","Python for BI","pandas, Plotly, automation of report generation"),
                    item("c4","Data Warehouse","BigQuery, Snowflake, Redshift for BI workloads"),
                    item("c5","Statistical Analysis","Regression, correlation, significance for insights"),
                    item("c6","Data Storytelling","Narrative structure, annotation, executive summaries")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Self-Service BI","Governance frameworks, certified datasets, Row-level security"),
                    item("a2","Predictive Analytics","Forecasting models embedded in BI tools"),
                    item("a3","Real-time Dashboards","Kafka + BI, streaming aggregations"),
                    item("a4","AI in BI","Natural language queries, AI-generated insights"),
                    item("a5","BI Architecture","Semantic layer, metric store, headless BI"),
                    item("a6","Team Leadership","BI team management, data catalog ownership")))));

        // ── SKILL-BASED ──
        p.put("sql", preset("SQL",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","SELECT Queries","Filtering, sorting, aliasing columns and tables"),
                    item("f2","JOINs","INNER, LEFT, RIGHT, FULL OUTER, CROSS joins"),
                    item("f3","Aggregations","GROUP BY, HAVING, COUNT, SUM, AVG, MIN, MAX"),
                    item("f4","Data Types","VARCHAR, INT, DECIMAL, DATE, BOOLEAN, NULL"),
                    item("f5","INSERT / UPDATE / DELETE","DML operations with WHERE conditions"),
                    item("f6","Database Design Basics","Primary keys, foreign keys, normalization")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Subqueries & CTEs","Common Table Expressions, correlated subqueries"),
                    item("c2","Window Functions","ROW_NUMBER, RANK, LAG, LEAD, PARTITION BY"),
                    item("c3","Indexes","B-tree, composite indexes, covering indexes, EXPLAIN"),
                    item("c4","Transactions","ACID, isolation levels, deadlocks, savepoints"),
                    item("c5","Views & Materialized Views","Virtual tables, refresh strategies"),
                    item("c6","Stored Procedures","PL/pgSQL functions, triggers, error handling")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Query Optimization","EXPLAIN ANALYZE, statistics, query planner"),
                    item("a2","Partitioning","Range, list, hash partitioning for large tables"),
                    item("a3","Full-Text Search","tsvector, tsquery, GIN indexes"),
                    item("a4","JSON in SQL","JSONB operations, path queries, indexing"),
                    item("a5","Replication & HA","Streaming replication, failover strategies"),
                    item("a6","NoSQL Comparison","When to use MongoDB vs PostgreSQL vs Redis")))));

        p.put("computer science", preset("Computer Science Fundamentals",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Data Structures","Arrays, linked lists, stacks, queues, hash maps"),
                    item("f2","Algorithms","Sorting (merge, quick), searching (binary), recursion"),
                    item("f3","Big O Notation","Time and space complexity analysis"),
                    item("f4","Operating Systems","Processes, threads, memory management, deadlocks"),
                    item("f5","Computer Networks","OSI model, TCP/IP, DNS, HTTP/HTTPS"),
                    item("f6","Boolean Logic & Gates","AND, OR, NOT, circuits, binary arithmetic")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Trees & Graphs","BST, AVL, heap, BFS, DFS, Dijkstra"),
                    item("c2","Dynamic Programming","Memoization, tabulation, classic DP problems"),
                    item("c3","Database Systems","ACID, B-trees, indexing, query optimization"),
                    item("c4","Concurrency","Threads, locks, semaphores, producer-consumer"),
                    item("c5","Compilers & Interpreters","Lexing, parsing, AST, code generation"),
                    item("c6","Distributed Systems","Consensus, Paxos/Raft, consistent hashing")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","System Design","Scalable architectures, CAP theorem, sharding"),
                    item("a2","Computer Architecture","CPU pipelines, cache hierarchy, SIMD"),
                    item("a3","Theory of Computation","Automata, NP-completeness, decidability"),
                    item("a4","Cryptography","RSA, ECC, TLS, hash functions in depth"),
                    item("a5","Machine Learning Theory","Gradient descent, VC dimension, PAC learning"),
                    item("a6","Competitive Programming","LeetCode Hard, Codeforces, ICPC strategies")))));

        p.put("react", preset("React",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","JSX & Component Basics","Function components, props, rendering"),
                    item("f2","useState & useEffect","Local state and side effects management"),
                    item("f3","Event Handling","onClick, onChange, form events, synthetic events"),
                    item("f4","Conditional Rendering","ternary, &&, switch patterns"),
                    item("f5","Lists & Keys","map(), unique keys, dynamic rendering"),
                    item("f6","Project Setup","Vite, CRA, folder structure, ESLint/Prettier")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Custom Hooks","Extracting logic, useCallback, useMemo"),
                    item("c2","Context API","Global state without prop drilling"),
                    item("c3","React Router v6","BrowserRouter, nested routes, useParams"),
                    item("c4","State Libraries","Redux Toolkit / Zustand / Jotai"),
                    item("c5","Data Fetching","React Query / SWR, loading/error states"),
                    item("c6","Testing","React Testing Library, userEvent, mocking")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Performance Optimization","React.memo, lazy/Suspense, profiler"),
                    item("a2","Server Components","React 19 RSC, streaming, Suspense boundaries"),
                    item("a3","Next.js Integration","App Router, server actions, ISR"),
                    item("a4","Animation","Framer Motion, React Spring, FLIP technique"),
                    item("a5","Micro-frontends","Module Federation, Nx monorepo"),
                    item("a6","TypeScript in React","Typed props, generics, discriminated unions")))));

        p.put("vue", preset("Vue.js",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Vue 3 Composition API","setup(), ref, reactive, computed"),
                    item("f2","Template Syntax","v-bind, v-model, v-for, v-if, v-on"),
                    item("f3","Components","Props, emits, slots, defineComponent"),
                    item("f4","Vue CLI / Vite","Project scaffolding and build config"),
                    item("f5","Component Lifecycle","onMounted, onUpdated, onUnmounted"),
                    item("f6","Single File Components",".vue structure: template, script, style")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Pinia","State management with stores and actions"),
                    item("c2","Vue Router","Nested routes, navigation guards, lazy loading"),
                    item("c3","Composables","Custom reusable composition functions"),
                    item("c4","Async Components","defineAsyncComponent, Suspense"),
                    item("c5","TypeScript with Vue","<script setup lang='ts'>, defineProps types"),
                    item("c6","Testing","Vitest, Vue Test Utils, component testing")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Nuxt 3","SSR, ISR, server routes, Nitro engine"),
                    item("a2","Performance","v-memo, virtual scrolling, bundle analysis"),
                    item("a3","Custom Directives & Plugins","Extending Vue with reusable behaviors"),
                    item("a4","Render Functions","h(), functional components, JSX in Vue"),
                    item("a5","Micro-frontends","Vue in module federation, iframe sandbox"),
                    item("a6","Animation","Transition component, GSAP, Vue Motion")))));

        p.put("angular", preset("Angular",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","TypeScript Fundamentals","Strict mode, interfaces, decorators"),
                    item("f2","Angular CLI","Generating components, services, modules"),
                    item("f3","Components & Templates","@Input, @Output, ngModel, directives"),
                    item("f4","Data Binding","Interpolation, property, event, two-way binding"),
                    item("f5","Angular Modules","NgModule, lazy loading, shared modules"),
                    item("f6","Angular Router","Routes config, router-outlet, navigation")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Dependency Injection","Providers, services, hierarchical injectors"),
                    item("c2","RxJS & Observables","Operators: map, switchMap, combineLatest"),
                    item("c3","HttpClient","HTTP calls, interceptors, error handling"),
                    item("c4","Reactive Forms","FormBuilder, validators, dynamic forms"),
                    item("c5","NgRx","Store, actions, reducers, effects, selectors"),
                    item("c6","Testing","Jasmine, Karma, TestBed, async testing")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Standalone Components","Removing NgModule, signal-based reactivity"),
                    item("a2","Angular Signals","New reactivity primitives in Angular 17+"),
                    item("a3","Performance","OnPush strategy, virtual scrolling, preloading"),
                    item("a4","SSR with Angular Universal","SEO, hydration, server-side rendering"),
                    item("a5","Micro-frontends","Single-SPA, Angular Elements, web components"),
                    item("a6","Enterprise Patterns","NX monorepo, feature flags, i18n")))));

        p.put("javascript", preset("JavaScript",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Syntax & Data Types","Variables, primitives, objects, arrays, typeof"),
                    item("f2","Functions","Declaration, expression, arrow functions, IIFE"),
                    item("f3","DOM Manipulation","querySelector, addEventListener, innerHTML"),
                    item("f4","Control Flow","if/else, switch, for/while, break/continue"),
                    item("f5","Error Handling","try/catch/finally, Error objects, custom errors"),
                    item("f6","Browser APIs","Fetch, localStorage, sessionStorage, Web APIs")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Closures & Scope","Lexical scope, IIFE, module pattern, hoisting"),
                    item("c2","Async Programming","Callbacks, Promises, async/await, Promise.all"),
                    item("c3","Prototypes & Classes","Prototype chain, class syntax, inheritance"),
                    item("c4","ES6+ Features","Destructuring, spread, optional chaining, nullish coalescing"),
                    item("c5","Modules","import/export, dynamic import(), bundlers"),
                    item("c6","Iterators & Generators","Symbol.iterator, generator functions, lazy evaluation")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","TypeScript Migration","Gradual adoption, type inference, strict mode"),
                    item("a2","V8 Engine Internals","JIT compilation, hidden classes, memory model"),
                    item("a3","Design Patterns","Observer, Factory, Singleton, MVC in JS"),
                    item("a4","Testing","Jest, Vitest, mocking, code coverage"),
                    item("a5","Node.js Backend","Express, event loop, streams, cluster"),
                    item("a6","WebAssembly","Wasm concepts, Emscripten, AssemblyScript")))));

        p.put("typescript", preset("TypeScript",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Type System Basics","Primitives, unions, intersections, type vs interface"),
                    item("f2","Functions in TS","Typed parameters, return types, overloads"),
                    item("f3","Objects & Interfaces","Readonly, optional, index signatures"),
                    item("f4","Classes","Access modifiers, abstract classes, implements"),
                    item("f5","tsconfig.json","strict, target, module, path aliases"),
                    item("f6","Type Narrowing","typeof, instanceof, discriminated unions")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Generics","Generic functions, constraints, conditional types"),
                    item("c2","Utility Types","Partial, Required, Pick, Omit, Record, ReturnType"),
                    item("c3","Decorators","Class, method, property decorators for frameworks"),
                    item("c4","Module Augmentation","Extending third-party types, declaration merging"),
                    item("c5","Template Literal Types","String manipulation at type level"),
                    item("c6","Type Guards","Custom type predicates, assertion functions")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Advanced Generics","Infer keyword, mapped types, recursive types"),
                    item("a2","TypeScript Compiler API","AST manipulation, custom transformers"),
                    item("a3","Monorepo TypeScript","Project references, composite builds"),
                    item("a4","TS with React","ComponentProps, forwardRef, event types"),
                    item("a5","Branded Types","Nominal typing patterns for domain safety"),
                    item("a6","Performance Optimization","Type instantiation depth, faster type checking")))));

        p.put("node.js", preset("Node.js",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Node.js Architecture","Event loop, libuv, single-threaded model"),
                    item("f2","Modules & npm","CommonJS, ESM, package.json, npm scripts"),
                    item("f3","File System & Streams","fs module, readable/writable streams, piping"),
                    item("f4","HTTP Server","http module, request/response cycle, routing"),
                    item("f5","Express Basics","Middleware, routing, error handlers, static files"),
                    item("f6","Async Patterns","Callbacks, Promises, async/await in Node")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","REST API Design","CRUD operations, validation, pagination, filtering"),
                    item("c2","Authentication","JWT, bcrypt, passport.js, session middleware"),
                    item("c3","Database Integration","Prisma/Sequelize ORM, MongoDB with Mongoose"),
                    item("c4","Testing","Jest, Supertest for API integration testing"),
                    item("c5","Environment & Config","dotenv, config packages, 12-factor app"),
                    item("c6","Error Handling","Global error middleware, custom error classes")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Performance Tuning","Cluster module, worker threads, libuv tuning"),
                    item("a2","Microservices","gRPC, message queues, service discovery"),
                    item("a3","WebSockets","Socket.io, real-time features at scale"),
                    item("a4","Security Hardening","Helmet, rate limiting, input sanitization"),
                    item("a5","Docker & Deployment","Multi-stage builds, health checks, K8s"),
                    item("a6","Observability","Pino logging, OpenTelemetry, APM integration")))));

        p.put("python", preset("Python",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Python Syntax","Variables, data types, control flow, functions"),
                    item("f2","Data Structures","Lists, tuples, dicts, sets, comprehensions"),
                    item("f3","File I/O","Reading/writing files, CSV, JSON handling"),
                    item("f4","OOP in Python","Classes, inheritance, dunder methods"),
                    item("f5","Pip & Virtual Environments","venv, Poetry, package management"),
                    item("f6","Error Handling","try/except/finally, custom exceptions")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Pandas & NumPy","DataFrame operations, vectorized computation"),
                    item("c2","Web Frameworks","FastAPI / Django / Flask for REST APIs"),
                    item("c3","Testing","pytest, fixtures, parametrize, mocking"),
                    item("c4","Async Programming","asyncio, aiohttp, concurrent.futures"),
                    item("c5","Decorators & Generators","Advanced function patterns"),
                    item("c6","Database Access","SQLAlchemy ORM, psycopg2, pymongo")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Data Science","ML with scikit-learn, deep learning with PyTorch"),
                    item("a2","Performance","Cython, Numba, profiling, memory management"),
                    item("a3","Packaging","pyproject.toml, twine, publishing to PyPI"),
                    item("a4","CLI Tools","Click, Typer, argparse for developer tools"),
                    item("a5","Containerization","Docker multi-stage Python builds"),
                    item("a6","Advanced Async","Trio, Twisted, ASGI servers like Uvicorn")))));

        p.put("system design", preset("System Design",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Scalability Concepts","Vertical vs horizontal scaling, bottlenecks"),
                    item("f2","Databases","SQL vs NoSQL trade-offs, when to use each"),
                    item("f3","Caching","Cache-aside, write-through, eviction policies, Redis"),
                    item("f4","Load Balancing","Round-robin, least connections, consistent hashing"),
                    item("f5","APIs","REST vs GraphQL vs gRPC, API gateways"),
                    item("f6","Networking Basics","CDN, DNS, TCP/UDP, latency vs throughput")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","CAP Theorem","Consistency, availability, partition tolerance"),
                    item("c2","Message Queues","Kafka, RabbitMQ, async decoupling patterns"),
                    item("c3","Data Sharding","Horizontal sharding, resharding, hotspots"),
                    item("c4","Microservices","Service decomposition, communication, discovery"),
                    item("c5","Rate Limiting","Token bucket, leaky bucket, Redis sliding window"),
                    item("c6","Search Systems","Elasticsearch, Lucene, inverted index")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Distributed Transactions","2PC, Saga pattern, eventual consistency"),
                    item("a2","Consensus Algorithms","Paxos, Raft, leader election"),
                    item("a3","Real-time Systems","WebSockets, SSE, long polling trade-offs"),
                    item("a4","Interview-Grade Designs","URL shortener, Netflix, Uber, WhatsApp"),
                    item("a5","Observability","Distributed tracing, metrics, structured logging"),
                    item("a6","Multi-region Architecture","Active-active, disaster recovery, data residency")))));

        p.put("java", preset("Java",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Java Syntax & OOP","Classes, interfaces, inheritance, polymorphism"),
                    item("f2","Collections Framework","ArrayList, HashMap, LinkedList, Iterator"),
                    item("f3","Exception Handling","Checked vs unchecked, try-with-resources"),
                    item("f4","Generics","Type parameters, wildcards, bounded types"),
                    item("f5","Java I/O","InputStream, BufferedReader, NIO, serialization"),
                    item("f6","Maven / Gradle","Build tools, dependency management, lifecycle")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Concurrency","Threads, ExecutorService, CompletableFuture, synchronized"),
                    item("c2","Spring Framework","IoC, DI, Spring Boot, Spring MVC"),
                    item("c3","JPA & Hibernate","Entity mapping, lazy loading, N+1 problem"),
                    item("c4","Stream API & Lambdas","Functional interfaces, map/filter/reduce"),
                    item("c5","JVM Internals","Heap, stack, GC algorithms, JIT compiler"),
                    item("c6","Testing","JUnit 5, Mockito, Testcontainers")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Spring Security","JWT auth, OAuth2, method-level security"),
                    item("a2","Reactive Programming","Project Reactor, WebFlux, backpressure"),
                    item("a3","Microservices","Spring Cloud, Eureka, Circuit Breaker, API Gateway"),
                    item("a4","Performance Tuning","JVM flags, GC tuning, JFR profiling"),
                    item("a5","GraalVM Native","Native images, ahead-of-time compilation"),
                    item("a6","Design Patterns in Java","Enterprise patterns, DDD with Spring")))));

        p.put("asp.net core", preset("ASP.NET Core",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","C# Fundamentals","Types, async/await, LINQ, records, pattern matching"),
                    item("f2",".NET CLI","dotnet new, build, run, publish"),
                    item("f3","Minimal API / Controllers","Routing, model binding, action results"),
                    item("f4","Dependency Injection","Built-in DI container, lifetimes, IServiceCollection"),
                    item("f5","Entity Framework Core","DbContext, migrations, LINQ queries"),
                    item("f6","Middleware Pipeline","Request pipeline, custom middleware")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Authentication","ASP.NET Identity, JWT, OAuth2/OIDC"),
                    item("c2","SignalR","Real-time communication via WebSockets/SSE"),
                    item("c3","Blazor","WebAssembly and Server-side interactive UIs in C#"),
                    item("c4","Background Services","IHostedService, Hangfire, worker services"),
                    item("c5","Testing","xUnit, Moq, WebApplicationFactory integration tests"),
                    item("c6","Configuration & Secrets","appsettings.json, User Secrets, Azure Key Vault")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Microservices","Dapr, service bus, Orleans for distributed systems"),
                    item("a2","gRPC in .NET","Protobuf, bidirectional streaming, gRPC-Web"),
                    item("a3","Performance","BenchmarkDotNet, Span<T>, memory pooling"),
                    item("a4","Docker & Kubernetes","ASP.NET in containers, health checks, Helm"),
                    item("a5","Azure Integration","Azure Service Bus, Cosmos DB, App Service"),
                    item("a6","CQRS & MediatR","Clean architecture, event sourcing, CQRS patterns")))));

        p.put("api design", preset("API Design",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","HTTP Fundamentals","Methods, status codes, headers, cookies"),
                    item("f2","REST Principles","Resources, representations, HATEOAS, statelessness"),
                    item("f3","URL Design","Naming conventions, hierarchy, filtering, pagination"),
                    item("f4","JSON Schema","Request/response structure, validation"),
                    item("f5","Postman / Insomnia","API testing, collections, environments"),
                    item("f6","Authentication Basics","API keys, Basic auth, Bearer tokens")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","OpenAPI / Swagger","Spec-first design, auto-generating docs and clients"),
                    item("c2","GraphQL","Schema definition, resolvers, N+1, DataLoader"),
                    item("c3","gRPC","Protocol Buffers, streaming, use cases vs REST"),
                    item("c4","API Versioning","URL, header, content negotiation strategies"),
                    item("c5","Rate Limiting & Throttling","Token bucket, quota management"),
                    item("c6","Error Design","RFC 7807 problem details, consistent error responses")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","API Gateway","Kong, AWS API Gateway, Envoy, BFF pattern"),
                    item("a2","Event-Driven APIs","Webhooks, SSE, WebSockets, AsyncAPI spec"),
                    item("a3","API Security","OAuth2/OIDC, CORS, CSRF, injection prevention"),
                    item("a4","Breaking Changes","Deprecation strategy, backwards compatibility"),
                    item("a5","API Monetization","Rate plans, metering, developer portals"),
                    item("a6","Contract Testing","Pact, consumer-driven contracts")))));

        p.put("spring boot", preset("Spring Boot",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Spring Core IoC/DI","@Component, @Service, @Bean, constructor injection"),
                    item("f2","Spring MVC","@RestController, @RequestMapping, @PathVariable"),
                    item("f3","Spring Data JPA","@Entity, Repository interfaces, derived queries"),
                    item("f4","application.properties","Config properties, profiles, @Value"),
                    item("f5","Spring Boot Auto-configuration","How starters work, @ConditionalOn"),
                    item("f6","Maven/Gradle Build","pom.xml, parent POM, spring-boot-starter-*")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Spring Security","Security filter chain, JWT, BCrypt, method security"),
                    item("c2","Spring Boot Testing","@SpringBootTest, MockMvc, Testcontainers"),
                    item("c3","Spring Data MongoDB","@Document, MongoRepository, aggregation"),
                    item("c4","Exception Handling","@ControllerAdvice, @ExceptionHandler, ProblemDetail"),
                    item("c5","Spring WebSockets","STOMP, SockJS, message broker configuration"),
                    item("c6","Actuator & Metrics","Health checks, metrics, Prometheus endpoint")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Spring Reactive (WebFlux)","Mono, Flux, R2DBC, backpressure"),
                    item("a2","Spring Cloud","Eureka, Config Server, Gateway, Circuit Breaker"),
                    item("a3","Spring AI","LLM integration, RAG with vector stores"),
                    item("a4","Docker & K8s Deployment","Multi-stage Dockerfile, liveness probes"),
                    item("a5","Performance Tuning","HikariCP, N+1 prevention, async @Scheduled"),
                    item("a6","GraalVM Native Image","AOT processing, native Spring Boot apps")))));

        p.put("flutter", preset("Flutter",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Dart Basics","Variables, functions, classes, async/await, null safety"),
                    item("f2","Flutter Setup","SDK, Android Studio/VS Code, emulator/simulator"),
                    item("f3","Widget Fundamentals","Stateless vs stateful, widget tree, BuildContext"),
                    item("f4","Layout Widgets","Column, Row, Stack, Container, Expanded, Padding"),
                    item("f5","Basic Navigation","Navigator 1.0, push/pop, named routes"),
                    item("f6","Material & Cupertino","Theme, AppBar, Scaffold, platform widgets")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","State Management","Provider, Riverpod, Bloc/Cubit"),
                    item("c2","Networking","http package, Dio, JSON parsing with json_serializable"),
                    item("c3","Local Storage","SharedPreferences, Hive, SQLite with sqflite"),
                    item("c4","Navigation 2.0","GoRouter, deep links, declarative routing"),
                    item("c5","Flutter Testing","unit, widget, integration tests"),
                    item("c6","Custom Widgets & Painting","CustomPainter, CustomClipper, animations")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Performance","Flutter DevTools, shader compilation, rebuild tracking"),
                    item("a2","Platform Channels","Native code (Kotlin/Swift) integration via MethodChannel"),
                    item("a3","Flutter Web & Desktop","Cross-platform compilation, responsive layouts"),
                    item("a4","App Store Publishing","Signing, Play Store / App Store submission"),
                    item("a5","Firebase Integration","Auth, Firestore, Analytics, Remote Config"),
                    item("a6","Animations","Hero, staggered, physics-based animations")))));

        p.put("c++", preset("C++",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","C++ Syntax","Variables, control flow, functions, namespaces"),
                    item("f2","Pointers & Memory","Stack vs heap, new/delete, raw pointers"),
                    item("f3","OOP in C++","Classes, constructors, destructors, inheritance"),
                    item("f4","References","lvalue/rvalue references, pass by reference"),
                    item("f5","STL Basics","vector, map, string, iterators"),
                    item("f6","Compilation","g++, CMake, Makefile, compile vs link")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Smart Pointers","unique_ptr, shared_ptr, weak_ptr, RAII"),
                    item("c2","Templates","Function templates, class templates, specialization"),
                    item("c3","Move Semantics","std::move, copy/move constructors, rule of 5"),
                    item("c4","Concurrency","std::thread, mutex, condition_variable, atomic"),
                    item("c5","STL Algorithms","sort, find_if, transform, ranges (C++20)"),
                    item("c6","Exception Safety","RAII, noexcept, exception guarantees")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Modern C++20/23","Concepts, coroutines, modules, ranges"),
                    item("a2","Performance Engineering","Profiling, cache efficiency, SIMD, branch prediction"),
                    item("a3","Design Patterns in C++","CRTP, policy-based design, mixin"),
                    item("a4","Build Systems","CMake advanced, conan, vcpkg, cross-compilation"),
                    item("a5","Embedded & Systems","Bare metal, RTOS, memory-mapped I/O"),
                    item("a6","C++ for Game Dev","Entity-component systems, physics, graphics APIs")))));

        p.put("rust", preset("Rust",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Ownership & Borrowing","The core of Rust: no GC, no data races"),
                    item("f2","Primitives & Types","Integers, floats, bool, char, tuples, arrays"),
                    item("f3","Structs & Enums","Custom types, Option, Result, pattern matching"),
                    item("f4","Functions & Closures","fn, closure syntax, move closures"),
                    item("f5","Cargo","Package manager, Cargo.toml, crates.io"),
                    item("f6","Lifetimes Introduction","Why lifetimes exist, basic annotation")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Traits","Defining behavior, impl Trait, trait objects"),
                    item("c2","Error Handling","Result<T,E>, ? operator, custom error types"),
                    item("c3","Collections","Vec, HashMap, String, iterators, collect()"),
                    item("c4","Concurrency","Arc, Mutex, channels, rayon for parallelism"),
                    item("c5","Async Rust","async/await, tokio runtime, async traits"),
                    item("c6","Testing","#[test], integration tests, cargo test")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Unsafe Rust","Raw pointers, unsafe blocks, FFI with C"),
                    item("a2","Web Development","Axum / Actix-web, REST APIs in Rust"),
                    item("a3","WebAssembly","Compiling Rust to WASM, wasm-bindgen"),
                    item("a4","Systems Programming","OS dev, memory allocators, custom runtimes"),
                    item("a5","Macros","Declarative macros (macro_rules!), proc macros"),
                    item("a6","Performance","Profiling with flamegraph, SIMD, zero-copy parsing")))));

        p.put("go roadmap", preset("Go (Golang)",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","Go Syntax","Variables, types, control flow, functions"),
                    item("f2","Packages & Modules","go.mod, import paths, standard library"),
                    item("f3","Structs & Interfaces","Embedding, implicit implementation"),
                    item("f4","Arrays, Slices & Maps","Built-in data structures and memory layout"),
                    item("f5","Error Handling","errors.New, fmt.Errorf, error wrapping"),
                    item("f6","Go CLI Toolchain","go build, go test, go fmt, go vet")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Goroutines & Channels","Concurrency primitives, select, buffered channels"),
                    item("c2","Context Package","Cancellation, timeouts, deadlines"),
                    item("c3","HTTP Server","net/http, mux, middleware chaining"),
                    item("c4","Database Access","database/sql, pgx, GORM ORM"),
                    item("c5","Testing","testing package, table-driven tests, benchmarks"),
                    item("c6","JSON & APIs","encoding/json, REST APIs, OpenAPI")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","gRPC","Protocol Buffers, streaming, interceptors"),
                    item("a2","Performance Tuning","pprof, escape analysis, allocator tricks"),
                    item("a3","Docker & Kubernetes","Go in containers, client-go SDK"),
                    item("a4","Distributed Systems","Raft implementations, etcd, consistent KV"),
                    item("a5","Generics (Go 1.18+)","Type parameters, constraints, generic algorithms"),
                    item("a6","CLI Tools","cobra, viper, building developer tools in Go")))));

        p.put("design and architecture", preset("Design & Architecture",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","SOLID Principles","SRP, OCP, LSP, ISP, DIP with practical examples"),
                    item("f2","Clean Code","Naming, functions, comments, formatting"),
                    item("f3","Design Patterns","Creational, structural, behavioral GoF patterns"),
                    item("f4","UML Diagrams","Class, sequence, component, deployment diagrams"),
                    item("f5","Layered Architecture","Presentation, business, data access layers"),
                    item("f6","Domain-Driven Design Intro","Entities, value objects, aggregates")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","Microservices Patterns","Decomposition, API gateway, sidecar"),
                    item("c2","Event-Driven Architecture","CQRS, Event Sourcing, Saga pattern"),
                    item("c3","Clean/Hexagonal Architecture","Ports & adapters, dependency rule"),
                    item("c4","Database Design","Normalization vs denormalization, CQRS read models"),
                    item("c5","API Design Patterns","REST, gRPC, GraphQL trade-offs"),
                    item("c6","Security Architecture","Threat modeling, zero trust, defense in depth")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Cloud-Native Architecture","12-factor, serverless, containerized microservices"),
                    item("a2","Platform Engineering","Internal platforms, paved roads, golden paths"),
                    item("a3","Architectural Decision Records","ADRs, trade-off documentation"),
                    item("a4","C4 Model","System context, container, component, code diagrams"),
                    item("a5","Technical Debt Strategy","Strangler fig, modulith to microservices"),
                    item("a6","Evolutionary Architecture","Fitness functions, architecture testing")))));

        p.put("graphql", preset("GraphQL",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","GraphQL vs REST","Why GraphQL exists, trade-offs, use cases"),
                    item("f2","Schema Definition Language","Types, queries, mutations, subscriptions"),
                    item("f3","Resolvers","How data is fetched, resolver chain, context"),
                    item("f4","GraphQL Playground / Apollo Studio","Exploring and testing schemas"),
                    item("f5","Client Basics","Apollo Client, urql, fetch-based queries"),
                    item("f6","Pagination","Cursor-based, offset-based, Relay spec")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","N+1 Problem & DataLoader","Batching and caching to prevent over-fetching"),
                    item("c2","Authentication in GraphQL","Context injection, directive-based auth"),
                    item("c3","Mutations & Input Types","Complex write operations, validation"),
                    item("c4","Subscriptions","Real-time data with WebSockets, PubSub"),
                    item("c5","Code-First vs Schema-First","TypeGraphQL, Nexus vs SDL approach"),
                    item("c6","Error Handling","Union types, errors in data vs extensions")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Federation","Apollo Federation, subgraphs, supergraph"),
                    item("a2","Persisted Queries","Performance optimization for production"),
                    item("a3","Rate Limiting","Query complexity analysis, depth limiting"),
                    item("a4","Schema Stitching","Merging multiple GraphQL services"),
                    item("a5","Caching","CDN caching, client-side normalized cache"),
                    item("a6","GraphQL at Scale","GitHub, Shopify patterns, performance")))));

        p.put("react native", preset("React Native",
            phases(
                phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                    item("f1","React Native Architecture","Bridge, JSI, Metro bundler, Hermes engine"),
                    item("f2","Core Components","View, Text, ScrollView, FlatList, Image"),
                    item("f3","Styling","StyleSheet API, Flexbox, platform-specific styles"),
                    item("f4","Navigation","React Navigation v6: stack, tab, drawer"),
                    item("f5","Expo Setup","Managed workflow, Expo Go, EAS build basics"),
                    item("f6","React Hooks","useState, useEffect, useCallback in RN context")),
                phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                    item("c1","State Management","Zustand / Redux Toolkit, async thunks"),
                    item("c2","Networking","fetch, Axios, React Query for mobile"),
                    item("c3","AsyncStorage & MMKV","Persistent local storage solutions"),
                    item("c4","Native APIs","Camera, location, push notifications, sensors"),
                    item("c5","Animations","Animated API, Reanimated 3, gesture handler"),
                    item("c6","Testing","Jest + React Native Testing Library")),
                phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                    item("a1","Native Modules","Bridging Kotlin/Swift native code"),
                    item("a2","Performance","Hermes profiling, FlashList, JS thread optimization"),
                    item("a3","EAS Build & Submit","CI/CD for iOS and Android app stores"),
                    item("a4","New Architecture","Fabric renderer, TurboModules, JSI"),
                    item("a5","Offline-First","Background sync, queue, connectivity detection"),
                    item("a6","Expo Router","File-based routing, universal links, typed routes")))));

        return p;
    }

    // ───────────────────────── BUILDER HELPERS ──────────────────────────

    private static RoadmapResponse preset(String title, List<RoadmapGraphPhase> phases) {
        RoadmapResponse r = new RoadmapResponse();
        r.setTitle(title + " Roadmap");
        r.setDescription("A beginner to advanced roadmap for mastering " + title + ".");
        r.setRoadmap(phases);
        r.setEdges(buildEdges(phases));
        return r;
    }

    private static List<RoadmapGraphPhase> phases(RoadmapGraphPhase... phases) {
        return Arrays.asList(phases);
    }

    private static RoadmapGraphPhase phase(String name, String type, RoadmapGraphItem... items) {
        RoadmapGraphPhase p = new RoadmapGraphPhase();
        p.setPhase(name);
        List<RoadmapGraphItem> itemList = new ArrayList<>(Arrays.asList(items));
        itemList.forEach(i -> { if (i.getType() == null) i.setType(type); });
        p.setItems(itemList);
        return p;
    }

    private static RoadmapGraphItem item(String id, String label, String description) {
        RoadmapGraphItem i = new RoadmapGraphItem();
        i.setId(id);
        i.setLabel(label);
        i.setDescription(description);
        return i;
    }

    private static List<RoadmapGraphEdge> buildEdges(List<RoadmapGraphPhase> phases) {
        List<RoadmapGraphEdge> edges = new ArrayList<>();
        for (int p = 0; p < phases.size() - 1; p++) {
            List<RoadmapGraphItem> cur = phases.get(p).getItems();
            List<RoadmapGraphItem> next = phases.get(p + 1).getItems();
            int count = Math.min(cur.size(), next.size());
            for (int i = 0; i < count; i++) {
                RoadmapGraphEdge e = new RoadmapGraphEdge();
                e.setFrom(cur.get(i).getId());
                e.setTo(next.get(i).getId());
                e.setId(cur.get(i).getId() + "-" + next.get(i).getId());
                edges.add(e);
            }
        }
        return edges;
    }

    private RoadmapResponse buildCustomRoadmap(String skillOrRole) {
        List<RoadmapGraphPhase> phases = Arrays.asList(
            phase("Level 1: Foundation (Weeks 1-4)", "prerequisite",
                item("f1","Core Concepts","Understand fundamentals of " + skillOrRole),
                item("f2","Setup & Tools","Install and configure the development environment"),
                item("f3","First Project","Build a hello-world level working example"),
                item("f4","Syntax & Patterns","Learn the key syntax and code patterns"),
                item("f5","Community & Resources","Official docs, tutorials, best communities")),
            phase("Level 2: Core Proficiency (Weeks 5-10)", "must-learn",
                item("c1","Real-World Projects","Apply concepts to portfolio-worthy projects"),
                item("c2","Integration","Connect with databases, APIs, and related systems"),
                item("c3","Best Practices","Coding standards, design patterns, clean code"),
                item("c4","Testing","Write automated tests for your code"),
                item("c5","Performance","Profile and optimize your implementations")),
            phase("Level 3: Advanced & Professional (Weeks 11+)", "advanced",
                item("a1","Advanced Patterns","Complex architectures and advanced techniques"),
                item("a2","CI/CD & Deployment","Automate builds and ship to production"),
                item("a3","Monitoring","Track performance and errors in production"),
                item("a4","Open Source","Contribute to the community"),
                item("a5","Interview Prep","Practice common questions and system design"))
        );

        RoadmapResponse r = new RoadmapResponse();
        r.setTitle(skillOrRole + " Roadmap");
        r.setDescription("A comprehensive beginner to advanced roadmap for " + skillOrRole + ".");
        r.setRoadmap(phases);
        r.setEdges(buildEdges(phases));
        return r;
    }
}
