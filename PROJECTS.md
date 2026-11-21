# Project index

2023 coursework from a service-oriented architecture course (TIES4560 / `2023_SOA_*`), collected
in one repo. These are Java Maven/Eclipse projects. Duplicates and nested copies left over from
2023 GitHub push problems were removed. Originals are in git history (commit `54489ce`).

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
`@WebService AddServiceImpl.add(a, b)`, published by `Exporter.main` with `Endpoint.publish`.
Jakarta XML WS 4.0, Java 16+. No server needed.
- **Key steps:** run `ws.Exporter`, then open `http://localhost:8080/MySimpleWS/addService?wsdl`.
  Test with SoapUI or a wsimport client.
- **Nice to do:** add more operations (subtract, divide with a SOAP fault on divide-by-zero), then
  consume it from the root project instead of the public service.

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
- **Key steps:** get a free key at weatherapi.com, deploy the WAR, open the page, enter the key and
  a place (for example `Helsinki` or `60.17,24.94`).
- **Known bug:** the page sends `q`, but the servlet reads `coordinates`, so the place never
  arrives. Fix: `request.getParameter("q")`. Also, any non-200 response throws, which becomes an HTTP 500.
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
- **Eclipse metadata** (`.classpath`, `.project`, `.settings/`) is kept so the projects import as-is.
