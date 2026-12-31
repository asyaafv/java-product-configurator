# Product configurator: plan

Status: approved and built on 2026-12-30, except that the GitHub workflow hasn't run yet because there is no repository. See README.md for how it works and RESULTS.md for measurements.

## The problem

A server is sold as a set of parts: processors, memory, storage, adapters, power supplies. Not every set works. Two processors may need two power supplies. A chassis only has so many slots. If a bad order gets through, sales has promised something manufacturing can't build.

This backend takes a customer's choices and:

1. checks them against compatibility rules
2. says in plain words why a choice is invalid
3. adds parts that are required
4. prices the result
5. returns a parts list manufacturing could build from

The rules live in data files, made from a written spec. Changing a limit from 2 to 4 means editing the spec, not the Java code.

The server line is called **Marigold**. It is fictional, and all parts, limits and prices are made up.

## Out of scope

- A website or any screen. This is a backend.
- Logins, payments, taxes, discounts, stock levels.
- Finding the best or cheapest configuration. It checks and completes what was picked.
- Real vendor data.

## Milestones

Each one ends in something that runs.

### 1. Two rules that explain themselves

One server, the Marigold R200. Two rules:

- **Limit:** at most 2 processors.
- **Requires:** 2 processors need at least 2 power supplies.

Plain Java and tests. No files, database or web server.

**Done when:** the tests pass, and a bad configuration gives back a sentence such as "The R200 holds at most 2 processors, but you picked 3."

### 2. Rules from a file

- Products and rules load from JSON files.
- More kinds of rule, such as "these two parts can't go together".
- Required parts are added automatically, with the reason for each.
- A total price and a parts list.

**Done when:** one command reads a configuration file and prints the verdict, reasons, price and parts list. Changing a limit in the data changes the answer with no Java change.

### 3. From spec to rules, in Python

A small Python tool reads the written spec (`spec/marigold.md`) and produces the JSON rule file. It rejects mistakes, such as a rule that names a part that doesn't exist, and gives the line number.

**Done when:** the tool rebuilds the rule file from the spec, the Java tests pass on it, and a broken spec gives a clear error.

### 4. REST API and PostgreSQL

Spring Boot endpoints to check a configuration, save it and read it back. PostgreSQL holds the catalog and saved configurations.

**Done when:** a request to the running service returns the verdict and parts list, and a saved configuration is still there after a restart.

### 5. Automation and measurements

- GitHub Actions runs the Java and Python tests, and fails if the rule file doesn't match the spec.
- `RESULTS.md` records how long a check takes, with the command, machine and date.
- A README covering how to run it, what it doesn't do, and who built it.

**Done when:** the workflow passes on GitHub and every number in the README is in `RESULTS.md`.

If time runs out, stop after any finished milestone. Milestones 1 and 2 are already a complete small project.

## Who built it

Asya built the whole project: the code, tests and documentation.

The parts most worth understanding:

- `RuleEngine.java`: is a rule broken, what is the explanation, and which parts must be added. Adding a part can set off another rule, so it repeats until nothing changes.
- `_parse_rule` in `tools/spec_to_rules.py`: turns one sentence of the spec into one rule.

## Tools

| Tool | Choice | Status on 2026-12-30 |
|---|---|---|
| Java | 25, the current long-term-support version | Already here: IntelliJ downloaded 25.0.1. Not on the PATH |
| Build | Maven | 3.10.3, downloaded by the Maven wrapper (`mvnw`) in this folder |
| Editor | IntelliJ IDEA 2025.2.5 | Already here |
| Tests | JUnit 6 | Downloaded by Maven |
| Python | 3.14 | Already here |
| Web | Spring Boot 4.2 | Downloaded by Maven |
| Database | PostgreSQL in Docker | Docker is in Ubuntu (WSL2). Container `configurator-db`, port 55433 |

This folder is synced by OneDrive, so Maven's build output goes to `builds` in the home folder.
