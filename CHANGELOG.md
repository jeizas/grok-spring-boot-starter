# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.0] - 2026-12-05

### Added

- `GrokClient` for the xAI API at `https://api.x.ai/v1`, authenticated with `Authorization: Bearer`.
- Chat Completions (`POST /v1/chat/completions`): synchronous chat, SSE streaming as `Flux` or a callback, tool calling, and `response_format` JSON Schema.
- Responses API (`POST /v1/responses`): synchronous responses, SSE streaming, flat function tools, and `text.format` structured output.
- Tool loops for both endpoints (`chatWithTools`, `respondWithTools`).
- Spring Boot auto-configuration that registers `GrokClient` only when `grok.api-key` is non-blank, plus configuration metadata.
- Retries for HTTP 408, 409, 425, 429, and 5xx, and for connection failures before a response. Read timeouts are not retried. Streams are not retried after the first chunk.
- Typed exceptions for authentication, rate limits, timeouts, transport failures, stream parsing, and tool execution.
- `grok-spring-boot-example` with `POST /api/chat` and `GET /api/chat/stream`.
- Unit tests against a mock HTTP server. No API key is required.
- GitHub Actions workflow that runs `./mvnw verify` on Java 17.

[0.1.0]: https://github.com/jeizas/grok-spring-boot-starter/releases/tag/v0.1.0
