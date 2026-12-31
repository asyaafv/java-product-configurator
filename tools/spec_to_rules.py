"""Turn the written product spec (Markdown) into the JSON catalog the Java service reads.

    python tools/spec_to_rules.py            write the catalog
    python tools/spec_to_rules.py --check    fail if the catalog doesn't match the spec

Every mistake is reported with its line number, and nothing is written if there are any.
"""

import argparse
import difflib
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_SPEC = ROOT / "spec" / "marigold.md"
DEFAULT_OUTPUT = ROOT / "src" / "main" / "resources" / "catalog" / "marigold.json"

HEADERS = {
    "Product": ["ID", "Name", "Base price"],
    "Categories": ["ID", "One", "Many"],
    "Parts": ["ID", "Category", "One", "Many", "Price"],
}

# The sentences the spec may use for rules. Anything else is an error, never ignored.
LIMIT = re.compile(r"At most (\d+) (.+)")
MINIMUM = re.compile(r"At least (\d+) (.+?)(?:; add (.+))?")
REQUIRES = re.compile(r"(\d+) or more (.+?) needs? at least (\d+) (.+?)(?:; add (.+))?")
EXCLUDES = re.compile(r"(.+?) cannot be combined with (.+)")

PRICE = re.compile(r"\$(\d{1,3}(?:,\d{3})+|\d+)\.(\d{2})")


class SpecError(Exception):
    """One or more mistakes in the spec, as (line number, message) pairs."""

    def __init__(self, problems):
        self.problems = sorted(problems)
        super().__init__("\n".join(f"line {line}: {message}" for line, message in self.problems))


def compile_spec(text):
    """Return the catalog as a dict, or raise SpecError listing every mistake found."""
    problems = []
    tables, rule_lines = _read_sections(text, problems)

    products = _build_rows("Product", tables, problems, lambda row, line: {
        "id": row["ID"], "name": row["Name"], "basePriceCents": _price(row["Base price"], line, problems)})
    if len(products) != 1:
        problems.append((1, f"the Product table must have exactly one row, found {len(products)}"))

    categories = _build_rows("Categories", tables, problems, lambda row, line: {
        "id": row["ID"], "one": row["One"], "many": row["Many"]})

    category_ids = {category["id"] for category in categories}

    def build_part(row, line):
        if row["Category"] not in category_ids:
            problems.append((line, f"unknown category '{row['Category']}'" + _suggest(row["Category"], category_ids)))
        if row["ID"] in category_ids:
            problems.append((line, f"ID '{row['ID']}' is also a category"))
        return {"id": row["ID"], "category": row["Category"], "one": row["One"], "many": row["Many"],
                "priceCents": _price(row["Price"], line, problems)}

    parts = _build_rows("Parts", tables, problems, build_part)

    names = _index_names(categories + parts, problems)
    category_of = {part["id"]: part["category"] for part in parts}

    rules = []
    for line, sentence in rule_lines:
        rule = _parse_rule(sentence, line, names, category_of, problems)
        if rule:
            rules.append((line, rule))
    if not rule_lines:
        problems.append((1, "the Rules section is missing or empty"))
    _find_contradictions(rules, category_of, problems)

    if problems:
        raise SpecError(problems)
    return {"product": products[0], "categories": categories, "parts": parts,
            "rules": [rule for _, rule in rules]}


def _read_sections(text, problems):
    """Split the spec into table rows and rule sentences, keeping line numbers."""
    tables = {name: [] for name in HEADERS}
    rule_lines = []
    section = None

    for number, raw in enumerate(text.splitlines(), start=1):
        line = raw.strip()
        if line.startswith("## "):
            section = line[3:].strip()
            if section not in HEADERS and section != "Rules":
                problems.append((number, f"unknown section '{section}'" + _suggest(section, [*HEADERS, "Rules"])))
        elif not line or line.startswith(">") or section is None:
            continue
        elif section == "Rules":
            match = re.fullmatch(r"\d+\.\s+(.+)", line)
            if match:
                rule_lines.append((number, match.group(1)))
            else:
                problems.append((number, "expected a numbered rule, such as '1. At most 2 processors.'"))
        elif section in HEADERS:
            if line.startswith("|") and line.endswith("|"):
                tables[section].append((number, [cell.strip() for cell in line[1:-1].split("|")]))
            else:
                problems.append((number, f"expected a row of the {section} table"))
    return tables, rule_lines


def _build_rows(section, tables, problems, build):
    """Check a table's header and cells, then build one item per row."""
    rows = tables[section]
    expected = HEADERS[section]
    if not rows:
        problems.append((1, f"the {section} table is missing"))
        return []
    header_line, header = rows[0]
    if header != expected:
        problems.append((header_line, f"the {section} table needs the columns: {', '.join(expected)}"))
        return []

    items = []
    seen = set()
    for line, cells in rows[1:]:
        if all(re.fullmatch(r":?-+:?", cell) for cell in cells):
            continue
        if len(cells) != len(expected) or not all(cells):
            problems.append((line, f"expected {len(expected)} filled-in cells: {', '.join(expected)}"))
            continue
        row = dict(zip(expected, cells))
        if row["ID"] in seen:
            problems.append((line, f"ID '{row['ID']}' is used twice"))
        seen.add(row["ID"])
        items.append(build(row, line))
    return items


