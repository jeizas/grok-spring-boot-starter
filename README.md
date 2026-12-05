# grok-spring-boot-starter

[![CI](https://github.com/jeizas/grok-spring-boot-starter/actions/workflows/ci.yml/badge.svg)](https://github.com/jeizas/grok-spring-boot-starter/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-17%2B-blue)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.16-brightgreen)
![License](https://img.shields.io/badge/License-MIT-yellow)

Spring Boot starter for the [xAI Grok API](https://docs.x.ai). It calls `https://api.x.ai/v1` with `Authorization: Bearer`, and covers the two text endpoints xAI documents today:

- **Chat Completions** — `POST /v1/chat/completions`, the OpenAI-compatible endpoint. Synchronous chat, server-sent events, function tools, and `response_format`.
- **Responses** — `POST /v1/responses`, the endpoint xAI documents as the primary text interface. Synchronous responses, named SSE events, function tools, and `text.format`.

The shapes are not interchangeable. Chat Completions nests a function tool under `function` and ends a stream with `data: [DONE]`. The Responses API puts `name` on the tool itself and ends a stream with `response.completed`. This client keeps them separate so a request is not rejected for using the other endpoint's JSON.

## Features

- `GrokClient` bean, created only when `grok.api-key` is set
- Synchronous calls and streaming (`Flux` or a blocking callback)
- Function calling, including a tool loop that executes handlers and sends the results back
- Structured output: Chat Completions `response_format` and Responses `text.format`
- Timeouts, exponential backoff, and retries for 408, 409, 425, 429, and 5xx
- `@ConfigurationProperties` and generated `spring-configuration-metadata.json`
- Typed exceptions. The API key is not written to logs or to `GrokProperties.toString()`
- Tests use MockWebServer. `mvn verify` does not need a real key

## Requirements

- Java 17 or newer
- Spring Boot 3.5.x (the build uses 3.5.16, the last OSS 3.5 release)
- An API key from the [xAI console](https://console.x.ai)

## Modules

| Module | Role |
| --- | --- |
| `grok-spring-boot-autoconfigure` | `GrokClient`, models, and auto-configuration |
| `grok-spring-boot-starter` | The dependency applications should declare |
| `grok-spring-boot-example` | Small Spring MVC app with a JSON endpoint and an SSE endpoint |

## Quick start

Until the artifact is published to Maven Central, build it locally:

```bash
./mvnw -DskipTests install
```

```xml
<dependency>
    <groupId>io.github.jeizas</groupId>
    <artifactId>grok-spring-boot-starter</artifactId>
    <version>0.1.0</version>
</dependency>
```

`application.yml`:

```yaml
grok:
  api-key: ${XAI_API_KEY}
  base-url: https://api.x.ai/v1
  model: grok-4.7
  connect-timeout: 10s
  # Reasoning models can think for a while before the first token. The xAI docs
  # use a client timeout up to 3600s for those calls.
  read-timeout: 120s
  max-retries: 2
```

`GROK_API_KEY` is also accepted. Spring relaxed binding maps that environment variable to `grok.api-key`.

```java
@Service
public class SupportService {

    private final GrokClient grok;

    public SupportService(GrokClient grok) {
        this.grok = grok;
    }

    public String answer(String question) {
        ChatCompletion completion = grok.chat(ChatCompletionRequest.builder()
                .message(ChatMessage.system("You are Grok, a helpful assistant."))
                .message(ChatMessage.user(question))
                .temperature(0.2)
                .build());
        return completion.content();
    }
}
```

Leave `model` unset on the request to use `grok.model`. Documented model ids live on `GrokModels` (`grok-4.7`, `grok-4.6`, `grok-4.5`, `grok-4.3`). `grok-4.7` is the current general-purpose model.

The same call on the Responses API:

```java
GrokResponse response = grok.respond(GrokResponseRequest.builder()
        .instructions("You are Grok, a helpful assistant.")
        .input(question)
        .build());
String text = response.requireText();
```

## Configuration

| Property | Default | Description |
| --- | --- | --- |
| `grok.api-key` | _unset_ | Bearer token. The client bean is not created when this is missing or blank. |
| `grok.base-url` | `https://api.x.ai/v1` | API root. The `/v1` prefix is part of the base URL. |
| `grok.model` | `grok-4.7` | Model used when a request omits one. |
| `grok.connect-timeout` | `10s` | TCP connect timeout. |
| `grok.read-timeout` | `120s` | Max idle time between bytes. Raise this for reasoning models. |
| `grok.max-retries` | `2` | Extra attempts after a retryable failure. `0` disables retries. |
| `grok.retry-initial-backoff` | `200ms` | Delay before the first retry. |
| `grok.retry-multiplier` | `2.0` | Exponential factor. Must be at least 1. |
| `grok.retry-max-backoff` | `8s` | Cap for the computed backoff. |
| `grok.retry-after-max` | `30s` | Cap for a `Retry-After` header. |
| `grok.max-in-memory-size` | `16MB` | Largest buffered response or SSE frame. |
| `grok.tool-round-limit` | `4` | Max model calls inside a tool loop, including the first call. |

Retries apply to HTTP 408, 409, 425, 429, and 5xx, and to connection failures that happen before a status. A read timeout is not retried, because the request may already have been processed. A stream is not retried once a chunk has been delivered, so callers do not see duplicated tokens.

## Streaming

Chat Completions streaming sets `stream: true` and `stream_options.include_usage: true`. Frames are `chat.completion.chunk` events. `delta.reasoning_content` arrives while a reasoning model thinks, then `delta.content` as it answers. The stream ends with `data: [DONE]`, which is not passed to your code.

```java
Flux<ChatCompletionChunk> chunks = grok.stream(ChatCompletionRequest.builder()
        .message(ChatMessage.user("Explain how neural networks learn in two sentences."))
        .build());

chunks.filter(chunk -> chunk.deltaContent() != null)
        .map(ChatCompletionChunk::deltaContent)
        .doOnNext(System.out::print)
        .blockLast();
```

The callback form blocks the calling thread. Do not call it from a Reactor event-loop thread.

```java
ChatCompletionAccumulator accumulator = new ChatCompletionAccumulator();
grok.stream(request, accumulator::add);
String fullText = accumulator.content();
```

xAI returns each function call whole in a single streaming chunk, not split across deltas. `ChatCompletionAccumulator` still merges fragments by `index`, which is the OpenAI-compatible streaming shape.

Responses API streaming is a sequence of named events (`response.output_text.delta`, `response.completed`, and others). There is no `[DONE]` line. `response.completed` carries the full response, including usage.

```java
grok.streamResponse(GrokResponseRequest.builder()
        .input("Explain how neural networks learn in two sentences.")
        .build(), event -> {
    if (event.textDelta()) {
        System.out.print(event.delta());
    }
});
```

## Tool calling

Define a handler with a name, a description, and a JSON Schema whose root is an object. The API rejects a tool whose parameters root is a scalar or an array.

```java
Map<String, Object> parameters = Map.of(
        "type", "object",
        "properties", Map.of(
                "location", Map.of("type", "string", "description", "City name"),
                "unit", Map.of("type", "string", "enum", List.of("celsius", "fahrenheit"))),
        "required", List.of("location"));

GrokFunction temperature = GrokFunction.of(
        "get_temperature",
        "Get current temperature for a location",
        parameters,
        argumentsJson -> "{\"location\":\"San Francisco\",\"temperature\":59,\"unit\":\"fahrenheit\"}");

ChatCompletion completion = grok.chatWithTools(
        ChatCompletionRequest.builder()
                .message(ChatMessage.user("What is the temperature in San Francisco?"))
                .toolChoice(ChatToolChoice.auto())
                .build(),
        List.of(temperature));
```

`chatWithTools` posts the assistant `tool_calls`, runs every handler, appends `role: tool` messages with `tool_call_id`, and calls the model again. Forcing one function on this endpoint uses the nested form `{"type":"function","function":{"name":"get_temperature"}}` (`ChatToolChoice.function`).

The Responses API tool loop is different. The model returns `function_call` items. The follow-up request sends `function_call_output` items and `previous_response_id`, and does not repeat `instructions` (the API rejects that combination).

```java
GrokResponse response = grok.respondWithTools(
        GrokResponseRequest.builder()
                .input("What is the temperature in San Francisco?")
                .toolChoice(ResponsesToolChoice.auto())
                .build(),
        List.of(temperature));
```

`ResponsesToolChoice.function("get_temperature")` serializes as `{"type":"function","name":"get_temperature"}`. `parallelToolCalls(false)` limits the model to one call.

If the model is still requesting tools when `grok.tool-round-limit` is reached, the client throws `GrokToolRoundLimitException` and keeps the last response on the exception.

## Structured output

Chat Completions uses `response_format`. `json_schema` asks for an object that matches the schema. `json_object` asks for any JSON object.

```java
Map<String, Object> schema = Map.of(
        "type", "object",
        "properties", Map.of("answer", Map.of("type", "string")),
        "required", List.of("answer"),
        "additionalProperties", false);

Answer answer = grok.chat(ChatCompletionRequest.builder()
        .message(ChatMessage.user("What is 2 + 2? Reply as JSON."))
        .responseFormat(ResponseFormat.jsonSchema("answer", schema))
        .build(), Answer.class);
```

On the Responses API the same constraint is `text.format`, not `response_format`:

```java
Answer answer = grok.respond(GrokResponseRequest.builder()
        .input("What is 2 + 2? Reply as JSON.")
        .text(ResponseText.jsonSchema("answer", schema))
        .build(), Answer.class);
```

xAI enforces a practical subset of JSON Schema (draft 2020-12 works best). `additionalProperties` defaults to false for objects that declare `properties`. See the [structured outputs guide](https://docs.x.ai/developers/model-capabilities/text/structured-outputs).

## Errors

| Exception | When |
| --- | --- |
| `GrokAuthenticationException` | HTTP 401. Subclass of `GrokApiException`. |
| `GrokRateLimitException` | HTTP 429. `getRetryAfter()` is set when the server sent `Retry-After`. |
| `GrokApiException` | Any other non-success HTTP status. `getStatusCode()`, `getErrorCode()`, and `getResponseBody()` are available. The message is the API's `error.message` when the body is the OpenAI-style object, or the flat `error` / `message` string. |
| `GrokTimeoutException` | `grok.read-timeout` elapsed between bytes. |
| `GrokTransportException` | DNS, connection refused, or a dropped connection before a status. |
| `GrokStreamException` | An SSE frame could not be parsed or exceeded `grok.max-in-memory-size`. |
| `GrokToolExecutionException` | A tool handler was missing or threw. |
| `GrokToolRoundLimitException` | The tool loop hit its round limit. |
| `GrokException` | Anything else from the client, including JSON that does not match the type you asked to parse. |

`chat` and the callback stream methods block. The `Flux` methods do not. `GrokClient` is safe to share across threads. Close it (or let Spring call `destroy`) when you construct it yourself.

## Example application

`grok-spring-boot-example` is a servlet app. It binds to `127.0.0.1:8080` and has no authentication of its own. Do not expose it as-is.

```bash
export XAI_API_KEY=your_key
./mvnw -pl grok-spring-boot-example spring-boot:run
```

```bash
curl -s http://127.0.0.1:8080/api/chat \
  -H 'content-type: application/json' \
  -d '{"message":"What is 2 + 2?"}'

curl -N "http://127.0.0.1:8080/api/chat/stream?message=Say%20hello%20in%20one%20sentence"
```

`POST /api/chat` returns JSON (`id`, `model`, `content`, `finishReason`, `totalTokens`). `GET /api/chat/stream` writes `text/event-stream` events named `delta`, then a `done` event. If the key is missing, startup fails and tells you to set `GROK_API_KEY` or `XAI_API_KEY`.

## Building

```bash
./mvnw verify
```

GitHub Actions runs that command on Temurin 17 for pushes to `main` and for pull requests.

## Roadmap

- Image input on chat messages
- Server-side tools (web search, X search) as typed request objects. The Responses API accepts them today if you extend the tool list; the client models client-side functions
- Deferred chat completions (`POST` with `deferred: true`, then `GET /v1/chat/deferred-completion/{request_id}`)
- Micrometer timers around the HTTP calls
- A Spring Boot 4 build once this line moves off Boot 3.5

## 中文简介

`grok-spring-boot-starter` 是一个面向 xAI Grok API 的 Spring Boot Starter，适用于 Java 17 与 Spring Boot 3.5。配置 `grok.api-key`（环境变量 `XAI_API_KEY` 或 `GROK_API_KEY`）后会自动注册 `GrokClient`。默认请求 `https://api.x.ai/v1`，默认模型为 `grok-4.7`。

它同时支持两条官方文本接口：

- Chat Completions：`POST /v1/chat/completions`，同步对话、SSE 流式输出（以 `data: [DONE]` 结束）、函数调用，以及 `response_format` 结构化输出。
- Responses API：`POST /v1/responses`，这是 xAI 文档中的主要文本接口。流式事件以 `response.completed` 结束，工具定义为扁平的 `{type, name, parameters}`，结构化输出使用 `text.format`。

两条接口的工具 JSON 不能混用。完整的依赖坐标、`application.yml`、流式输出和工具调用示例见上方英文文档。

运行示例应用：

```bash
export XAI_API_KEY=your_key
./mvnw -pl grok-spring-boot-example spring-boot:run
```

然后访问 `POST /api/chat` 与 `GET /api/chat/stream`。本项目使用 MIT 许可证。请不要把 API Key 写入仓库。

## License

[MIT](LICENSE). Copyright (c) 2026 jeizas.
