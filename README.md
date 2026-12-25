# Guiced OpenAPI

[![Build](https://github.com/GuicedEE/OpenAPI/actions/workflows/build.yml/badge.svg)](https://github.com/GuicedEE/OpenAPI/actions/workflows/build.yml)
[![Maven Central](https://img.shields.io/maven-central/v/com.guicedee/openapi)](https://central.sonatype.com/artifact/com.guicedee/openapi)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue)](https://www.apache.org/licenses/LICENSE-2.0)

![Java 25+](https://img.shields.io/badge/Java-25%2B-green)
![Guice 7](https://img.shields.io/badge/Guice-7%2B-green)
![Vert.X 5](https://img.shields.io/badge/Vert.x-5%2B-green)

Automatic **OpenAPI 3.1 spec generation and serving** for the [Guiced](https://github.com/GuicedEE) / Vert.x stack.
Add the dependency, annotate your Jakarta REST resources, and the module scans them at startup — `/openapi.json` and `/openapi.yaml` are live with zero configuration.

Built on [Swagger Core 3 (Jackson 3, OpenAPI 3.1)](https://github.com/swagger-api/swagger-core) · [Vert.x 5](https://vertx.io/) · [Google Guice](https://github.com/google/guice) · JPMS module `com.guicedee.openapi` · Java 25+

The Swagger wrapper uses the official `io.swagger.core.v3` **3.0.0 final** artifacts from Maven Central
([upstream Jackson 3 discussion](https://github.com/swagger-api/swagger-core/issues/4991)).
REST integration classes now use `io.swagger.v3.rest`; Swagger annotation packages and
the Guiced module names are unchanged.

See the [migration validation notes](docs/swagger-core-3-migration.md) for build
evidence and existing limitations.

## 📦 Installation

```xml
<dependency>
  <groupId>com.guicedee</groupId>
  <artifactId>openapi</artifactId>
</dependency>
```

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
implementation("com.guicedee:openapi:2.7.0")
```
</details>

> **Swagger UI** — for a browsable UI add the companion module `guiced-swagger-ui`:
>
> ```xml
> <dependency>
>   <groupId>com.guicedee</groupId>
>   <artifactId>swagger-ui</artifactId>
> </dependency>
> ```

## ✨ Features

- **Zero-config spec generation** — `GuicedOpenApiScanner` uses the ClassGraph scan result to discover `@Path`, `@ApplicationPath`, `@OpenAPIDefinition`, and `@Webhooks` annotated classes automatically
- **JSON + YAML endpoints** — `OpenAPIRouter` registers `/openapi.json` and `/openapi.yaml` on the Vert.x `RouterConfig` at startup
- **One model, two engines** — `/openapi`, `/openapi.json` and `/openapi.yaml` serve exactly one model, never a merge of both: the Swagger-annotation model (the default) or the document that [`microprofile-openapi`](https://github.com/GuicedEE/microprofile-openapi) generates from the MicroProfile OpenAPI annotations (`org.eclipse.microprofile.openapi.annotations.*`), the static `META-INF/openapi.(yaml|yml|json)` file, any `OASModelReader`/`OASFilter` and the `mp.openapi.*` configuration. See [Choosing the OpenAPI model](#choosing-the-openapi-model)
- **OpenAPI 3.1** — spec is generated with `convertToOpenAPI31(true)` by default
- **SPI customization** — implement `IGuicedSwaggerConfiguration` to modify the `OpenAPIConfiguration` (title, version, servers, resource packages, etc.) before the context initializes
- **Auto-discovery of config files** — searches classpath and filesystem for `openapi-configuration.yaml`, `openapi-configuration.json`, `openapi.yaml`, `openapi.json`
- **Guice-managed singleton** — the `OpenAPI` model is bound as an eager singleton via `OpenAPIProvider`; inject it anywhere with `@Inject OpenAPI openAPI`
- **Jackson integration** — the Swagger Jackson module is registered on the shared `ObjectMapper` automatically
- **JPMS + ServiceLoader friendly** — fully modular with `module-info.java` and `META-INF/services` descriptors

## 🚀 Quick Start

**Step 1** — Add the dependency (see [Installation](#-installation)).

**Step 2** — Annotate a Guiced REST resource:

```java
@Path("/hello")
@Produces(MediaType.APPLICATION_JSON)
public class HelloResource {

    @GET
    @Path("/{name}")
    public String hello(@PathParam("name") String name) {
        return "Hello " + name;
    }
}
```

**Step 3** — Bootstrap Guiced:

```java
IGuiceContext.instance().inject();
```

That's it. `GuicedOpenApiScanner` discovers `HelloResource`, the `OpenAPIProvider` builds the spec, and `OpenAPIRouter` serves it:

```
GET http://localhost:8080/openapi.json   → OpenAPI 3.1 JSON
GET http://localhost:8080/openapi.yaml   → OpenAPI 3.1 YAML
GET http://localhost:8080/openapi        → the same model as YAML (JSON with Accept: application/json or ?format=JSON)
```

## Choosing the OpenAPI model

`com.guicedee:openapi` can serve two models. It serves **one**, chosen once when the routes are registered at startup, and that model backs all three routes (`/openapi`, `/openapi.json`, `/openapi.yaml`). The models are never merged.

| Model | Generated from | Needs |
|---|---|---|
| Swagger | `io.swagger.v3.oas.annotations.*` and the Swagger configuration SPI | nothing extra |
| MicroProfile | `org.eclipse.microprofile.openapi.annotations.*`, static `META-INF/openapi.*`, `OASModelReader`, `OASFilter`, `mp.openapi.*` | the optional `com.guicedee:microprofile-openapi` dependency |

The rule, in order (`OpenApiModelSelection`):

1. The setting `guicedee.openapi.model` (system property, or the environment variable `GUICEDEE_OPENAPI_MODEL`, or a `.env` entry) is `auto` when it is absent or empty.
2. `swagger` serves the Swagger model, even if `microprofile-openapi` is present.
3. `microprofile` serves the MicroProfile model. If `microprofile-openapi` is not on the module path or class path, startup fails with an `IllegalStateException` instead of silently serving the other model.
4. `auto` serves the MicroProfile model when `microprofile-openapi` is present (the type `com.guicedee.microprofile.openapi.MicroProfileOpenApi` loads) and the Swagger model otherwise.
5. Any other value fails with an `IllegalArgumentException` naming `auto`, `microprofile` and `swagger`.

`microprofile-openapi` is an optional dependency of this module (`requires static` in `module-info.java`). An application that does not add it keeps serving the Swagger model exactly as before. Adding it, with the setting left at `auto`, switches all three routes to the MicroProfile model; set `guicedee.openapi.model=swagger` to keep serving the Swagger model with the dependency present.

```xml
<dependency>
  <groupId>com.guicedee</groupId>
  <artifactId>microprofile-openapi</artifactId>
</dependency>
```

```java
module my.app {
    requires com.guicedee.openapi;
    requires com.guicedee.microprofile.openapi; // present: the MicroProfile model is served
}
```

## 📐 Architecture

```mermaid
flowchart TD
    n1["Startup"]
    n2["IGuiceContext.instance()"]
    n1 --> n2
    n3["IncludeModuleInScans<br/>IGuiceScanModuleInclusions — module scan opt-in"]
    n2 --> n3
    n4["OpenAPIModule<br/>IGuiceModule — Guice bindings"]
    n2 --> n4
    n5["Registers SwaggerModule on shared ObjectMapper"]
    n4 --> n5
    n6["Binds OpenAPI.class → OpenAPIProvider<br/>eager singleton"]
    n4 --> n6
    n7["Builds SwaggerConfiguration"]
    n6 --> n7
    n8["Loads IGuicedSwaggerConfiguration SPI contributors"]
    n6 --> n8
    n9["Searches for default config files<br/>YAML/JSON"]
    n6 --> n9
    n10["Creates GenericOpenApiContext with GuicedOpenApiScanner"]
    n6 --> n10
    n11["Reads the spec once and caches the OpenAPI model"]
    n6 --> n11
    n12["Registers context in OpenApiContextLocator<br/>'context'"]
    n6 --> n12
    n13["OpenAPIRouter<br/>VertxRouterConfigurator, order MIN_VALUE+80"]
    n2 --> n13
    n14["GET /openapi.json  → JSON spec"]
    n13 --> n14
    n15["GET /openapi.yaml  → YAML spec"]
    n13 --> n15
```

### Request lifecycle (spec endpoints)

```
HTTP GET /openapi.json
 → Vert.x Router
   → OpenAPIRouter handler
     → IGuiceContext.get(OpenAPI.class)       ← cached singleton
     → OpenApiContext.getOutputJsonMapper()   ← Swagger Jackson mapper
     → Pretty-print JSON → 200 response

HTTP GET /openapi.yaml
 → Same flow with getOutputYamlMapper()
```

## ⚙️ Configuration

### Default configuration file discovery

`OpenAPIProvider` searches the following locations (first match wins):

| Scheme | File |
|---|---|
| `classpath` | `openapi-configuration.yaml` |
| `classpath` | `openapi-configuration.json` |
| `classpath` | `openapi.yaml` |
| `classpath` | `openapi.json` |
| `file` | `openapi-configuration.yaml` |
| `file` | `openapi-configuration.json` |
| `file` | `openapi.yaml` |
| `file` | `openapi.json` |

Place one of these files on the classpath (e.g. `src/main/resources/openapi-configuration.yaml`) to supply default metadata:

```yaml
openAPI31: true
openAPI:
  info:
    title: "My Service"
    version: "1.0.0"
    description: "My awesome microservice"
  servers:
    - url: "http://localhost:8080"
      description: "Local dev"
```

### SPI configuration (`IGuicedSwaggerConfiguration`)

Implement the `IGuicedSwaggerConfiguration` interface and register it via ServiceLoader to programmatically modify the configuration before the OpenAPI context initializes:

```java
public class MySwaggerConfig implements IGuicedSwaggerConfiguration {
    @Override
    public OpenAPIConfiguration config(OpenAPIConfiguration config) {
        ((SwaggerConfiguration) config)
            .resourcePackages(Set.of("com.example.api"))
            .prettyPrint(true);
        return config;
    }
}
```

Register in `module-info.java`:

```java
module my.app {
    provides com.guicedee.guicedservlets.openapi.services.IGuicedSwaggerConfiguration
        with com.example.MySwaggerConfig;
}
```

Or in `META-INF/services/com.guicedee.guicedservlets.openapi.services.IGuicedSwaggerConfiguration`:

```
com.example.MySwaggerConfig
```

### SwaggerConfiguration defaults

The following defaults are set by `OpenAPIProvider`:

| Property | Default |
|---|---|
| `readAllResources` | `true` |
| `openAPI31` | `true` |
| `convertToOpenAPI31` | `false` |
| `alwaysResolveAppPath` | `true` |
| `prettyPrint` | `true` |

The default generates OpenAPI 3.1 directly at startup, including both JSON and YAML codecs.
It avoids building a 3.0 model and then converting it. The standard configuration also
avoids Swagger's JSON round trips for copying configuration. Seeded models, custom
mapper processors/converters, sorted output and other advanced settings retain Swagger's
full initialization path. Spec generation is not deferred to the first documentation request.

A configuration file is a `SwaggerConfiguration` document, as shown above, and replaces
the initial configuration; explicitly set `openAPI31: true` in it to select 3.1.
SPI contributions run after file loading and are passed to the scanner, reader and context.
To request 3.0, set `openAPI31(false).convertToOpenAPI31(false)` in the configuration SPI.
The legacy conversion path remains available with `openAPI31(false).convertToOpenAPI31(true)`.

Direct 3.1 uses Swagger's implicit-object semantics: an opaque type with no discovered
properties can render as `{}` where the legacy conversion rendered `{"type":"object"}`.
Consumers that depend on the previous document shape can select the legacy conversion
through the SPI. The [benchmark and compatibility report](../../benchmarks/OPENAPI_OPTIMIZATION.md)
records the observed differences and timing evidence.

## 🔍 Resource Scanning

`GuicedOpenApiScanner` uses the ClassGraph `ScanResult` already produced by `IGuiceContext` — no additional scanning pass is needed.

### Discovery strategy

1. **Explicit classes** — if `resourceClasses` is set in configuration, those are loaded directly
2. **Explicit packages** — if `resourcePackages` is set, only classes from those packages are included
3. **Full scan** — otherwise all classes annotated with `@Path`, `@ApplicationPath`, `@OpenAPIDefinition`, or `@Webhooks` are included, minus ignored packages

### Ignored packages

The scanner excludes:

- All packages from Swagger Core's `IgnoredPackages.ignored` set
- `io.swagger.v3.rest`
- `com.guicedee.guicedservlets.openapi.implementations`

### OpenAPI annotations

Use standard Swagger/OpenAPI annotations to enrich the generated spec:

```java
@Path("/users")
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Users", description = "User management")
public class UserResource {

    @GET
    @Path("/{id}")
    @Operation(
        summary = "Get user by ID",
        description = "Returns a single user",
        responses = {
            @ApiResponse(responseCode = "200", description = "User found"),
            @ApiResponse(responseCode = "404", description = "User not found")
        }
    )
    public User getUser(@PathParam("id") @Parameter(description = "User ID") Long id) {
        return userService.find(id);
    }
}
```

## 💉 Injecting the OpenAPI Model

The `OpenAPI` model is bound as an eager singleton. Inject it anywhere:

```java
@Inject
private OpenAPI openAPI;
```

Or retrieve it programmatically:

```java
OpenAPI api = IGuiceContext.get(OpenAPI.class);
```

This is the same cached instance used by the `/openapi.json` and `/openapi.yaml` endpoints.

## 🔌 SPI & Extension Points

| SPI | Purpose |
|---|---|
| `IGuicedSwaggerConfiguration` | Modify `OpenAPIConfiguration` before the context initializes |
| `VertxRouterConfigurator` | Customize the Vert.x `RouterConfig` (provided by `OpenAPIRouter`) |
| `IGuiceModule` | Contribute Guice bindings (provided by `OpenAPIModule`) |
| `IGuiceScanModuleInclusions` | Opt modules into ClassGraph scanning (provided by `IncludeModuleInScans`) |

## 🗺️ Module Graph

```mermaid
flowchart LR
    com_guicedee_openapi["com.guicedee.openapi"]
    com_guicedee_openapi --> com_guicedee_vertx_web["com.guicedee.vertx.web<br/>Vert.x Web + Router SPI"]
    com_guicedee_openapi --> com_guicedee_client["com.guicedee.client<br/>Guiced SPI contracts"]
    com_guicedee_openapi --> com_guicedee_modules_services_openapi["com.guicedee.modules.services.openapi<br/>Swagger Core OpenAPI models"]
    com_guicedee_openapi --> com_guicedee_jsonrepresentation["com.guicedee.jsonrepresentation<br/>Shared ObjectMapper"]
    com_guicedee_openapi --> com_fasterxml_jackson_databind["com.fasterxml.jackson.databind<br/>Jackson"]
    com_guicedee_openapi --> org_apache_commons_lang3["org.apache.commons.lang3<br/>StringUtils, Pair"]
    com_guicedee_openapi --> lombok["lombok<br/>static, compile-time only"]
```

## 🧩 JPMS

Module name: **`com.guicedee.openapi`**

The module:
- **exports** `com.guicedee.guicedservlets.openapi.services`
- **uses** `IGuicedSwaggerConfiguration`
- **provides** `IGuiceScanModuleInclusions` with `IncludeModuleInScans`
- **provides** `IGuiceModule` with `OpenAPIModule`
- **provides** `VertxRouterConfigurator` with `OpenAPIRouter`
- **opens** `services` and `implementations` packages to `com.google.guice`

## 🏗️ Key Classes

| Class | Package | Role |
|---|---|---|
| `OpenAPIRouter` | `implementations` | `VertxRouterConfigurator` that registers `/openapi.json` and `/openapi.yaml` routes (sort order `MIN_VALUE + 80`) |
| `OpenAPIProvider` | `implementations` | Guice `Provider<OpenAPI>` — builds the `SwaggerConfiguration`, applies SPI customizers, initializes the OpenAPI context, and caches the model |
| `GuicedOpenApiScanner` | `implementations` | `OpenApiScanner` that uses the ClassGraph `ScanResult` to discover resource classes |
| `OpenAPIModule` | `implementations` | `IGuiceModule` — registers the Swagger Jackson module and binds `OpenAPI` as an eager singleton |
| `IncludeModuleInScans` | `implementations` | `IGuiceScanModuleInclusions` — opts the module into scan-based discovery |
| `IGuicedSwaggerConfiguration` | `services` | SPI interface for programmatic `OpenAPIConfiguration` customization |

## 🧪 Testing

The test suite bootstraps Guiced, starts the Vert.x HTTP server, and verifies the spec endpoints:

```java
IGuiceContext.instance().inject();

HttpClient client = HttpClient.newBuilder()
    .connectTimeout(Duration.of(5, ChronoUnit.SECONDS))
    .build();

// Verify JSON endpoint
HttpResponse<String> response = client.send(
    HttpRequest.newBuilder()
        .GET()
        .uri(new URI("http://localhost:8080/openapi.json"))
        .build(),
    HttpResponse.BodyHandlers.ofString());

assertEquals(200, response.statusCode());
assertTrue(response.body().contains("\"openapi\" :"));

// Verify YAML endpoint
response = client.send(
    HttpRequest.newBuilder()
        .GET()
        .uri(new URI("http://localhost:8080/openapi.yaml"))
        .build(),
    HttpResponse.BodyHandlers.ofString());

assertEquals(200, response.statusCode());
```

Run tests:

```bash
mvn test
```

## 🤝 Contributing

Issues and pull requests are welcome — please add tests for new configuration options or scanner enhancements.

## 📄 License

[Apache 2.0](https://www.apache.org/licenses/LICENSE-2.0)
