# Preview: additional protections for updates and file transfers

These 15 guardrails are separate from command suggestions and the workspace/runtime guards.

| # | Protection | Where |
|---|---|---|
| 1 | Update API requests must point to release metadata for the Klyro repository. | App Updates |
| 2 | Only the intended asset type and repository are accepted: a manifest cannot be submitted as an APK or vice versa. | App Updates |
| 3 | URLs containing user credentials are refused rather than forwarded. | App Updates |
| 4 | Nonstandard HTTPS ports are refused. | App Updates |
| 5 | Each redirect must stay on HTTPS. | App Updates |
| 6 | Redirects can only reach the known GitHub release CDN hosts; the HTTP library cannot bypass the check. | App Updates |
| 7 | A redirect loop or more than four redirects stops the request. | App Updates |
| 8 | Published sizes may lower the allowed download size but cannot raise the application limit. | App Updates |
| 9 | Duplicate entries named as the APK or metadata abort a release lookup instead of using the first match. | App Updates |
| 10 | Export rejects parent-directory segments even when the final file would still be under HOME. | File export |
| 11 | Export rejects symbolic links anywhere in the relative path, not just at the end. | File export |
| 12 | Parallel imports cannot replace a file with the same name; the destination is reserved atomically. | File import |
| 13 | A bulk import examines at most 500 entries across all authorized folders, including skipped entries. | Folder import |
| 14 | A bulk import writes at most 128 MiB of staged data across all authorized folders, including partial transfers. The 32 MiB per-file and 30-file caps still apply. | Folder import |
| 15 | An already running bulk import cannot be started a second time from the same screen. | Folder import |

The file checks are safeguards within Klyro's private app storage, not a sandbox against processes running under the same Android UID. The in-app installer still verifies package identity, version, SHA-256 and signing certificate.