def _price(text, line, problems):
    """'$1,450.00' becomes 145000. Whole cents, because decimals like 0.1 aren't exact in binary."""
    match = PRICE.fullmatch(text)
    if not match:
        problems.append((line, f"'{text}' is not a price like $1,450.00"))
        return 0
    return int(match.group(1).replace(",", "")) * 100 + int(match.group(2))


def _index_names(items, problems):
    """Map every name a rule may use ('processor', 'processors', 'CPU-16') to an ID."""
    names = {}
    for item in items:
        for name in {item["id"].lower(), item["one"].lower(), item["many"].lower()}:
            if names.setdefault(name, item["id"]) != item["id"]:
                problems.append((1, f"the name '{name}' means both {names[name]} and {item['id']}"))
    return names


def _parse_rule(sentence, line, names, category_of, problems):
    """Turn one sentence into one rule, or record why it can't be."""
    if not sentence.endswith("."):
        problems.append((line, "a rule must end with a full stop"))
        return None
    sentence = sentence[:-1]
    before = len(problems)

    def target(name):
        found = names.get(name.lower())
        if found is None:
            problems.append((line, f"unknown part or category '{name}'" + _suggest(name.lower(), names)))
        return found

    def part_to_add(name, needed):
        if name is None:
            return None
        added = target(name)
        if added and added not in category_of:
            problems.append((line, f"can't add '{name}', because it is a category. Name one part"))
        elif added and needed and added != needed and category_of[added] != needed:
            problems.append((line, f"adding '{name}' would not help, because the rule needs something else"))
        return added

    def positive(number):
        if int(number) < 1:
            problems.append((line, "a count must be at least 1"))
        return int(number)

    if match := LIMIT.fullmatch(sentence):
        rule = {"kind": "limit", "target": target(match[2]), "max": int(match[1])}
    elif match := MINIMUM.fullmatch(sentence):
        needed = target(match[2])
        rule = {"kind": "minimum", "target": needed, "min": positive(match[1]),
                "add": part_to_add(match[3], needed)}
    elif match := REQUIRES.fullmatch(sentence):
        needed = target(match[4])
        rule = {"kind": "requires", "ifTarget": target(match[2]), "ifCount": positive(match[1]),
                "needsTarget": needed, "needsCount": positive(match[3]),
                "add": part_to_add(match[5], needed)}
    elif match := EXCLUDES.fullmatch(sentence):
        rule = {"kind": "excludes", "first": target(match[1]), "second": target(match[2])}
        first, second = rule["first"], rule["second"]
        if first and second and (first == second or category_of.get(first) == second
                                 or category_of.get(second) == first):
            problems.append((line, "a part cannot exclude itself or its own category"))
    else:
        problems.append((line, f"not a rule this tool understands: '{sentence}.'"))
        return None
    return rule if len(problems) == before else None


def _find_contradictions(rules, category_of, problems):
    """Catch a rule that needs more than a limit allows, such as 'at least 3' with 'at most 2'.

    This compares one rule with one limit. It can't see that several rules are impossible together.
    """
    limits = {}
    for line, rule in rules:
        if rule["kind"] == "limit":
            if rule["target"] in limits:
                problems.append((line, f"'{rule['target']}' already has a limit on line {limits[rule['target']][0]}"))
            else:
                limits[rule["target"]] = (line, rule["max"])
    for line, rule in rules:
        if rule["kind"] == "minimum":
            target, count = rule["target"], rule["min"]
        elif rule["kind"] == "requires":
            target, count = rule["needsTarget"], rule["needsCount"]
        else:
            continue
        # A part also counts toward the limit on its category.
        for limited in (target, category_of.get(target)):
            if limited in limits and count > limits[limited][1]:
                limit_line, limit = limits[limited]
                problems.append(
                    (line, f"needs {count} of '{target}', but line {limit_line} allows at most {limit}"))


def _suggest(name, known):
    close = difflib.get_close_matches(name, list(known), n=1)
    return f". Did you mean '{close[0]}'?" if close else ""


def main(argv=None):
    parser = argparse.ArgumentParser(description="Turn the written product spec into the JSON catalog.")
    parser.add_argument("spec", nargs="?", type=Path, default=DEFAULT_SPEC)
    parser.add_argument("-o", "--output", type=Path, default=DEFAULT_OUTPUT)
    parser.add_argument("--check", action="store_true", help="compare with the catalog file instead of writing it")
    args = parser.parse_args(argv)

    try:
        catalog = compile_spec(args.spec.read_text(encoding="utf-8"))
    except OSError as error:
        print(f"Can't read the spec: {error}", file=sys.stderr)
        return 2
    except SpecError as error:
        print(f"{args.spec.name} has mistakes, so nothing was written:", file=sys.stderr)
        print(error, file=sys.stderr)
        return 1

    summary = f"{len(catalog['parts'])} parts and {len(catalog['rules'])} rules"
    if args.check:
        current = json.loads(args.output.read_text(encoding="utf-8")) if args.output.exists() else None
        if current != catalog:
            print(f"{args.output.name} does not match {args.spec.name}. Run: python tools/spec_to_rules.py",
                  file=sys.stderr)
            return 1
        print(f"{args.output.name} matches the spec: {summary}.")
        return 0

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(catalog, indent=2) + "\n", encoding="utf-8", newline="\n")
    print(f"Wrote {args.output.name}: {summary}.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
