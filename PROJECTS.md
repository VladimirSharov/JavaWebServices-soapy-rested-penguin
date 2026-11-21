# Project index

2023 coursework from a service-oriented architecture course (TIES4560 / `2023_SOA_*`), collected
in one repo. These are plain Java Maven projects. Duplicates and nested copies left over from
2023 GitHub push problems were removed. Originals are in git history (commit `54489ce`).

**Build and run without Eclipse.** You only need a JDK. `./mvnw` (or `mvnw` on Windows) downloads
Maven into your user folder on first use. GitHub Actions builds every project on each push
(`.github/workflows/build.yml`).

| Project | Run | Then open |
|---|---|---|
| root (NumberConversion) | `./mvnw jetty:run` | http://localhost:8080/NumberConversion/ |
| SimpleSOAP_arithmetic | `./mvnw -f soap/SimpleSOAP_arithmetic/pom.xml compile exec:exec` | http://localhost:8080/MySimpleWS/addService?wsdl |
| LibraryManagment_Jetty | `./mvnw -f soap/LibraryManagment_Jetty/pom.xml compile exec:exec` | http://localhost:1234/searchPublication?searchString=... |
| WeatherAPI_Exercise | `./mvnw -f rest/WeatherAPI_Exercise/pom.xml jetty:run` | http://localhost:8080/Weather/ |
| DropBox_MyDBoxClient | `./mvnw -f rest/DropBox_MyDBoxClient/pom.xml jetty:run` | http://localhost:8080/MyDBoxClient/ |

```
.                          SOAP Number Conversion client (L1): consumes a public SOAP service
soap/
  SimpleSOAP_arithmetic/   L2_01: publishes its own SOAP service
  LibraryManagment_Jetty/  L2: Jetty JSON endpoints in front of a SOAP library service
rest/
  WeatherAPI_Exercise/     Task 1: weatherapi.com REST client
  DropBox_MyDBoxClient/    Task 2: Dropbox OAuth + API client, see its README
```

## SOAP

### (root) SoapNumberConversion: consume a SOAP service
A wsimport client for dataaccess.com `NumberToWords` / `NumberToDollars`, with a servlet and an AJAX
page. JAX-WS 2.3, Tomcat 9. Details and to-do list are in [README.md](README.md).

### `soap/SimpleSOAP_arithmetic`: publish a SOAP service
`AddService` (the contract interface), `AddServiceImpl` (the server code), published by
`Exporter.main` with `Endpoint.publish`. `Client` calls it over the network. Jakarta XML WS 4.0,
Java 16+. No application server needed.
- **Key steps:** start the server (table above), open the WSDL, then run the client in a second
  terminal: `./mvnw -f soap/SimpleSOAP_arithmetic/pom.xml exec:exec "-Dexec.mainClass=ws.Client"` (keep the quotes in PowerShell)
- **Exercise (done 2026-11):** [EXERCISE.md](soap/SimpleSOAP_arithmetic/EXERCISE.md) adds `divide` with a
  SOAP fault on divide-by-zero, in three places: contract, server, client.
- **Nice to do:** consume it from the root project instead of the (now offline) public service.

### `soap/LibraryManagment_Jetty`: REST facade over SOAP
Embedded Jetty on port 1234 (`RunServlets.main`):
- `/searchPublication?searchString=` calls the SOAP `LibraryWSImplService.searchPublicationByTopic`
  and converts its XML to JSON (200, or 404 if nothing is found).
- `/getProfile` returns 501 and `/createProfile` returns 400/302. These are status-code
  examples, not real features.
- **Key steps:** the SOAP library service at
  `http://localhost:8080/LibService_temp/searchPublication?wsdl` has to be running for wsimport and at
  runtime. It isn't in this repo, which is the main gap. Then run `myServlets.RunServlets`.
- **Nice to do:** write the missing library SOAP service (it could live next to
  SimpleSOAP_arithmetic), and implement profiles with an in-memory map.

## REST / HTTP API clients

### `rest/WeatherAPI_Exercise`: call a REST API
`WeatherServlet` calls `api.weatherapi.com/v1/current.json` and answers "cold" (< 0 °C), "hot"
(> 30 °C) or "fine". Java 18, org.json, Tomcat 9. The API key is typed into the page by the user,
so no credentials are in the code.
- **Key steps:** get a free key at weatherapi.com, run it (table above), open the page, enter the key and
  a place (for example `Helsinki` or `60.17,24.94`).
- **Fixed 2026-11:** the page sent `q` but the servlet read `coordinates`, so the place silently
  arrived as `null`. This is the REST weakness in a nutshell: there is no contract to catch a renamed
  parameter. Still open: any non-200 response throws, which becomes an HTTP 500.
- **Nice to do:** URL-encode the place, return JSON with the temperature, and show a forecast.

### `rest/DropBox_MyDBoxClient`: OAuth 2 with Dropbox
Browser login → token → account info, upload, and listing file requests. Unfinished parts were
completed in 2026-11. Setup, credential handling, key edits and nice-to-do list:
[rest/DropBox_MyDBoxClient/README.md](rest/DropBox_MyDBoxClient/README.md).

## Common notes

- **Servlet namespaces differ:** SimpleSOAP uses `jakarta.*`, everything else uses `javax.*`
  (Tomcat 9).
- **Credentials:** none are in this repo. The old Dropbox GitHub repo still contains a real app
  secret, so rotate it and delete or archive that repo.
- **No Eclipse metadata.** These are plain Maven projects. Open the folder in VS Code (Extension
  Pack for Java) or IntelliJ.
- **Dependencies updated 2026-11** so they resolve on current Maven (old `jaxws-rt 2.3.1` pulled
  from blocked http repositories). Known-vulnerable versions were bumped: Jetty 9.4.3 → 9.4.56,
  org.json → 20231013, Gson → 2.11.0. `wsimport` is now an opt-in profile (`-Pwsimport`), so a
  normal build doesn't depend on a remote WSDL being online.
