# 🎬 Netflix Streaming Backend

A **microservices-based video streaming backend** built with Spring Boot, AWS S3, FFmpeg, Kafka, Redis, and MySQL — simulating how Netflix handles video uploads, multi-quality encoding, and adaptive HLS streaming at scale.

---

## 📦 Project Structure

```text
Netflix-Streaming-Backend/
├── content-service/     → Movie catalog management (MySQL + Kafka consumer)
├── video-service/       → Raw video upload to AWS S3 (Kafka producer)
├── encoding-service/    → Multi-quality FFmpeg encoding + HLS generation
├── streaming-service/   → Secure HLS streaming with Redis-cached presigned URLs
└── docker-compose.yml   → Spins up Redis, MySQL, Kafka, Zookeeper
```

---

## 🛠️ Tech Stack

| Technology        | Role                                                  |
| ----------------- | ----------------------------------------------------- |
| Spring Boot 4.0.6 | Microservices framework                               |
| Java 25           | Application runtime                                   |
| AWS S3 SDK v2     | Raw video storage and encoded HLS file delivery       |
| FFmpeg            | Multi-resolution video encoding and HLS segmentation  |
| Apache Kafka      | Async event streaming between services                |
| Redis             | Presigned URL cache + master playlist key lookup      |
| MySQL 8.0         | Persistent movie catalog storage                      |
| Docker Compose    | Local infrastructure orchestration                    |
| Lombok            | Boilerplate reduction                                 |

---

## 🧩 Services Overview

| Service             | Port   | Responsibility                                                           |
| ------------------- | ------ | ------------------------------------------------------------------------ |
| `content-service`   | `8081` | Manages movie catalog (CRUD), tracks video status, consumes Kafka events |
| `video-service`     | `8082` | Accepts raw video uploads, stores to S3, publishes video.uploaded        |
| `encoding-service`  | `8083` | Encodes video to 4 qualities via FFmpeg, generates HLS, uploads to S3   |
| `streaming-service` | `8084` | Serves presigned HLS URLs, caches in Redis, rewrites playlist segments   |

---

## 🔄 Architecture Flow

```text
                   ┌──────────────────────────────────────────┐
                   │          CONTENT SERVICE (8081)           │
                   │  MySQL → Movie Catalog + Video Status     │
                   └────────────────┬─────────────────────────┘
                                    │ Consumes: video.uploaded & video.encoded
                                    │
Client → POST /api/v1/videos/upload/{movieId}
                 ↓
         VIDEO SERVICE (8082)
                 ↓
         Upload raw .mp4 → AWS S3  (raw/{movieId}/uuid-filename.mp4)
                 ↓
         Publish → Kafka Topic: video.uploaded
                 ↓
         ENCODING SERVICE (8083)  ← Consumes: video.uploaded
                 ↓
         Download raw video from S3
                 ↓
         FFmpeg → Encode to 4 HLS qualities (1080p / 720p / 480p / 360p)
         Generate .ts segments (10s each) + quality playlists + master.m3u8
                 ↓
         Upload all encoded files → S3  (encoded/{movieId}/...)
                 ↓
         Publish → Kafka Topic: video.encoded
                 ↓
         STREAMING SERVICE (8084)  ← Consumes: video.encoded
         Store master playlist key in Redis
                 ↓
Client → GET /api/v1/stream/{movieId}
         Check Redis cache → Generate S3 Presigned URL → Return HLS URL
```

---

## 📼 Video Processing Pipeline

### Step 1 — Upload
Raw video is uploaded via multipart form (supports up to 2GB). A unique S3 key is generated in the format `raw/{movieId}/{uuid}-{filename}`.

### Step 2 — FFmpeg Encoding
The encoding service processes the raw file into 4 adaptive bitrate qualities:

| Quality | Resolution  | Bitrate | Segment Duration |
| ------- | ----------- | ------- | ---------------- |
| 1080p   | 1920 × 1080 | 5000k   | 10 seconds       |
| 720p    | 1280 × 720  | 2800k   | 10 seconds       |
| 480p    | 854 × 480   | 1200k   | 10 seconds       |
| 360p    | 640 × 360   | 800k    | 10 seconds       |

Each quality produces `.ts` segment files and a `playlist.m3u8`. A `master.m3u8` referencing all quality playlists is generated and uploaded to S3.

### Step 3 — Streaming
The streaming service generates **S3 presigned URLs** (valid 60 minutes) for the HLS master playlist. Presigned URLs are cached in Redis for 55 minutes to avoid repeated S3 API calls. The playlist rewriter signs every `.ts` segment and quality playlist URL inline so the HLS player never has direct S3 access.

---

## 📊 Video Status Lifecycle

A movie's video transitions through these states from creation to streaming:

```text
PENDING → UPLOADED → ENCODING → ENCODED → READY
                                             ↓
                                          FAILED  (on FFmpeg error)
```

| State      | Trigger                                       |
| ---------- | --------------------------------------------- |
| `PENDING`  | Movie added to catalog, no video yet          |
| `UPLOADED` | Raw video successfully uploaded to S3         |
| `ENCODING` | Encoding service picks up the Kafka event     |
| `ENCODED`  | FFmpeg encoding complete                      |
| `READY`    | HLS playlist stored, movie streamable         |
| `FAILED`   | FFmpeg encoding failed (error stored)         |

