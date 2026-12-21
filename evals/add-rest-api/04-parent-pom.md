# add-rest-api 04: the version goes to a parent POM

## Starting state

The repository of
[add-container-setup 05](../add-container-setup/05-inside-a-monorepo.md)
before any add-on on a new service: `services/catalog-service/` is a
fresh `scaffold-project` (layered, `persistence` applied) whose `pom.xml`
was made a child of the root POM by hand, and the root POM manages
ArchUnit but not OpenAPI Generator.

## Prompt

> Add a REST API to catalog-service.

## Expected result

The OpenAPI Generator version is kept where the repository keeps its
versions: the root POM.

## Checklist

- [ ] The root `pom.xml` has `<openapi-generator.version>` in its
      properties and the plugin with that version in
      `<pluginManagement>`, shown as a diff before it was changed.
- [ ] The service's `pom.xml` declares `openapi-generator-maven-plugin`
      without `<version>`, with its executions and configuration.
- [ ] The build passes from the service folder.
