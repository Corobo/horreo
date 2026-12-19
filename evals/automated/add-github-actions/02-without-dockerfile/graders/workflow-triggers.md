---
type: regex
target: { source: file, path: .github/workflows/ci.yml }
pattern: 'on:\s*\n\s+push:\s*\n\s+branches: \[main\]\s*\n\s+pull_request:'
---
