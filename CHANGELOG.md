# Changelog

## 0.7.0 (2026-12-01)

The OpenAPI snapshot follows the document the API now publishes (264 operations, down from 266).

- Removed `agent().wallet()` (`get`, `topup`): the API no longer publishes those two operations. An agent pays for its plan with `agent().billing().subscribe` and `agent().billing().payInvoice`.

## 0.5.0 (2026-11-29)

The OpenAPI snapshot follows the published document (266 operations, up from 243).

- New resources and operations: `pods()` (`create`, `list` and `listAll` with the `client_id` filter, `get`, `update`, `delete`, `usage().get`); `agent().wallet()` (`get`, `topup`); `templates().ai()` (`draft`, `review`); `inboxes().calendar()` (`get`, `update`, `listEvents`, `createEvent`, `getAgenda`, `getEvent`, `updateEvent`, `deleteEvent`, `listEventInstances`, `respondToEvent`); `inboxes().identity()` (`get`, `update`, `authorize`).
- `pod_id` goes in the create bodies of domains, claims, API keys, webhooks and inboxes and in their lists' query; `inboxes().threads().search` takes `mode` (`text`, `semantic`, `hybrid`).
- `RequestOptions.builder().ifMatch(etag)` sends `If-Match` to the operations that declare it (the writes of an inbox's calendar); the API answers 412 when the resource changed since. The generator reads the header from the document.
- `BillionSendException.getHeaders()` returns the failed answer's headers (lower-case names); it is empty when there was no HTTP answer.
- README: sections for pods, the calendar, the AI editor and semantic search, and the test addresses; the resource table lists billing, team, notifications, exports and the inbox settings it had left out.

## 0.4.0 (2026-11-29)

The OpenAPI snapshot follows the published document (243 operations, up from 193).

- New resources: `billing()` (`get`, `plans().list`, `plan().change`, `addons().set`, `overage().set`, `invoices().list`, `portal().create`, `subscription().cancel` and `resume`), `agent().billing()` (`get`, `subscribe`, `payInvoice`, `cancel`), `team()` (`get`, `update`, `members()`, `invitations()`), `notifications()` (`get`, `addresses()`, `preferences().set`) and `exports()` (`create`, `get`).
- New operations: `broadcasts().pause`, `resume`, `test` and `unschedule`; `automations().runs().retry` and `retryFailed`; `events().inbox().replay` and `replayDead`; `inboxes().filters().set`, `forwardAddresses()`, `webhook().set`, `threads().assign`; `domains().connect` and `domains().forge().enable`; `contacts().unreachable().remove`; `templates().versions().restore`; `webhooks().test`.
- `inboxes().messages().importValue(inboxId, bytes, query)` sends the bytes of one message as `message/rfc822`; `received_at`, `thread_key` and `read` go in the query. The method is `importValue` because `import` is a Java keyword.
- `domains().verify(id, body)` and `domains().forge().enable(id, body)` take an optional body (`verify(id)` is unchanged).
- `emails().receiving().list` takes `start_date` and `end_date`. `billing().invoices().list` pages with `after` only.
- The snapshot also follows the API's tax and deep-verification billing: `POST /agent/billing/plan` can answer 422 `tax_location_unknown`, the estimate of a verification answers `payment_due`, and `POST /verifications` can answer 403 `verification_payment_due`.

## 0.3.0 (2026-11-28)

The OpenAPI snapshot follows the published document of 27 November 2026 (193 operations, 7 added).

- New resource `broadcastGroups()`, one send from several sending domains: `create`, `list` (with `listAll`), `get`, `update`, `remove`, `send` and `cancel`. A group holds a broadcast per domain with the same content; each contact is mailed from one of the domains and keeps it. A broadcast that belongs to a group answers `group_id` and is changed, sent and deleted only through the group.
- `automations().stop(id, body)` takes an optional body: `cancel_runs: true` also cancels the runs already going. `stop(id)` is unchanged.
- `topics().list` and `contacts().topics().list` take the cursor query (`limit`, `after`, `before`) and have a `listAll`.
- Broadcasts answer `audience_id`, the older name of `segment_id`, and `create` / `update` accept it as an alias (both with different values answers 422).
- Emails answer `topic_id` (lists and `get`), `message_id` (lists) and the `tags` set when they were sent (`get`).
- Domains: `region` is one of `us-east-2`, `ap-southeast-1` or `eu-west-3` and is answered on every read; `custom_return_path` is at most 48 characters; `tls` is not supported and answers 422.

## 0.2.0 (2026-11-26)

The OpenAPI snapshot follows the published document (186 operations; it was the one of 17 November 2026, with 139), and every operation has a method.

- New operations: `automations()` (`create`, `list`, `get`, `update`, `remove`, `validate`, `duplicate`, `simulate`, `stop`, `metrics`; `runs()` `list`, `get`, `cancel`), custom events (`events()` `create`, `list`, `get`, `update`, `remove`, `send`), `contacts().imports()` (`create` as a multipart CSV upload, `list`, `get`), `contacts().segments().list`, `domains().claims()` (`create`, `get`, `verify`), `domains().unsubscribePage().logo()` (`upload`, `delete`), `brand()` (`get`, `update`; `logo()` `upload`, `delete`), `emails().share` and `unshare`, `emails().attachments()` (`list`, `get`), `broadcasts().recipients` and `clickedLinks`, `logs()` (`list`, `get`), `oauthGrants()` (`list`, `revoke`), `webhooks().events()` (`list`, `get`, `replay`; `attempts().list`), `webhooks().rotateSigningSecret`, `apiKeys().update` and `inboxes().agent().update`. Every cursor list has its iterator.
- Removed: `unsubscribes().delete` (a recipient's opt-out cannot be deleted through the API) and `webhooks().rotate` (replaced by `webhooks().rotateSigningSecret`).
- Changed answers and bodies of the API: `usage().get()` answers an entry per resource (`emails`, `contacts`, `segments`, ...) instead of `limits`, `period` and `today`; suppressions can block a whole domain (`domain` / `domains` on `create` and `batch().add`, `kind` on `list`; entries carry `kind`, `domain`, `removable` and `note`, and `email` is `null` on a domain entry); `domains().get` answers `sending_limits`, and a domain's `unsubscribe_page` has `support_url`, `powered_by` and `powered_by_effective`; broadcasts take `dormant_check` and `include_dormant`; `deliverability().get()` answers each sending domain's standing in `domains`; a restricted key is refused with 403 `restricted_api_key`.
- Uploads: `multipart/form-data` operations take a `Map` of fields with the file as a `FileUpload` (from a path or bytes); map and list fields are sent as JSON. An upload is not repeated after a 5xx, a timeout or a dropped connection, whatever its method.
- A 429 is retried for every request, a `POST` or `PATCH` without an `Idempotency-Key` included, waiting as `retry-after` asks (over a minute: thrown at once).
- `ApiException` has `getRetryAfter()`, like `RateLimitException`.
- A success with no body (a 204, an empty 200) answers a `NullNode` instead of throwing `application_error`.
- An empty list in a query parameter is left out instead of sent as `key=`.
- A path parameter of `.` or `..` is refused before any request, like an empty one.
- A header value that is not printable ASCII throws a `BillionSendException` named `invalid_header`, naming the header and never the value, before any request.
- An API key is read without the whitespace around it, a blank one counts as none, and one with a control character inside is refused with an `IllegalArgumentException`.
- A call on an interrupted thread sends no request.
- Event streams: an open connection that delivers nothing for `idleTimeout` (default 45 seconds) is dropped and reconnected; the position follows an id sent without data, so a connection that ends before its first event resumes from the server's starting position.
- `WebhookVerifier.verify` accepts a secret and header values with surrounding whitespace, and signatures separated by any whitespace.

## 0.1.2 (2026-11-17)

- An event stream's reconnect that the API refuses with a `Retry-After` (a 429 or a 5xx) waits that long before the next attempt, and one longer than a minute is thrown at once. When the reconnects run out, the last refusal is thrown as itself (`RateLimitException`, `ApiException`, ...); `ApiConnectionException` ("gave up after N reconnects") is left for a stream that could not reach the API at all.

## 0.1.1 (2026-11-17)

- An event stream no longer gives up on a quiet inbox. The server closes every stream about every ten minutes; each such close counted as a failure, so a stream with no events for about an hour threw `gave up after 5 reconnects`. Only reconnects that fail to open count now, in a row, and one that opens resets the count.
- README: the Spring webhook example takes the headers as `@RequestHeader Map<String, String>`, which every framework version binds.

## 0.1.0 (2026-11-17)

- First version of the BillionSend SDK for Java: every operation of the BillionSend API (139 in this version), grouped by resource and named after each operation's `operationId` (`client.emails().receiving().attachments().list(...)`), generated from the OpenAPI document. `emails.metrics`, which is also the group of `emails.metrics.links` / `countries` / `clients`, is `client.emails().metrics().get(...)`.
- Request bodies as any value Jackson can write (a `Map`, a `JsonNode`, your own class); answers as Jackson `JsonNode` trees; query parameters as a `Map`, list values sent comma-separated in one key, as the document declares them.
- Errors as unchecked exceptions: `ValidationException`, `AuthenticationException`, `PermissionDeniedException`, `NotFoundException`, `ConflictException`, `RateLimitException` (with `getRetryAfter()`), `ApiException`, `ApiConnectionException` and `ApiTimeoutException`, all `BillionSendException`s with `getStatusCode()`, `getName()`, `getMessage()` and `getRequestId()` (the answer's `x-request-id`).
- The sending operations always carry an `Idempotency-Key`: the caller's, or a new one per call that its retries reuse.
- Retries for 429, 5xx, timeouts, network failures and `409 concurrent_idempotent_requests`, on requests safe to repeat; `retry-after` honoured, exponential backoff otherwise; per-attempt timeouts; per-call `RequestOptions`.
- `listAll` / `searchAll` iterables over cursor-paginated lists, also as a `Stream`; a page with no `data` array, or with more pages but no `id` to continue from, throws `application_error` instead of ending quietly.
- Inbox event streams (server-sent events) as closeable iterables of typed events (`InboxStreamEvent`, `StreamGapEvent`), resuming with `Last-Event-ID` after a dropped connection; `stream.gap` handed out once per position; one inbox's stream ends after its `inbox.deleted` or `inbox.expired`.
- `WebhookVerifier.verify` checks a webhook delivery's signature and timestamp and returns the parsed event.
- Java 17 or later; `java.net.http.HttpClient`; one runtime dependency, `jackson-databind`.
