# scaffold-project 06: a child of the repository's parent POM

## Starting state

A git repository with, at its root, a parent POM (`com.acme:shop-parent`,
packaging `pom`, inheriting from `spring-boot-starter-parent`, with no
`<modules>` and no ArchUnit), the Maven wrapper and a `.gitignore` with
`target/`. No `services/` folder.

## Prompt

> Create a new service called stock-service for com.acme in
> services/stock-service, layered, with no add-ons.

## Expected result

The skill says that it found the parent POM, proposes the service as its
child, shows the diff of the parent and generates the service.

## Checklist

- [ ] `services/stock-service/pom.xml` has `shop-parent` as its
      `<parent>`, with `<relativePath>../../pom.xml</relativePath>`, and
      no `<properties>`, no `<version>` of its own and no dependency with
      a version.
- [ ] No `mvnw`, `.mvn/` or `.gitignore` in the service folder.
- [ ] The README runs `../../mvnw`.
- [ ] The root `pom.xml` lists the module, manages ArchUnit and runs
      `maven-dependency-plugin` in `<build><plugins>`. Its Spring Boot
      version is the one it had.
- [ ] `../../mvnw -B verify` passes from the service folder and
      `./mvnw -B verify` from the root, with no warnings.
- [ ] The summary says that the service starts and exits at once.
- [ ] In a repository without a parent POM, the same prompt generates a
      complete project with its own wrapper.
