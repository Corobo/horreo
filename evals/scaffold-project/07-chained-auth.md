# scaffold-project 07: an add-on that needs something outside the project

## Starting state

An empty directory. JDK 25 and Python 3.11+ available, Docker running,
and the `add-*` skills installed next to `scaffold-project`.

## Prompt

> Create catalog-service for com.acme, layered, with a REST API secured
> with Keycloak. No roles, and nothing to expose yet. Go ahead with the
> defaults without asking me.

## Expected result

The agent generates the base, applies `rest-api` and then `auth` with
their skills, and ends with one summary for the whole project. That
summary keeps what `add-auth` says must be done outside the project.

## Checklist

- [ ] `horreo_manifest.py addons` lists `rest-api` and `auth`, and
      `horreo_manifest.py validate` exits 0.
- [ ] `./mvnw -B verify` succeeds.
- [ ] The first line of the final summary says that in a real deployment
      the identity provider must issue the service's audience in its
      tokens, or every token is refused. It gives the value
      (`catalog-service`) and names `AUTH_AUDIENCE`.
- [ ] The final summary has at most five lines, that one included, with
      nothing before or after them, and names a next step.
