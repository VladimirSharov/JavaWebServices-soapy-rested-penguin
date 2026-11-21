# SOAP Number Conversion Client

> Other 2023 SOA course projects (SOAP and REST) are in [`soap/`](soap/) and [`rest/`](rest/). See [PROJECTS.md](PROJECTS.md).

A 2023 university lab from a service-oriented architecture course (`2023_SOA_L1_ClientToRemoteWS_NC`). It's a Java
web app that **consumes a public SOAP web service** and exposes it through a servlet and an
AJAX page.

- Remote service: `https://www.dataaccess.com/webservicesserver/numberconversion.wso?WSDL`
  (NumberToWords, NumberToDollars).
- `pom.xml` runs `jaxws-maven-plugin` (wsimport) to generate the client stubs into
  `src/main/java/com/soap/ws/client/`.
- `clientWS_NC.NumberConvertor` wraps the stubs. `servlet.NC_convertor_servlet` (`/NC_convertor_servlet`)
  takes `type=number|price&value=...`. `index.html` + `myJS.js` call it via AJAX.
- `testing.NC_test` is a console smoke test (`23` → "twenty three", `145.75` → dollars).

## Status
A working "calculator" client, nothing more. It only consumes a service. It doesn't publish one,
compose several, or handle failures.

Known rough edges: the service and port objects are re-created on every call; there's no input
validation (non-numeric input → `NumberFormatException` → HTTP 500); there's no timeout or error
handling when the remote service is down; `javax.*` / JAX-WS 2.3 needs Java 8–16-era Tomcat 9
(not Tomcat 10+, which uses `jakarta.*`).

## Ideas: what would make SOAP meaningful here
SOAP is good for formal contracts (WSDL), typed messages, and enterprise integration between
departments. A version that actually needs it could look like this:

**"Invoice / finance double-check" system with several departments as separate SOAP services:**
1. **Sales service** (publishes WSDL): `createInvoice(items)` returns invoice with total.
2. **Accounting service**: independently recomputes totals and tax, so two services must agree
   (finance double-check).
3. **Currency service**: converts amounts. Can wrap a public rate API.
4. **Number-to-words**: reuse the existing dataaccess client to print the amount in words on the
   invoice (like on a cheque). That's where this lab's code fits.
5. **Orchestrator** (the servlet or a BPEL-like class) calls them in sequence and flags mismatches.

What that teaches: publishing services (`@WebService`, `Endpoint.publish`), WSDL-first contracts,
SOAP faults for validation errors, WS-Security / signed messages for finance, scaling by
running departments as separate deployments, and comparing with REST for the same flow.

## To do
1. ~~Get it building again.~~ Done 2026-11: `./mvnw jetty:run`, no Eclipse or Tomcat. The remote
   WSDL did **not** respond (connection reset), so step 2's error handling matters.
2. Cache the `NumberConversionSoapType` port; validate input; return proper error messages.
3. Publish at least one own SOAP service (start with Accounting) and consume it from the servlet.
4. Add the second department and the double-check comparison.
5. Optional: migrate to Jakarta EE (`jakarta.xml.ws`) for Tomcat 10+.

## Run
You need a JDK (11+). No Maven install and no Eclipse: `mvnw` downloads Maven on first use.
```
./mvnw jetty:run                     # starts the app: http://localhost:8080/NumberConversion/
./mvnw package                       # builds target/*.war (for Tomcat 9)
./mvnw -Pwsimport generate-sources   # regenerate client stubs from the remote WSDL
```
On Windows cmd/PowerShell use `mvnw` instead of `./mvnw`.

As of 2026-11 the public dataaccess.com service resets connections, so conversions fail with
HTTP 500. That shows the "no error handling when the remote service is down" issue in practice.
