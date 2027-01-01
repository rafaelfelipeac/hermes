import json
import tempfile
import unittest
from pathlib import Path

from mutations import POLICY, check_case, invoke, plan


def install_fixture(runner):
    path = runner.root / POLICY
    targets = json.loads(path.read_text())
    for name, target in targets.items():
        target["test"] = "demo.ExampleTest#works"
        target["source"] = f"app/src/main/{name}.kt"
        runner.file(target["source"], target["line"])
    path.write_text(json.dumps(targets))
    wrapper = runner.root / "gradlew"
    runner.file("gradlew", """
if [ "$8" = --project-dir ]; then
    [ "$7" = demo.ExampleTest.works ] || exit 13
    echo '> Task :app:compileDebugKotlin'
    echo '> Task :app:testDebugUnitTest'
    code=0
    failure=''
    for file in app/src/main/pace.kt app/src/main/quantity.kt; do
        if ! cmp -s "$file" "$9/$file"; then
            if [ "$MODE" != survive ]; then
                code=1
                echo '> Task :app:testDebugUnitTest FAILED'
                failure='<failure type="java.lang.AssertionError">at demo.ExampleTest.works(Test.kt:1)</failure>'
            fi
        fi
    done
    dir="$9/app/build/test-results/testDebugUnitTest"
    mkdir -p "$dir"
    echo '<testsuite name="demo.ExampleTest" tests="1" failures="'"$code"'" errors="0" skipped="0"><testcase classname="demo.ExampleTest" name="works">'"$failure"'</testcase></testsuite>' > "$dir/TEST-demo.xml"
    exit "$code"
fi
""" + wrapper.read_text())


class MutationTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.folder = self.root / "pace-mutant"
        self.folder.mkdir()
        self.test = "demo.ExampleTest#works"
        self.log = self.folder / "gradle.log"
        self.log.write_text("> Task :app:compileDebugKotlin\n> Task :app:testDebugUnitTest\n"
                            "> Task :app:testDebugUnitTest FAILED\n")
        self.xml = self.folder / "test.xml"
        self.valid = ('<testsuite name="demo.ExampleTest" tests="1" failures="1" errors="0" skipped="0">'
                      '<testcase classname="demo.ExampleTest" name="works">'
                      '<failure type="java.lang.AssertionError">at demo.ExampleTest.works(Test.kt:1)</failure>'
                      '</testcase></testsuite>')
        self.xml.write_text(self.valid)

    def test_only_an_assertion_in_the_intended_test_kills_the_mutant(self):
        check_case(self.folder, "mutant", self.test, 1)
        for old, new in (("works", "other"), ("AssertionError", "IllegalStateException"),
                         ("at demo.", "at other."), ('skipped="0"', 'skipped="1"'),
                         ("</failure>", "\nCaused by: java.lang.NullPointerException</failure>"),
                         ("</testcase>", "<skipped/></testcase>")):
            with self.subTest(new=new), self.assertRaises(ValueError):
                self.xml.write_text(self.valid.replace(old, new))
                check_case(self.folder, "mutant", self.test, 1)

    def test_survival_compile_failure_and_cached_build_cannot_pass(self):
        for code in (0, 23):
            with self.assertRaises(ValueError):
                check_case(self.folder, "mutant", self.test, code)
        for log in ("Compilation failed", self.log.read_text().replace("Kotlin", "Kotlin UP-TO-DATE")):
            self.log.write_text(log)
            with self.assertRaises(ValueError):
                check_case(self.folder, "mutant", self.test, 1)

    def test_old_xml_is_rejected_before_execution(self):
        stale = self.root / "app/build/test-results/testDebugUnitTest/TEST-old.xml"
        stale.parent.mkdir(parents=True)
        stale.write_text(self.valid)
        with self.assertRaisesRegex(ValueError, "Stale"):
            invoke(self.root, self.folder, self.test, ())

    def test_plan_requires_both_unique_sites_and_discovered_tests(self):
        result = {"discovered": {"jvm": [self.test]}}
        path = self.root / POLICY
        path.parent.mkdir(parents=True)
        targets = {}
        for name, line in (("pace", "return a / (b / c)"), ("quantity", "return x <= y")):
            source = f"app/src/main/{name}.kt"
            (self.root / source).parent.mkdir(parents=True, exist_ok=True)
            (self.root / source).write_text(line)
            targets[name] = dict(source=source, line=line, test=self.test)
        path.write_text(json.dumps(targets))
        cases = list(plan(result, self.root))
        self.assertEqual(len(cases), 6)
        for before, mutant, after in (cases[:3], cases[3:]):
            self.assertEqual(before[3], after[3])
            self.assertNotEqual(before[3], mutant[3])
        with self.assertRaisesRegex(ValueError, "Invalid mutation target"):
            list(plan({"discovered": {"jvm": []}}, self.root))
        for count in (0, 2):
            (self.root / source).write_text((line + "\n") * count)
            with self.assertRaisesRegex(ValueError, "Expected one"):
                list(plan(result, self.root))
        del targets["quantity"]
        path.write_text(json.dumps(targets))
        with self.assertRaisesRegex(ValueError, "mutation targets"):
            list(plan(result, self.root))
