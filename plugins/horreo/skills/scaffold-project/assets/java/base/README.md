# {{projectName}}

## Build and test

Requires JDK {{javaVersion}}. Maven is provided by the wrapper.

```bash
./mvnw verify
```

## Run

```bash
./mvnw spring-boot:run
```

While it has no web server, message listener or scheduled job, nothing
keeps it running: it starts and exits with code 0.
