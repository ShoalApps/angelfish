#!/usr/bin/env python3
"""Prints why phone tests failed, so the reason is in the job's log and not only in its report."""
import glob
import xml.etree.ElementTree as ET

for path in glob.glob("app/build/outputs/androidTest-results/connected/**/*.xml", recursive=True):
    for case in ET.parse(path).getroot().iter("testcase"):
        failures = case.findall("failure") + case.findall("error")
        name = f"{case.get('classname')}.{case.get('name')}"
        print("FAILED" if failures else "passed", name, f"({case.get('time')}s)")
        for failure in failures:
            print("\n".join((failure.text or failure.get("message") or "").splitlines()[:25]))
