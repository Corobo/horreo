<!-- synced from shared/references/java/versions.md; do not edit -->
# Java versions

The versions every skill uses for Java projects. They were taken from the
official release metadata on the date below and are the same ones the
verified examples build with.

Last verified: 2026-11-25

| Component | Version | Notes |
|---|---|---|
| Java | 25 | LTS |
| Spring Boot | 4.2.0 | `spring-boot-starter-parent`; manages most other versions |
| Maven | 3.10.2 | Through the wrapper |
| Maven Wrapper | 3.3.4 | `only-script` distribution: no binary in the repository |
| ArchUnit | 1.5.1 | `archunit-junit5` |

Dependencies managed by Spring Boot (JUnit, Mockito, AssertJ and the
Spring projects) take their version from the parent and are declared
without one.

Do not use a version that is not in this table. If a project needs a
component that is missing here, look up its latest stable release in its
official source and tell the user which version was chosen and where it
came from.
