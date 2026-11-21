# Project index

All projects are 2023 coursework from a service-oriented architecture course (TIES4560 / `2023_SOA_*`).
They are Java Maven/Eclipse web projects. The SOAP Number Conversion client at the repo root
(see [README.md](README.md)) is the L1 lab. The others were imported from GitHub `-master` zips
and sorted by the kind of web service they use.

```
.                      SOAP Number Conversion client (L1): consumes a public SOAP service
soap/
  SimpleSOAP_arithmetic/    L2_01: publishes its own SOAP service
  LibraryManagment_Jetty/   L2: Jetty JSON endpoints in front of a SOAP library service
rest/
  WeatherAPI_Exercise/      Task 1: weatherapi.com REST client
  DropBox/
    1_DropBoxAPI_exercise/  Task 2-2: OAuth stub, first attempt
    2_DropBoxAPI_vaww2/     Dropbox mediator (OAuth, account, upload) + Azure deploy
    3_DropBox_vaaw3/        Final Dropbox mediator (+ list file requests)
```

## SOAP

| Project | Date | What it does | Stack |
|---|---|---|---|
| (root) SoapNumberConversion | 2023 | wsimport client for dataaccess.com `NumberToWords` / `NumberToDollars`, servlet + AJAX page | JAX-WS 2.3, `javax.*`, Tomcat 9 |
| `soap/SimpleSOAP_arithmetic` | 2023-09 | `@WebService AddServiceImpl.add(a,b)`, published with `Endpoint.publish("http://localhost:8080/MySimpleWS/addService")` from `Exporter.main`. Minimal "publish a service" example. | Jakarta XML WS 4.0, Java 16, no server needed |
| `soap/LibraryManagment_Jetty` | 2023-09 | Embedded Jetty on port 1234 (`RunServlets.main`) with `/searchPublication`, `/getProfile`, `/createProfile`. `searchPublication` calls a SOAP `LibraryWSImplService.searchPublicationByTopic` (stubs in `com.soap.ws.client_jp`) and converts its XML to JSON. The other two return 501 / redirect / 400 stubs. | Jetty 9.4, JAX-WS 2.3, org.json, Gson, Java 16 |

**LibraryManagment_Jetty** is a hybrid: it consumes SOAP and exposes REST-style JSON. It's filed
under SOAP because its main job is wrapping the SOAP service. It needs the library SOAP service
running at `http://localhost:8080/LibService_temp/searchPublication?wsdl`. That service isn't in
this repo.

## REST / HTTP API clients

| Project | Date | What it does | Stack |
|---|---|---|---|
| `rest/WeatherAPI_Exercise` | 2023-09 | `WeatherServlet` calls `api.weatherapi.com/v1/current.json` and answers "cold" (< 0 °C), "hot" (> 30 °C) or "fine". AJAX form in `index.html`. | Servlet (`javax`), org.json, Java 18 |
| `rest/DropBox/1_DropBoxAPI_exercise` | 2023-09 | Early stub (`TIES4560-task-2-2`). Builds the Dropbox OAuth authorize URL but never returns it to the client. | Servlet (`jakarta`), Gson, Java 19 |
| `rest/DropBox/2_DropBoxAPI_vaww2` | 2023-10 | `MyDBoxClient`: `DBoxClientMediator` servlet, dispatched by `reqType`: OAuth authorize URL, token exchange, `users/get_account`, `files/upload`. GitHub Actions workflow deploys the WAR to Azure Web App. Credentials are placeholders (`...`). | Servlet (`javax`), plain `HttpURLConnection`, AJAX UI |
| `rest/DropBox/3_DropBox_vaaw3` | 2023-10 (finished 2026-11) | Latest version of the same mediator. Adds `file_requests/list_v2` ("Get List" button, `doQuery4`). The unfinished parts were completed later; see [its README](rest/DropBox/3_DropBox_vaaw3/README.md). | Same as above |

The three Dropbox folders are successive versions of one assignment. Version 3 is the most complete.

## Known issues found while sorting

- The original `3_DropBox_vaaw3` zip had a real Dropbox app key and secret hardcoded. They were
  removed before the first commit here, and the code now reads `DROPBOX_APP_KEY` /
  `DROPBOX_APP_SECRET` from the environment. The old secret is still in the original GitHub repo,
  so rotate it in the Dropbox App Console.
- `WeatherAPI_Exercise`: `index.html` sends parameter `q`, but the servlet reads `coordinates`,
  so the request goes out with `q=null`. Also, a non-200 response throws `RuntimeException`, which
  becomes an HTTP 500.
- `1_DropBoxAPI_exercise`: the servlet does nothing visible. The URL is built but not written to
  the response.
- Mixed servlet namespaces: `jakarta.*` (DropBox exercise 1, SimpleSOAP) vs `javax.*` (all
  others). They need Tomcat 10+ and Tomcat 9 respectively.
- The zips included Eclipse metadata and compiled output (`target/`, `build/`, `.class`). They are
  kept as extracted. The root `.gitignore` already ignores `target/` and `*.class`, but not `build/`.
