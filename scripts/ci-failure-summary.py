"""Allowlisted failure categories and synthetic test names. No log excerpts or artifacts."""
from pathlib import Path
import os
import re
import xml.etree.ElementTree as ET

root = Path("app/build/test-results/testDebugUnitTest")
reports = sorted(root.glob("TEST-*.xml"))
failed = []
for report in reports:
    tree = ET.parse(report).getroot()
    for case in tree.findall("testcase"):
        if case.find("failure") is not None or case.find("error") is not None:
            identity = case.get("classname", "") + "." + case.get("name", "")
            if re.fullmatch(r"[A-Za-z][A-Za-z0-9_.]{0,200}", identity):
                failed.append(identity)
            else:
                failed.append("SYNTHETIC_TEST_NAME_OMITTED")

log = Path(os.environ["RUNNER_TEMP"]) / "helix-verification.txt"
text = log.read_text(errors="replace") if log.is_file() else ""
patterns = {
    "DEPENDENCY_NETWORK": r"Could not (resolve|GET|HEAD)|UnknownHostException|Connection timed out|Read timed out",
    "COMPILATION": r"Compilation error|Android resource linking failed",
    "LINT": r"Lint found .*errors|Lint infrastructure error",
    "DAEMON": r"daemon (disappeared|has been stopped)|OutOfMemoryError",
}
categories = [name for name, pattern in patterns.items() if re.search(pattern, text, re.I)]
if failed:
    categories.append("UNIT_TEST")
print("::notice::Verification categories=" + ",".join(categories or ["UNCLASSIFIED"]) +
      f" synthetic_reports={len(reports)} failed_cases={len(failed)}")
for identity in failed[:10]:
    print("::notice::Failed synthetic test=" + identity)
