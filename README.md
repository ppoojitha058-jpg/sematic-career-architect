# Semantic Career Architect

## Free-tier backend setup

This project can run with:
- Gemini 1.5 Flash for AI responses
- Free Postgres with `pgvector` on Supabase or Neon

### Gemini 1.5 Flash
1. Create a Google Cloud project and enable the Generative Language API.
2. Generate an API key in Google Cloud IAM & Admin.
3. Add the key to `src/main/resources/application.yml`:

```yaml
gemini:
  api-key: "YOUR_GOOGLE_CLOUD_API_KEY"
  model-name: gemini-1.5-flash
```

4. Save and restart the Spring Boot backend.

### Supabase / Neon free Postgres with pgvector

Both Supabase and Neon offer free-tier Postgres instances.

Recommended steps:
1. Sign up for Supabase or Neon and create a free Postgres project.
2. Enable the `pgvector` extension in the database.
   - In Supabase SQL editor:
     ```sql
     create extension if not exists vector;
     ```
3. Copy the JDBC connection details.
4. Update `src/main/resources/application.properties`:

```properties
spring.datasource.url=jdbc:postgresql://<host>:5432/<database>?sslmode=require
spring.datasource.username=<db_user>
spring.datasource.password=<db_password>
spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect
```

5. Optionally set `pgvector.enabled=true` in `src/main/resources/application.yml`.

### Running the app

```bash
mvn -DskipTests compile
mvn spring-boot:run
```

Then run the frontend in `frontend/` as usual.
