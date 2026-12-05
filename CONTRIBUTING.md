# Contributing

Thanks for looking at this project. Small, focused changes are easier to review.

## What you need

- JDK 17 or newer
- The Maven Wrapper (`./mvnw`) checked into the repo, so a system Maven install is optional

## Build and test

```bash
./mvnw verify
```

Tests talk to [OkHttp MockWebServer](https://github.com/square/okhttp/tree/master/mockwebserver). They do not call the xAI API and they do not need an API key.

The example module has MockMvc tests for `POST /api/chat` and `GET /api/chat/stream`. Running the example against the real API is manual:

```bash
export XAI_API_KEY=your_key
./mvnw -pl grok-spring-boot-example spring-boot:run
```

## Secrets

Do not commit API keys, `.env` files, or `application-local.yml`. Configuration examples use `${XAI_API_KEY}` or `${GROK_API_KEY}`. `GrokProperties.toString()` redacts the key; keep it that way.

## Code

- Java 17, Spring Boot 3.5.x. The parent POM pins the Boot version.
- The public client is `io.github.jeizas.grok.GrokClient`. Types under `io.github.jeizas.grok` that are package-private (`GrokTransport`, `StreamRetry`, `SseByteDecoder`) are not API.
- Chat Completions and the Responses API use different tool JSON. Do not collapse them into one shape: each endpoint rejects the other.
- Add or update a MockWebServer test when you change request JSON, error mapping, streaming, or retries.

## Commits and pull requests

Describe what changed and why. A PR should leave `./mvnw verify` green.
