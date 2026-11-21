# Exercise: add a `divide` operation to the SOAP service

**Status: done (2026-11).** The solution is in `src/ws/`. Reset it with `git checkout 107da72 -- soap/SimpleSOAP_arithmetic/src` to try again from scratch.

Goal: add a new operation to a SOAP web service and call it, and see the three places every
SOAP change touches:

```
1. CONTRACT   AddService.java      "this operation exists, takes two ints, returns an int"
2. SERVER     AddServiceImpl.java  the actual function: what it computes
3. CLIENT     Client.java          calls it over the network like a normal method
```

All three files are in `src/ws/`. Each has a comment `// EXERCISE step N` where your code goes.
Replace that comment line with your code.

You don't need to read XML. The SOAP library converts Java ↔ XML for you: the client's
`int` values become XML, travel over HTTP, and arrive in your server method as `int` again.

---

## Step 1: Contract (`AddService.java`)

Declare that the operation exists. Look at the `add` line right above the marker and write the
same kind of line for `divide`:

- name: `divide`
- takes two `int` parameters, `a` and `b`
- returns an `int`
- ends with `;`. There is no body here: an interface only *declares* methods.

## Step 2: Server function (`AddServiceImpl.java`)

Write the method that does the work. Copy the shape of `add` above it:

```
@Override                          ← "this implements a method from the interface"
public int divide(int a, int b) {  ← same signature as in step 1
    ...                            ← your code
}
```

Inside the body:
1. **Check for zero first.** If `b` is `0`, stop with an error:
   `throw new IllegalArgumentException("Cannot divide by zero");`
   The SOAP library turns this into a SOAP Fault, the standard error message of SOAP.
2. Otherwise `return a / b;`

In Java, `if (b == 0) { ... }` checks a condition (`==` compares; a single `=` assigns).
`int / int` gives a whole number: `7 / 2` is `3`.

## Step 3: Call it (`Client.java`)

`service` is the proxy object. Calling a method on it sends a SOAP message to the server. Look at
how `add` is called and printed, then do the same:

```
System.out.println("divide(84, 2) = " + service.divide(84, 2));
```

## Step 4: Make it fail on purpose (`Client.java`)

Call `divide(1, 0)` inside a `try` block, and `catch` the error the server sends back:

```
try {
    service.divide(1, 0);
} catch (SOAPFaultException e) {
    System.out.println("divide(1, 0) -> SOAP fault: " + e.getMessage());
}
```

`try { } catch (Type e) { }` means: run this, and if an error of that type happens, run the
`catch` part instead of crashing.

---

## Run it

Use two terminals, both in the repo root (`k:\VSProjects\SoapNumberConversion`).

**Terminal 1, start the server** (keep it running):
```
./mvnw -f soap/SimpleSOAP_arithmetic/pom.xml compile exec:exec
```
Wait for `Service running. Contract (WSDL): ...`

**Check the contract:** open http://localhost:8080/MySimpleWS/addService?wsdl in a browser and
search for `divide`. You never wrote this XML. It was generated from your step 1 line. This is
the WSDL, the contract that any client in any language can read.

**Terminal 2, run the client:**
```
./mvnw -f soap/SimpleSOAP_arithmetic/pom.xml exec:exec "-Dexec.mainClass=ws.Client"
```
Keep the quotes. Without them PowerShell splits the argument at the dot, and Maven reports
`Unknown lifecycle phase ".mainClass=ws.Client"`.

Expected output:
```
add(2, 40) = 42
divide(84, 2) = 42
divide(1, 0) -> SOAP fault: Client received SOAP Fault from server: Cannot divide by zero ...
```

Stop the server by pressing **Enter** in terminal 1. (Ctrl+C can stop Maven but leave the server's
Java process running on port 8080.) **After any code change, restart the server**, because it runs
the code as compiled at start.

In PowerShell or cmd, write `mvnw` instead of `./mvnw`.

### If something goes wrong

| You see | Meaning |
|---|---|
| `COMPILATION ERROR` with a file and line number | a typo there: a missing `;`, `{` or `}`, or a different name than in step 1 |
| `AddServiceImpl is not abstract and does not override abstract method divide` | step 1 is done but step 2 is missing (or has a different signature). That is the contract being enforced. |
| `cannot find symbol ... divide` in Client | step 3 calls `divide`, but step 1 doesn't declare it |
| `Connection refused` | the server (terminal 1) isn't running |
| `Address already in use`, or just `Process exited with an error: 1` when starting the server | an old server still holds port 8080. Find it with `netstat -ano \| findstr :8080` (last column is the process id), then `Stop-Process -Id <id>` |
| client prints old results | the server wasn't restarted after the change |

---

## What you just saw (for the comparison write-up)

- **The contract is enforced by the compiler.** If you forget step 2, Java refuses to build
  (try it). A REST/JSON API has no such check: the Weather project read parameter
  `coordinates` while the page sent `q`, and it silently got `null` for years.
- **Errors have a standard shape.** A SOAP Fault is defined by the SOAP standard
  (`<faultcode>`, `<faultstring>`). REST has only HTTP status codes plus whatever JSON each API
  invents.
- **The cost:** every change goes through contract → server → client. With wsimport-generated
  clients (the root NumberConversion project), each client must also regenerate its code.
  REST can add a field without anyone regenerating anything.
- To see the raw XML that travels over the network (Git Bash, server running):
  ```
  curl -H "Content-Type: text/xml" --data '<S:Envelope xmlns:S="http://schemas.xmlsoap.org/soap/envelope/"><S:Body><ns:divide xmlns:ns="http://ws/"><arg0>84</arg0><arg1>2</arg1></ns:divide></S:Body></S:Envelope>' http://localhost:8080/MySimpleWS/addService
  ```
  Compare it with the same call in REST style, which would be `GET /divide?a=84&b=2` → `42`.

---

<details>
<summary><b>Solution</b> (try first, open only if stuck)</summary>

`AddService.java`, step 1:
```java
	int divide(int a, int b);
```

`AddServiceImpl.java`, step 2:
```java
	@Override
	public int divide(int a, int b) {
		if (b == 0) {
			throw new IllegalArgumentException("Cannot divide by zero");
		}
		return a / b;
	}
```

`Client.java`, steps 3 and 4:
```java
		System.out.println("divide(84, 2) = " + service.divide(84, 2));

		try {
			service.divide(1, 0);
		} catch (SOAPFaultException e) {
			System.out.println("divide(1, 0) -> SOAP fault: " + e.getMessage());
		}
```
</details>
