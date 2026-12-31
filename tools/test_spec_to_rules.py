"""Run with: python -m unittest discover tools"""

import contextlib
import io
import tempfile
import unittest
from pathlib import Path

import spec_to_rules
from spec_to_rules import SpecError, compile_spec

SPEC = """# Test server

## Product

| ID | Name | Base price |
|---|---|---|
| T1 | Test One | $1,000.50 |

## Categories

| ID | One | Many |
|---|---|---|
| processors | processor | processors |
| power | power supply | power supplies |

## Parts

| ID | Category | One | Many | Price |
|---|---|---|---|---|
| CPU | processors | fast processor | fast processors | $200.00 |
| PSU | power | small power supply | small power supplies | $50.00 |

## Rules

{rules}
"""
FIRST_RULE_LINE = SPEC.splitlines().index("{rules}") + 1


def compile_rules(*sentences):
    numbered = "\n".join(f"{i}. {sentence}" for i, sentence in enumerate(sentences, start=1))
    return compile_spec(SPEC.format(rules=numbered))["rules"]


class ValidSpecs(unittest.TestCase):

    def test_limit(self):
        self.assertEqual(compile_rules("At most 2 processors."),
                         [{"kind": "limit", "target": "processors", "max": 2}])

    def test_minimum_with_and_without_a_part_to_add(self):
        self.assertEqual(compile_rules("At least 1 processor.", "At least 1 power supply; add small power supply."), [
            {"kind": "minimum", "target": "processors", "min": 1, "add": None},
            {"kind": "minimum", "target": "power", "min": 1, "add": "PSU"}])

    def test_requires(self):
        self.assertEqual(
            compile_rules("2 or more processors need at least 2 power supplies; add small power supply."),
            [{"kind": "requires", "ifTarget": "processors", "ifCount": 2,
              "needsTarget": "power", "needsCount": 2, "add": "PSU"}])

    def test_excludes(self):
        self.assertEqual(compile_rules("Fast processors cannot be combined with small power supplies."),
                         [{"kind": "excludes", "first": "CPU", "second": "PSU"}])

    def test_prices_are_whole_cents(self):
        catalog = compile_spec(SPEC.format(rules="1. At most 2 processors."))
        self.assertEqual(catalog["product"]["basePriceCents"], 100050)
        self.assertEqual(catalog["parts"][0]["priceCents"], 20000)


class Mistakes(unittest.TestCase):

    def assert_mistake(self, sentences, expected, line=FIRST_RULE_LINE):
        with self.assertRaises(SpecError) as caught:
            compile_rules(*sentences)
        self.assertEqual([number for number, _ in caught.exception.problems], [line])
        self.assertIn(expected, str(caught.exception))

    def test_unknown_part_gets_a_suggestion(self):
        self.assert_mistake(["At most 2 procesors."], "Did you mean 'processors'?")

    def test_unknown_sentence_is_not_ignored(self):
        self.assert_mistake(["Processors should be fast."], "not a rule this tool understands")

    def test_missing_full_stop(self):
        self.assert_mistake(["At most 2 processors"], "full stop")

    def test_added_part_must_help(self):
        self.assert_mistake(["At least 1 power supply; add fast processor."], "would not help")

    def test_requirement_above_the_limit(self):
        self.assert_mistake(["At most 2 power supplies.", "2 or more processors need at least 3 power supplies."],
                            f"line {FIRST_RULE_LINE} allows at most 2", line=FIRST_RULE_LINE + 1)

    def test_requirement_above_the_limit_of_its_category(self):
        self.assert_mistake(["At most 2 power supplies.",
                             "2 or more processors need at least 3 small power supplies."],
                            f"line {FIRST_RULE_LINE} allows at most 2", line=FIRST_RULE_LINE + 1)

    def test_added_part_must_be_a_part(self):
        self.assert_mistake(["At least 1 power supply; add power supply."], "is a category")

    def test_part_cannot_exclude_its_own_category(self):
        self.assert_mistake(["Small power supplies cannot be combined with power supplies."], "cannot exclude")
        self.assert_mistake(["Power supplies cannot be combined with small power supplies."], "cannot exclude")

    def test_two_limits_for_one_target(self):
        self.assert_mistake(["At most 2 processors.", "At most 4 processors."], "already has a limit",
                            line=FIRST_RULE_LINE + 1)

    def test_every_mistake_is_reported_at_once(self):
        with self.assertRaises(SpecError) as caught:
            compile_rules("At most 2 widgets.", "At most 2 processors.", "At least 1 gadget.")
        self.assertEqual([line for line, _ in caught.exception.problems], [FIRST_RULE_LINE, FIRST_RULE_LINE + 2])

    def test_unnumbered_line_in_rules_is_an_error(self):
        with self.assertRaisesRegex(SpecError, "expected a numbered rule"):
            compile_spec(SPEC.format(rules="At most 2 processors."))

    def test_bad_price_category_and_duplicate_id(self):
        base = SPEC.format(rules="1. At most 2 processors.")
        for old, new, message in [("$200.00", "200", "is not a price"),
                                  ("| CPU | processors |", "| CPU | processor |", "unknown category"),
                                  ("| PSU | power |", "| CPU | power |", "used twice"),
                                  ("| PSU | power |", "| power | power |", "also a category"),
                                  ("## Parts", "## Part", "unknown section"),
                                  ("| ID | One | Many |", "| ID | Many | One |", "Categories table needs")]:
            with self.subTest(message), self.assertRaisesRegex(SpecError, message):
                compile_spec(base.replace(old, new))


class CommandLine(unittest.TestCase):

    def run_tool(self, *args):
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()) as errors:
            code = spec_to_rules.main([str(arg) for arg in args])
        return code, errors.getvalue()

    def test_check_notices_when_the_spec_changed(self):
        with tempfile.TemporaryDirectory() as folder:
            spec, output = Path(folder, "spec.md"), Path(folder, "out.json")
            spec.write_text(SPEC.format(rules="1. At most 2 processors."), encoding="utf-8")
            self.assertEqual(self.run_tool(spec, "-o", output)[0], 0)
            self.assertEqual(self.run_tool(spec, "-o", output, "--check")[0], 0)

            spec.write_text(SPEC.format(rules="1. At most 4 processors."), encoding="utf-8")
            code, errors = self.run_tool(spec, "-o", output, "--check")
            self.assertEqual(code, 1)
            self.assertIn("does not match", errors)

    def test_nothing_is_written_when_the_spec_is_wrong(self):
        with tempfile.TemporaryDirectory() as folder:
            spec, output = Path(folder, "spec.md"), Path(folder, "out.json")
            spec.write_text(SPEC.format(rules="1. At most 2 widgets."), encoding="utf-8")
            self.assertEqual(self.run_tool(spec, "-o", output)[0], 1)
            self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()
