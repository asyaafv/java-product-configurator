# Marigold product configurator

A Java backend that answers one question: can this server actually be built?

A customer picks parts. The service checks them against compatibility rules, explains every problem in plain words, adds parts that are required, and returns a price and a parts list manufacturing could build from.

The Marigold server line is fictional. All parts, limits and prices are made up.

## Example

These are shortened. The full output of the first one also lists every part with its price.

Picked: two processors, eight memory modules, four 8 TB drives and a network adapter.

```
R200: VALID

Added for you
  - 1 x 800 W power supply: The R200 needs at least 1 power supply.
  - 1 x 800 W power supply: With 2 or more processors, the R200 needs at least 2 power supplies.
  - 1 x storage controller: With 1 or more 8 TB drives, the R200 needs at least 1 storage controller.
  - 1 x high-airflow fan kit: With 1 or more storage controllers, the R200 needs at least 1 high-airflow fan kit.

Total: $10,955.00
```

Picked: three processors, and two sizes of memory.

```
R200: NOT VALID

Problems
  - The R200 holds at most 2 processors, but you picked 3.
  - The R200 can't combine 32 GB memory modules with 64 GB memory modules.
```

## How it works

```
spec/marigold.md  ->  tools/spec_to_rules.py  ->  marigold.json  ->  PostgreSQL  ->  rule engine  ->  answer
 written rules            checks and converts        rule data        at startup
```

- **The spec is the source.** Rules are written as sentences, such as `At most 2 processors.` A Python tool turns them into data. It reports every mistake with its line number and never skips a sentence it doesn't understand.
- **Rules are data.** Changing a limit means editing the spec, rebuilding the data file, then rebuilding and restarting the service. The Java code doesn't change.
- **There are four kinds of rule:** at most, at least, "if you have this you need that", and "these can't go together".
- **Adding parts repeats until nothing changes,** because an added part can need something itself. It always finishes: parts are only added, never removed, so once a rule has what it needs, it keeps it.
- **An answer that isn't valid has no price and no parts list.**
- **Saved configurations keep their own prices,** so a later price change doesn't alter an old quote.

The rule engine is in [RuleEngine.java](src/main/java/configurator/RuleEngine.java).

## Run it

You need Java 25, and Python 3 for the spec tool. The Maven wrapper downloads Maven itself. These commands are for PowerShell; on Linux or macOS use `./mvnw`.

If Java isn't on your PATH, point `JAVA_HOME` at it first. For a JDK that IntelliJ downloaded:

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\openjdk-25.0.1"
```

**Tests that need no database:**

```powershell
.\mvnw.cmd test
```

**Python tests, and a check that the rule data matches the spec:**

```powershell
python -m unittest discover tools
```

```powershell
python tools/spec_to_rules.py --check
```

**Check one file, with no server or database.** Build first. Build output goes to `builds` in your home folder, outside this one:

```powershell
.\mvnw.cmd package
```

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar "$env:USERPROFILE\builds\java-product-configurator\product-configurator-0.1.0.jar" check examples/valid.json
```

**The web service** needs PostgreSQL. Create the container once:

```
docker create --name configurator-db -p 127.0.0.1:55433:5432 -e POSTGRES_USER=configurator -e POSTGRES_PASSWORD=configurator -e POSTGRES_DB=configurator -v configurator-data:/var/lib/postgresql postgres:18-alpine
```

Then start it and leave that window open. If Docker lives in WSL, put `wsl -d Ubuntu-24.04 --` in front. The open window also stops WSL from shutting down and taking the database with it.

```
docker start -a configurator-db
```

In another window, start the service:

```powershell
.\mvnw.cmd spring-boot:run
```

All tests, including the ones that use the database:

```powershell
.\mvnw.cmd verify
```

## API

| Request | What it does |
|---|---|
| `GET /api/products/R200` | Parts, prices and rules |
| `POST /api/configurations/check` | Checks without saving. Always 200 with `valid` true or false, unless the request makes no sense (400) |
| `POST /api/configurations` | Saves a valid configuration (201). Returns 422 with the reasons if it isn't valid |
| `GET /api/configurations/{id}` | Reads a saved one back |

```json
{ "product": "R200", "parts": { "CPU-16": 2, "MEM-64": 8, "SSD-8": 4, "NET-10": 1 } }
```

Prices are whole cents, because decimals such as 0.1 can't be stored exactly in binary.

## What it doesn't do

- It has no login, so it only accepts requests from the same computer unless you change `SERVER_ADDRESS`.
- It doesn't look for alternatives. If an added part breaks another rule, it says so and stops there.
- The order of rules in the spec matters when parts are added. Specific needs go before general ones.
- The spec tool catches a requirement that is higher than a limit, but not every set of rules that is impossible together.
- It handles one product. It has never had real users or real product data.

Measurements are in [RESULTS.md](RESULTS.md).

## Credit

Built by Asya ([asyaafv](https://github.com/asyaafv)).