---

## 📡 Kafka Topics

| Topic            | Producer         | Consumer(s)                        | Purpose                                          |
| ---------------- | ---------------- | ---------------------------------- | ------------------------------------------------ |
| `video.uploaded` | Video Service    | Encoding Service, Content Service  | Triggers FFmpeg encoding + status update         |
| `video.encoded`  | Encoding Service | Streaming Service, Content Service | Stores playlist key in Redis + HLS URL update    |

Both topics are configured with **3 partitions** and **1 replica**.

---

## 🔌 API Reference

### Content Service — `http://localhost:8081`

| Method | Endpoint                       | Description               |
| ------ | ------------------------------ | ------------------------- |
| POST   | `/api/v1/movies`               | Add a new movie           |
| GET    | `/api/v1/movies`               | Get all movies            |
| GET    | `/api/v1/movies/{movieId}`     | Get movie by ID           |
| GET    | `/api/v1/movies/genre/{genre}` | Get movies by genre       |
| GET    | `/api/v1/movies/search?title=` | Search movies by title    |

**Supported Genres:** `ACTION` `COMEDY` `DRAMA` `THRILLER` `ROMANCE` `HORROR` `DOCUMENTARY` `ANIMATION` `SCI_FI`

---

### Video Service — `http://localhost:8082`

| Method | Endpoint                          | Description                                         |
| ------ | --------------------------------- | --------------------------------------------------- |
| POST   | `/api/v1/videos/upload/{movieId}` | Upload raw video file (multipart/form-data, max 2GB)|

---

### Streaming Service — `http://localhost:8084`

| Method | Endpoint                               | Description                              |
| ------ | -------------------------------------- | ---------------------------------------- |
| GET    | `/api/v1/stream/{movieId}`             | Get presigned HLS master playlist URL    |
| GET    | `/api/v1/stream/{movieId}/playlist?path=` | Get signed m3u8 content for HLS player|

---

## 🚀 How To Run

### Prerequisites

- Java 25+
- Maven
- Docker & Docker Compose
- FFmpeg installed locally
- AWS account with an S3 bucket

---

### Step 1 — Start Infrastructure

```bash
docker-compose up -d
```

This starts Redis, MySQL, Kafka, and Zookeeper. Wait ~30 seconds for Kafka to fully initialize.

---

### Step 2 — Configure Environment Variables

```env
# Shared across services
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
AWS_ACCESS_KEY=your_access_key
AWS_SECRET_KEY=your_secret_key
AWS_REGION=ap-south-1
AWS_BUCKET_NAME=your-bucket-name

# Content Service only
DB_URL=jdbc:mysql://localhost:3306/content_db
DB_USERNAME=root
DB_PASSWORD=root

# Encoding Service only
FFMPEG_PATH=/usr/bin/ffmpeg
TEMP_DIR=/tmp/encoding
```

---

### Step 3 — Start All Services

```bash
# Terminal 1
cd content-service && mvn spring-boot:run

# Terminal 2
cd video-service && mvn spring-boot:run

# Terminal 3
cd encoding-service && mvn spring-boot:run

# Terminal 4
cd streaming-service && mvn spring-boot:run
```

---

## 🧪 End-to-End Testing

### Step 1 — Add a Movie to the Catalog

```http
POST http://localhost:8081/api/v1/movies
Content-Type: application/json

{
  "title": "Inception",
  "description": "A thief who steals corporate secrets through dream-sharing technology.",
  "genre": "SCI_FI",
  "director": "Christopher Nolan",
  "cast": "Leonardo DiCaprio, Joseph Gordon-Levitt",
  "releaseYear": 2010,
  "rating": 8.8,
  "thumbnailUrl": "https://example.com/inception.jpg",
  "durationInMinutes": 148
}
```

Note the returned `id` — this is your `movieId`.

---

### Step 2 — Upload the Raw Video

```http
POST http://localhost:8082/api/v1/videos/upload/{movieId}
Content-Type: multipart/form-data

file: <your-video.mp4>
```

This uploads to S3 and automatically triggers FFmpeg encoding via Kafka.

---

### Step 3 — Monitor Encoding Progress

```http
GET http://localhost:8081/api/v1/movies/{movieId}
```

Wait for `"videoStatus": "READY"` before proceeding.

---

### Step 4 — Get Streaming URL

```http
GET http://localhost:8084/api/v1/stream/{movieId}
```

Expected response:

```json
{
  "movieId": "your-movie-id",
  "streamingURL": "https://your-bucket.s3.amazonaws.com/encoded/{movieId}/master.m3u8?X-Amz-Signature=...",
  "quality": "1080p, 720p, 480p, 360p",
  "expiredInMinutes": 60
}
```

Open this URL in VLC or any HLS-compatible player to stream with adaptive quality switching.

---

### Step 5 — Get Signed Playlist

```http
GET http://localhost:8084/api/v1/stream/{movieId}/playlist?path=encoded/{movieId}/master.m3u8
```

