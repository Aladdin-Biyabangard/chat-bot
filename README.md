# AI Chat Bot

Spring Boot əsaslı backend: söhbət API-si, JWT ilə autentifikasiya, OpenAI inteqrasiyası və vektor axtarış (Qdrant) üçün hazırlanmış struktur.

---

## Mündəricat

- [Sürətli başlanğıc](#sürətli-başlanğıc)
- [API sənədləşməsi (Swagger)](#api-sənədləşməsi-swagger)
- [Texnologiyalar](#texnologiyalar)
- [Tələblər](#tələblər)
- [Konfiqurasiya](#konfiqurasiya)
- [İşə salma](#işə-salma)
- [Docker](#docker)
- [Layihə strukturu](#layihə-strukturu)

---

## Sürətli başlanğıc

```bash
./gradlew bootRun
```

Defolt olaraq tətbiq **`application-common.yml`** üzrə **9190** portunda qalxır. MySQL və lazımi mühit dəyişənlərini təmin etdikdən sonra aşağıdakı Swagger ünvanından API-ləri sınaqdan keçirə bilərsiniz.

---

## API sənədləşməsi (Swagger)

| Təsvir | Ünvan |
|--------|--------|
| **Swagger UI** (interaktiv sənədlər) | [http://localhost:9190/swagger-ui.html](http://localhost:9190/swagger-ui.html) |
| **OpenAPI JSON** | [http://localhost:9190/v3/api-docs](http://localhost:9190/v3/api-docs) |

**Server / production:** eyni yollar host və portunuzla işləyir, məsələn:

`https://<SİZİN_HOST>:<PORT>/swagger-ui.html`  
`https://<SİZİN_HOST>:<PORT>/v3/api-docs`

**JWT ilə sınaq:** Swagger UI-da **Authorize** düyməsini açın və yalnız token daxil edin (UI özü `Bearer` prefiksini əlavə edir).

---

## Texnologiyalar

| Kateqoriya | Texnologiya |
|------------|-------------|
| Framework | Spring Boot 3.2, Java 21 |
| Təhlükəsizlik | Spring Security, JWT (jjwt) |
| Verilənlər bazası | MySQL, Spring Data JPA, Hibernate |
| AI | Spring AI, OpenAI, Qdrant vektor saxlama (konfiqurasiyadan asılı) |
| API sənədləri | SpringDoc OpenAPI 3 (Swagger UI) |
| Digər | OpenFeign, Kafka (profil/konfiqurasiya ilə), Thymeleaf, e-poçt |

---

## Tələblər

- **JDK 21** (Gradle toolchain ilə uyğunlaşdırılıb)
- **MySQL** — əlaqə URL-i və istifadəçi məlumatları mühitdə təyin olunmalıdır
- **OpenAI API açarı** — AI funksionallığı üçün (`OPENAI_API_KEY`)
- İsteğe bağlı: **Qdrant**, **Kafka** — müvafiq `application-*.yml` fayllarında aktivləşdirilə bilər

---

## Konfiqurasiya

Əsas parametrlər `src/main/resources` altında profillərə bölünüb:

| Fayl | Məzmun (qısa) |
|------|----------------|
| `application.yml` | Aktiv profillar (`local` + `db`, `ai`, `common`, `security`, `email`) |
| `application-db.yml` | DataSource, JPA |
| `application-ai.yml` | OpenAI model və açar |
| `application-common.yml` | Server portu, Qdrant host, `frontend.url`, Swagger (`springdoc`) |
| `application-security.yaml` | JWT, cookie, CORS |
| `application-email.yml` | SMTP / poçt |

**Tez-tez istifadə olunan mühit dəyişənləri** (sirləri repoda saxlamayın; production-da yalnız env/secrets istifadə edin):

| Dəyişən | Təyinat |
|---------|---------|
| `SPRING_DATASOURCE_URL` | JDBC URL (MySQL) |
| `DB_USERNAME` / `DB_PASSWORD` | DB istifadəçi və parol |
| `OPENAI_API_KEY` | OpenAI API açarı |
| `OPENAI_MODEL` | Model adı (məs. `gpt-4o-mini`) |
| `SECURITY_KEY` / `APP_SECRET_KEY` | JWT və təhlükəsizlik üçün gizli dəyərlər |
| `FRONTEND_URL` | CORS / frontend ünvanı |
| `QDRANT_HOST`, `QDRANT_GRPC_PORT` | Qdrant serveri |
| `SPRING_MAIL_*` | Poçt göndərmə parametrləri |

Port defolt olaraq **9190**-dır (`application-common.yml`). Docker üçün `Dockerfile`-da `PORT` env ilə dəyişdirilə bilər.

---

## İşə salma

**JAR yığmaq:**

```bash
./gradlew clean bootJar
```

**İnkişaf rejimində işə salmaq:**

```bash
./gradlew bootRun
```

**Testlər:**

```bash
./gradlew test
```

---

## Docker

```bash
docker build -t ai-chat-bot .
docker run -p 8080:8080 --env-file .env ai-chat-bot
```

Konteynerdə defolt `PORT=8080` istifadə olunur; Swagger UI ünvanı məsələn: **http://localhost:8080/swagger-ui.html**

### Build + Push (yalnız layihə daxili komanda)

`ingressai-bp.ps1` birbaşa işə düşmür. Bu layihə üçün xüsusi komanda istifadə edin:

```powershell
.\bp.ps1 -Tag v1.0.0
```

Qeyd:
- Komanda yalnız bu layihənin kökündə işləmək üçün məhdudlaşdırılıb.
- `dockerHubUsername`, `dockerHubPassword`, `dockerRepoUrl` dəyərləri `gradle.properties` faylından oxunur.

---

## Layihə strukturu

```
src/main/java/az/ingress/aichatbot/
├── AiChatBotApplication.java    # Əsas tətbiq
├── config/                      # Təhlükəsizlik, OpenAPI (Swagger), digər konfiqurasiya
├── controller/                  # REST controller-lər (auth, chat, manual knowledge)
├── service/                     # Biznes məntiqi
├── dao/                         # JPA entity və repository-lər
└── ...
```

Əsas REST qrupu: **`/api/v1/auth`** (autentifikasiya), **`api/v1/chat`** (söhbət və əlaqəli əməliyyatlar — controller mapping-lərinə uyğun).

---

## Əlavə qeyd

- Swagger UI və `/v3/api-docs` Spring Security-da **ictimai** endpoint kimi açıqdır; production mühitində ehtiyac varsa `springdoc.swagger-ui.enabled` və ya şəbəkə səviyyəsində məhdudlaşdırma tətbiq edin.
- Bu README-də heç bir real parol və ya API açarı göstərilmir; bütün həssas dəyərləri mühit dəyişənləri və ya secrets manager ilə verin.
