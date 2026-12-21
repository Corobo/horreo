# {{projectName}}

## Build and test

Requires JDK {{javaVersion}}. Maven is provided by the wrapper of the repository; run the commands from this folder.

```bash
{{wrapper}} verify
```

## Run

```bash
{{wrapper}} spring-boot:run
```

With no web server, message listener or scheduled job there is nothing to keep it running: it starts and exits with
code 0.
