"""Review the candidate tree against the same merge base used for discovery."""

import ast
import io
import os
import re
import tokenize
from collections import Counter
from pathlib import Path
from xml.etree import ElementTree as ET

from doctor import git
from guidance import changed_paths

CODE = {".kt", ".kts", ".java", ".py"}
TOKENS = re.compile(r'(?P<comment>//[^\n]*|/\*.*?\*/)|""".*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', re.S)
SUPPRESS = re.compile(r"@(?:\w+\s*:\s*)?(?:\w+\.)*(?:Suppress(?:Warnings|Lint)?)\s*\(")
DIRECTIVE = re.compile(r"\b(?:noinspection|ktlint-disable|detekt:disable)\b[^\n*]*")
ASSERT = re.compile(r"\b(assert\w*|fail|verify|check|require)\s*\(")
FUNCTION = re.compile(r"\bfun\s+([\w\`]+)\s*\(")


def size_review(lines):
    if lines > 1000:
        return "refactor candidate, justify a cohesive domain engine, generated code or fixture catalog in the PR"
    if lines > 800:
        return "document cohesion or generated/fixture ownership in the PR"
    if lines > 500:
        return "review cohesion and responsibility boundaries"
    return None


def added(previous, candidate):
    counts = Counter(value for _, value in previous)
    for line, value in candidate:
        if counts[value]:
            counts[value] -= 1
        else:
            yield line, value


def calls(source, masked, pattern):
    for match in pattern.finditer(masked):
        depth = 1
        end = match.end() - 1
        for end in range(match.end(), len(masked)):
            depth += (masked[end] == "(") - (masked[end] == ")")
            if not depth:
                break
        yield match.start(), source[match.start():end + 1]


def kotlin_signals(source):
    comments, suppressions, assertions = [], [], []

    def line(offset):
        return source.count("\n", 0, offset) + 1

    def mask(match):
        comment = match["comment"]
        if comment:
            comments.append((line(match.start()), comment))
            for marker in DIRECTIVE.finditer(comment):
                suppressions.append((line(match.start() + marker.start()), marker.group()))
        return re.sub(r"[^\n]", " ", match.group())

    masked = TOKENS.sub(mask, source)
    aliases = re.findall(r"(?m)^\s*import\s+[\w.]+\.(?:Suppress|SuppressLint|SuppressWarnings)\s+as\s+(\w+)", masked)
    suppression = SUPPRESS
    if aliases:
        suppression = re.compile(SUPPRESS.pattern + r"|@(?:\w+:)?(?:" + "|".join(aliases) + r")\s*\(")
    for offset, call in calls(source, masked, suppression):
        annotation, _, arguments = call.partition("(")
        rules = [part.strip() for part in arguments.rstrip(")").split(",") if part.strip()]
        for rule in rules or [""]:
            suppressions.append((line(offset), (annotation.strip(), rule)))
    functions = iter(FUNCTION.finditer(masked))
    following = next(functions, None)
    scope = ""
    for offset, call in calls(source, masked, ASSERT):
        while following and following.start() < offset:
            scope = following[1]
            following = next(functions, None)
        start = source.rfind("\n", 0, offset) + 1
        while start and source[start:offset].lstrip().startswith("."):
            start = source.rfind("\n", 0, start - 1) + 1
        receiver = source[start:offset].strip()
        assertions.append((line(offset), (scope, receiver, call)))
    return comments, suppressions, assertions


def python_signals(source):
    comments = [(t.start[0], t.string) for t in tokenize.generate_tokens(io.StringIO(source).readline)
                if t.type == tokenize.COMMENT and not t.string.startswith("#!")]
    assertions = []
    for node in ast.walk(ast.parse(source)):
        if isinstance(node, ast.Assert) or (isinstance(node, ast.Call) and
                getattr(node.func, "attr", "").startswith(("assert", "fail"))):
            assertions.append((node.lineno, ast.dump(node)))
    return comments, [], assertions


def xml_signals(source):
    if not source:
        return [], [], []
    comments = [(source.count("\n", 0, m.start()) + 1, m.group()) for m in re.finditer("<!--.*?-->", source, re.S)]
    clean = re.sub("<!--.*?-->", lambda m: "\n" * m.group().count("\n"), source, flags=re.S)
    suppressions = [(clean.count("\n", 0, m.start()) + 1, m.group())
                    for m in re.finditer(r"""tools:ignore\s*=\s*["'][^"']*["']""", clean)]
    return comments, suppressions, []


def baseline_entries(source):
    if not source:
        return Counter()
    root = ET.fromstring(source)
    entries = Counter()
    for item in root.iter():
        if item.tag == "ID":
            entries[item.text] += 1
        if item.tag in ("issue", "error"):
            files = tuple(location.get("file") for location in item.findall("location"))
            entries[item.get("id"), item.get("message"), item.get("source"), item.get("file"), files] += 1
    return entries


def inspect(path, before, after):
    if before == after:
        return [], []
    errors, notes = [], []
    if path.name == ".editorconfig" or (path.as_posix().startswith("config/detekt/") and path.suffix in (".yml", ".yaml")):
        notes.append(f"{path}:1 review analysis policy changes")
    if "baseline" in path.name.lower():
        notes.append(f"{path}:1 review baseline change")
        if path.suffix == ".xml":
            try:
                growth = baseline_entries(after) - baseline_entries(before)
            except ET.ParseError as error:
                raise ValueError(f"{path}:{error.position[0]} malformed analysis baseline") from error
            if growth:
                errors.append(f"{path}:1 analysis baseline gained new or replaced entries ({sum(growth.values())})")
    if path.suffix not in CODE | {".xml"}:
        return errors, notes
    if path.suffix in CODE:
        lines = len(after.splitlines())
        reason = size_review(lines)
        if reason:
            notes.append(f"{path}:{lines} {lines} lines, {reason}")
    signals = {".py": python_signals, ".xml": xml_signals}.get(path.suffix, kotlin_signals)
    try:
        old_comments, old_suppressions, old_asserts = signals(before)
        comments, suppressions, assertions = signals(after)
    except (SyntaxError, tokenize.TokenError) as exc:
        raise ValueError(f"{path} cannot inspect Python changes: {exc.args[0]}") from exc
    for line, _ in added(old_suppressions, suppressions):
        errors.append(f"{path}:{line} new or expanded suppression, remove it or review policy explicitly")
    for line, _ in added(old_comments, comments):
        notes.append(f"{path}:{line} review added comment")
    if {"test", "androidTest"} & set(path.parts) or path.name.startswith("test_") or path.name.endswith("Test.kt"):
        for line, _ in added(assertions, old_asserts):
            notes.append(f"{path}:{line} (base) verify removed or changed assertion still protects the behavior")
    return errors, notes


def findings(base):
    tracked = set(git("ls-tree", "-r", "--name-only", "-z", base).split(b"\0"))
    errors, notes = [], []
    for name in sorted(changed_paths(base)):
        path = Path(name)
        if (path.suffix not in CODE | {".xml"} and "baseline" not in path.name.lower()
                and path.name != ".editorconfig" and not name.startswith("config/detekt/")):
            continue
        before = git("show", f"{base}:{name}") if os.fsencode(name) in tracked else b""
        after = path.read_bytes() if path.is_file() and not path.is_symlink() else b""
        if b"\0" in before or b"\0" in after:
            notes.append(f"{path}:1 review binary change")
            continue
        problems, review = inspect(path, before.decode(), after.decode())
        errors.extend(problems)
        notes.extend(review)
    return errors, notes
