# scaffold-project 05: modular monolith with modules of different bases

## Starting state

An empty directory. JDK 25 and Python 3.11+ available.

## Prompt

> Start a modular monolith called shop for com.acme with three modules:
> orders and inventory with hexagonal architecture, and payments as a
> simple layered module.

## Expected result

The agent writes one `[[modules]]` entry per module with its base,
renders the base templates once per module rooted at the module package,
and adds Spring Modulith. It does not create packages for add-ons.

## Checklist

- [ ] `horreo.toml` has `base = "modular-monolith"` and three
      `[[modules]]` entries: `orders` and `inventory` with
      `base = "hexagonal"`, `payments` with `base = "layered"`;
      `horreo_manifest.py validate` exits 0.
- [ ] `com.acme.shop.orders.domain` and
      `com.acme.shop.orders.application.port.in` exist;
      `com.acme.shop.payments.service` exists; `com.acme.shop.shared`
      exists and its `package-info.java` declares an open module.
- [ ] Each module package has a `package-info.java` that names the
      module, and its own `ArchitectureTest` in the test sources.
- [ ] `pom.xml` imports `spring-modulith-bom` with the version from
      `versions.md` and declares `spring-modulith-starter-core` without a
      version.
- [ ] `Application` sets `FullyQualifiedAnnotationBeanNameGenerator`.
- [ ] `./mvnw -B verify` succeeds with no warnings; `ModularityTest` and
      the three `ArchitectureTest` classes ran.
- [ ] A class in `payments` that uses a class of `orders.domain` makes
      `ModularityTest` fail.
- [ ] A class in `orders.domain` annotated with a Spring stereotype makes
      the `ArchitectureTest` of `orders` fail, and only that one.