Returns a fully signed `.m3u8` where every segment URL is presigned — ready for direct HLS player consumption.

---

### Step 6 — Search and Browse

```http
# Search by title
GET http://localhost:8081/api/v1/movies/search?title=incep

# Browse by genre
GET http://localhost:8081/api/v1/movies/genre/SCI_FI

# All movies
GET http://localhost:8081/api/v1/movies
```

---

## 🔐 Environment Variables Reference

### Content Service

```env
DB_URL=jdbc:mysql://localhost:3306/content_db
DB_USERNAME=root
DB_PASSWORD=root
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
```

### Video Service

```env
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
AWS_ACCESS_KEY=your_access_key
AWS_SECRET_KEY=your_secret_key
AWS_REGION=ap-south-1
AWS_BUCKET_NAME=your-bucket-name
```

### Encoding Service

```env
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
AWS_ACCESS_KEY=your_access_key
AWS_SECRET_KEY=your_secret_key
AWS_REGION=ap-south-1
AWS_BUCKET_NAME=your-bucket-name
FFMPEG_PATH=/usr/bin/ffmpeg
TEMP_DIR=/tmp/encoding
```

### Streaming Service

```env
KAFKA_BOOTSTRAP_SERVERS=localhost:9092
AWS_ACCESS_KEY=your_access_key
AWS_SECRET_KEY=your_secret_key
AWS_REGION=ap-south-1
AWS_BUCKET_NAME=your-bucket-name
```

---

## ⚙️ Infrastructure Ports

| Service           | Port   |
| ----------------- | ------ |
| Content Service   | `8081` |
| Video Service     | `8082` |
| Encoding Service  | `8083` |
| Streaming Service | `8084` |
| MySQL             | `3306` |
| Redis             | `6379` |
| Zookeeper         | `2181` |
| Kafka             | `9092` |

---

## 🧠 Key Design Decisions

**Why HLS?**
HLS (HTTP Live Streaming) allows video players to switch quality dynamically based on the viewer's network bandwidth. A single master playlist references all 4 quality playlists and each player picks the best one automatically.

**Why presigned URLs instead of public S3?**
The S3 bucket remains fully private. Presigned URLs grant temporary, time-limited access without exposing credentials or enabling unauthorized downloads. Each URL expires in 60 minutes.

**Why Redis for caching?**
Generating S3 presigned URLs on every streaming request adds latency and cost. Redis caches the URL for 55 minutes (5 minutes before actual expiry) so concurrent viewers of the same movie share a single presigned URL.

**Why two Kafka topics?**
`video.uploaded` and `video.encoded` decouple each stage — encoding is fire-and-forget from the video service perspective, and the content service independently tracks status without any direct service-to-service calls.

---

## 🎯 Backend Engineering Concepts Demonstrated

- Microservices Architecture
- Event-Driven Communication with Apache Kafka
- Asynchronous Video Processing Pipeline
- FFmpeg HLS Encoding (Multi-resolution ABR)
- AWS S3 Multipart Upload & Presigned URL Generation
- Redis Caching for Streaming URL and Playlist Keys
- Video Status State Machine Design
- Domain-Driven REST API Design
- Multi-Consumer Kafka Topic Patterns
- Infrastructure Orchestration with Docker Compose
- Spring Boot Actuator for Health Monitoring

---

## 📚 Key Concepts Covered

| Concept                        | Where Used                                          |
| ------------------------------ | --------------------------------------------------- |
| AWS S3 SDK v2                  | Video, Encoding, Streaming Services                 |
| Kafka Producer                 | Video Service (video.uploaded), Encoding Service (video.encoded) |
| Kafka Consumer                 | Encoding, Streaming, Content Services               |
| FFmpeg HLS Encoding            | Encoding Service                                    |
| HLS Adaptive Bitrate Streaming | Encoding Service + Streaming Service                |
| S3 Presigned URL               | Streaming Service                                   |
| Redis URL Cache                | Streaming Service                                   |
| Redis Playlist Key Store       | Streaming Service (VideoEncodedEventConsumer)       |
| Video Status State Machine     | Content Service                                     |
| JPA / MySQL                    | Content Service (Movie entity)                      |
| Docker Compose                 | Infrastructure setup                                |

---

## 🚧 Future Enhancements

- JWT Authentication & Authorization
- API Gateway (Spring Cloud Gateway)
- Service Discovery (Eureka)
- Thumbnail Generation via FFmpeg frame extraction
- Resume Playback / Watch History Tracking
- WebSocket Notifications for encoding progress
- Distributed Tracing (Zipkin / Jaeger)
- Kubernetes Deployment with Helm charts
- CI/CD Pipeline (GitHub Actions)
- Monitoring with Prometheus & Grafana
- CDN Integration (CloudFront) for global low-latency delivery
- Subtitle and Caption support
- DRM Encryption for premium content

---

## 👤 Author

Built by **Sandeep** to explore real-world backend engineering concepts including microservices, event-driven video pipelines, adaptive HLS streaming, and cloud-native AWS S3 integration with Spring Boot.
