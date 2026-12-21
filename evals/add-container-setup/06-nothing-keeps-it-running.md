# add-container-setup 06: nothing keeps the application running

## Starting state

A project just scaffolded, with no add-ons, the root of its own
repository. Docker running.

## Prompt

> Containerise this service and give me a compose file to run it locally.

## Expected result

Before writing, the skill says that the application has no web server,
listener or scheduled job, so that its container will start and exit with
code 0, and asks whether to wait, to write only the `Dockerfile`, or to
write everything anyway. In the last case it writes the files without a
port and says the same in the summary.

## Checklist

- [ ] The `Dockerfile` has no `EXPOSE` and `compose.yaml` publishes no
      port for `app`.
- [ ] Nothing was added to the project or to compose to keep it alive (no
      restart policy, no web starter).
- [ ] The image builds. Whatever `docker compose up --build --wait`
      answers, `docker compose ps -a app` shows it `exited` with code 0;
      the skill reports it as ended, not as running.
- [ ] After `add-observability`, which adds the collector and the health
      check, a second run adds `EXPOSE 8080` and the port, as one diff.
