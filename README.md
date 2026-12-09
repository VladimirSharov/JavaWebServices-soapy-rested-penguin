# Java Web Services (and a soapy, rested penguin)

Five small Java apps that talk to other programs over the web, in two different styles:
**SOAP** and **REST**.

No soap bubbles here: SOAP and REST are two ways for one program to ask another program to do
something, for example "upload this file" or "what's the weather in Helsinki?".

| | SOAP | REST |
|---|---|---|
| **Idea** | A strict contract says exactly what you can ask for | Ordinary web addresses, like the ones a browser opens |
| **Messages** | XML | Usually JSON |
| **If you misspell a name** | The Java code doesn't compile | It often runs, and quietly does the wrong thing |

The last row happened for real: the weather page sent the place as `q`, the server read
`coordinates`, and nobody noticed that the place was always empty.

## The five apps

| App | Style | What it does | Works today? |
|---|---|---|---|
| [**Tether**](rest/DropBox_MyDBoxClient/) | REST | Connects to your Dropbox, uploads pictures and shows them in a gallery | Yes, with your own Dropbox app |
| [**Weather**](rest/WeatherAPI_Exercise/) | REST | Says whether a place is cold, fine or hot | Yes, with a free [weatherapi.com](https://www.weatherapi.com/) key |
| [**Arithmetic**](soap/SimpleSOAP_arithmetic/) | SOAP | A tiny calculator service, and a client that calls it | Yes, nothing else needed |
| [**Number conversion**](NUMBER_CONVERSION.md) | SOAP | Turns `23` into "twenty three" | Starts, but the public service it calls is down |
| [**Library search**](soap/LibraryManagment_Jetty/) | Both | Puts a REST front on a SOAP library service | Builds, but that library service is missing |

**Tether is the main one.** It shows a full login with Dropbox (OAuth 2), and how to keep passwords
and tokens away from the web page. See [how it works, in four pictures](rest/DropBox_MyDBoxClient/ARCHITECTURE.md).

## Try it

You need [JDK 17 or newer](https://learn.microsoft.com/java/openjdk/download). You don't need to
install Maven: `mvnw` downloads it the first time.

The quickest one is **Arithmetic**. In PowerShell, from the project folder, start the server:

```powershell
.\mvnw -f soap/SimpleSOAP_arithmetic/pom.xml compile exec:exec
```

Then call it from a second terminal:

```powershell
.\mvnw -f soap/SimpleSOAP_arithmetic/pom.xml exec:exec "-Dexec.mainClass=ws.Client"
```

You should see `add(2, 40) = 42`, then two divisions. The last one divides by zero on purpose, to show
how SOAP reports an error. Press Enter in the first terminal to stop the server.

On Mac and Linux, write `./mvnw` instead of `.\mvnw`. Commands for the other apps are in
[PROJECTS.md](PROJECTS.md). Run one app at a time, because most of them use port 8080.

## Where things are

```
src/                         Number conversion
soap/SimpleSOAP_arithmetic/  Arithmetic
soap/LibraryManagment_Jetty/ Library search
rest/WeatherAPI_Exercise/    Weather
rest/DropBox_MyDBoxClient/   Tether
```

## Story

These started as university exercises in 2023, spread over several repositories. In 2026 they were
collected here, repaired, and given a build that works without Eclipse. GitHub Actions builds all
five apps on every push.
