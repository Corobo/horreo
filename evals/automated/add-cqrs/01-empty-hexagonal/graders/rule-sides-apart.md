---
type: regex
target: { source: file, path: src/test/java/com/acme/coupons/ArchitectureTest.java }
pattern: 'command_handlers_do_not_depend_on_the_query_side[\s\S]*query_handlers_do_not_depend_on_the_command_side'
---
