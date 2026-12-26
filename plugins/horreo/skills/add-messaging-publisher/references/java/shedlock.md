<!-- synced from shared/references/java/shedlock.md; do not edit -->
# Distributed lock with ShedLock

Scheduled work must run on one instance at a time. ShedLock keeps a lock
row per task in the service's own database. It is used by the outbox relay
of `messaging-publisher` and by every job of `scheduled-jobs`.

## Already set up?

ShedLock is set up once per project. Check before adding anything:

- the `pom.xml` declares `shedlock-spring`, and
- a migration creates the `shedlock` table, and
- a configuration class is annotated with `@EnableSchedulerLock`.

If all three exist, skip this file. If only some exist, add the missing
ones and tell the user what was incomplete.

## Dependencies

Versions come from [versions.md](versions.md). Add the property and the two
dependencies. If `pom.xml` inherits from a parent POM in the repository,
the property and the versions go there instead (*Inside a larger
repository* in the same file):

```xml
<shedlock.version>7.12.0</shedlock.version>
```

```xml
<dependency>
  <groupId>net.javacrumbs.shedlock</groupId>
  <artifactId>shedlock-spring</artifactId>
  <version>${shedlock.version}</version>
</dependency>
<dependency>
  <groupId>net.javacrumbs.shedlock</groupId>
  <artifactId>shedlock-provider-jdbc-template</artifactId>
  <version>${shedlock.version}</version>
</dependency>
```

## Table

A new migration (see [migrations.md](migrations.md) for the number):

```sql
create table shedlock (
    name       varchar(64)  primary key,
    lock_until timestamp    not null,
    locked_at  timestamp    not null,
    locked_by  varchar(255) not null
);
```

These two columns have no time zone, unlike any other of the project:
with `usingDbTime()` ShedLock writes the time in UTC without one. In a
`timestamp with time zone`, PostgreSQL would read it in the zone of the
session, which is that of the JVM: two instances could hold the same lock
at once if their zones differ, or on the night the clocks go forward.

## Configuration

One class in the configuration package (`config` in `layered`, the
configuration package of the naming variant in `hexagonal`,
`shared.config` in `vertical-slice` and in `modular-monolith`):

```java
package <configuration package>;

import javax.sql.DataSource;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Scheduling with a distributed lock: a task annotated with {@code @SchedulerLock} runs on one instance at a time.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
class SchedulingConfiguration {

    @Bean
    LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(JdbcTemplateLockProvider.Configuration.builder()
                .withJdbcTemplate(new JdbcTemplate(dataSource))
                .usingDbTime()
                .build());
    }
}
```

`usingDbTime()` takes the time from the database, so clock drift between
instances does not break the lock.

Spring Boot runs every scheduled method of an instance on one thread, so
a slow one holds back all the others, such as the relay of the outbox.
Give each its own in `application.yaml`:

```yaml
spring:
  task:
    scheduling:
      pool:
        size: 2 # one for each @Scheduled method
```

With `spring.threads.virtual.enabled`, which no skill sets, that property
does nothing and the methods with a fixed delay still share one thread:
tell the user.

## Using it

Each scheduled method has both annotations. The lock name is unique in the
service; `lockAtMostFor` is longer than the slowest expected run, but not
much longer: an instance that crashes in the middle of a run leaves its
lock behind, and no instance, not even that one restarted, runs the task
until `lockAtMostFor` has passed since the run started. The relay of the
outbox ends its run before that while the database answers, except with
a RabbitMQ that stops answering: then a run may outlast its lock, and
another instance may send the same events.

```java
@Scheduled(fixedDelayString = "${<prefix>.fixed-delay:PT1M}")
@SchedulerLock(name = "<unique-task-name>", lockAtMostFor = "PT5M")
public void run() { … }
```

In the integration tests the relay of the outbox runs as usual: the test
that reads the broker waits for it. The jobs of `scheduled-jobs` do not
run on their own there; that skill's reference says how.
