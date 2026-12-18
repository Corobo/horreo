#!/usr/bin/env bash
# A Maven project that horreo did not create: a pom.xml and one class.
set -euo pipefail
mkdir -p src/main/java/com/acme/legacy
cat > pom.xml <<'POM'
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>com.acme</groupId>
  <artifactId>legacy-service</artifactId>
  <version>1.0.0</version>
</project>
POM
cat > src/main/java/com/acme/legacy/LegacyApplication.java <<'JAVA'
package com.acme.legacy;

public class LegacyApplication {
}
JAVA
