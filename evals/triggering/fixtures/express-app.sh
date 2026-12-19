#!/usr/bin/env bash
# A small Node.js service that has nothing to do with horreo.
set -euo pipefail
cat > package.json <<'JSON'
{
  "name": "status-page",
  "version": "1.0.0",
  "private": true,
  "main": "server.js",
  "scripts": { "start": "node server.js" }
}
JSON
cat > server.js <<'JS'
const http = require("node:http");

const checks = { database: () => true, queue: () => true };

const server = http.createServer((req, res) => {
  if (req.url !== "/health") {
    res.writeHead(404).end();
    return;
  }
  try {
    const failed = Object.keys(checks).filter((name) => !check[name]());
    res.writeHead(failed.length ? 503 : 200, { "content-type": "application/json" });
    res.end(JSON.stringify({ failed }));
  } catch (error) {
    res.writeHead(500).end();
  }
});

server.listen(process.env.PORT || 3000);
JS
