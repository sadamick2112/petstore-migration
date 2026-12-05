# ADR-0027: Context root /petstore and landing page

- **Status:** Accepted
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 3 design review)
- **Related:** ADR-0003, ADR-0005; `petstore-webapp.md` §1, §3

## Context
Legacy runs at context root `/petstore` (`P/application.xml:44-72`, `P/sun-j2ee-ri.xml:47-48`). Its welcome file is
`index.jsp` (`P/docroot/WEB-INF/web.xml:165-167`), a page of Populate links, an "enter the store" link and a link to
`/admin/` (`P/docroot/index.jsp:77-85`). ADR-0005 removes Populate, and admin is out of scope. No ADR said what
replaces `index.jsp`.

## Options considered
1. **Keep `/petstore`; `/` and `/index.jsp` redirect to `main.screen` (chosen).**
2. Serve at `/`, with the root redirecting to `main.screen`.
3. Keep `/petstore` with a simple index page that has only an "Enter the store" link.

## Decision
- `server.servlet.context-path=/petstore`.
- `GET /petstore/` and `GET /petstore/index.jsp` redirect (302) to `main.screen`.
- No Populate or admin links.

## Consequences
- Contract tests: **deviation** (ADR-0027) for the landing redirect. Every `*.screen`/`*.do` URL keeps its legacy
  path under `/petstore`.
