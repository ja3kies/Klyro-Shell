#!/usr/bin/env bash
# Local defensive regressions only. Provide already-available JDK and test libraries.
set -euo pipefail
: "${JAVA_HOME:?Point JAVA_HOME at a JDK (17 or later)}"
: "${JUNIT_JAR:?Point JUNIT_JAR at the JUnit 4 jar}"
: "${HAMCREST_JAR:?Point HAMCREST_JAR at the Hamcrest jar}"
: "${ANDROID_TEST_JAR:?Point ANDROID_TEST_JAR at the Android host test jar}"
cd "$(dirname "$0")/.."
EVIDENCE="${1:-build/defensive-audit}"
mkdir -p "$EVIDENCE"
TEMP=$(mktemp -d)
trap 'rm -rf "$TEMP"' EXIT
MP=app/src/main/java/com/oryn/terminal
TP=app/src/test/java/com/oryn/terminal
CP="$JUNIT_JAR:$HAMCREST_JAR:$ANDROID_TEST_JAR"

python3 tools/klyro_defensive_audit.py "$EVIDENCE/source.json"
cat > "$TEMP/AuditJUnit.java" <<'JAVA'
import java.util.HashSet;
import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

public class AuditJUnit {
    public static void main(String[] args) throws Exception {
        var runner = new JUnitCore();
        runner.addListener(new RunListener() {
            private final HashSet<String> failed = new HashSet<>();
            private final HashSet<String> skipped = new HashSet<>();
            private String key(Description d) { return d.getClassName() + "#" + d.getMethodName(); }
            @Override public void testFailure(Failure f) { failed.add(key(f.getDescription())); }
            @Override public void testAssumptionFailure(Failure f) { skipped.add(key(f.getDescription())); }
            @Override public void testIgnored(Description d) { System.out.println("SKIP\t" + key(d)); }
            @Override public void testFinished(Description d) {
                var id = key(d);
                System.out.println((failed.contains(id) ? "FAIL" : skipped.contains(id) ? "SKIP" : "PASS")
                        + "\t" + id);
            }
        });
        var classes = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) classes[i] = Class.forName(args[i]);
        var result = runner.run(classes);
        result.getFailures().forEach(f -> System.err.println(f.getTrace()));
        if (!result.wasSuccessful()) System.exit(1);
    }
}
JAVA
"$JAVA_HOME/bin/javac" --release 17 -cp "$CP" -d "$TEMP"   "$TEMP/AuditJUnit.java"   terminal-emulator/src/main/java/com/termux/terminal/*.java terminal-emulator/src/test/java/com/termux/terminal/*.java   "$MP"/ui/{ClipboardPastePolicy,TerminalActionPolicy,TerminalPasteReview,TerminalNavigationPolicy}.java   "$TP"/ui/{ClipboardPastePolicyTest,TerminalActionPolicyTest,TerminalPasteReviewTest,TerminalNavigationPolicyTest}.java   "$MP"/diagnostics/{FreezeEvents,FreezeReportStore,FreezeWatchdog,StabilityScenario}.java   "$TP"/diagnostics/{FreezeEventsTest,FreezeReportStoreTest,FreezePreviewTest,FreezeWatchdogTest,FreezeRuntimeAdversarialTest,FreezeConvergenceTest}.java   "$MP"/updates/Update{Route,Cache}Policy.java "$TP"/updates/Update{Route,Cache}PolicyTest.java   "$MP"/workspace/KlyroWorkspaceCatalog.java "$TP"/workspace/KlyroWorkspaceCatalogTest.java

classes=()
while IFS= read -r cls; do classes+=("$cls"); done < <(
  find "$TEMP" -name '*Test.class' ! -name 'TerminalClearSequenceTest.class' ! -name 'Unicode15WidthTest.class' |
    sed "s#^$TEMP/##;s#/#.#g;s/\.class$//" | sort
)
"$JAVA_HOME/bin/java" -cp "$TEMP:$CP" AuditJUnit "${classes[@]}" | tee "$EVIDENCE/jvm.log"
python3 - "$EVIDENCE" <<'PY'
import json
from pathlib import Path
import sys
path = Path(sys.argv[1])
source = json.loads((path / "source.json").read_text())
jvm = [dict(zip(("result", "id"), line.split("\t", 1))) for line in (path / "jvm.log").read_text().splitlines()
       if line.startswith(("PASS\t", "FAIL\t", "SKIP\t"))]
assert len({r["id"] for r in source + jvm}) == len(source + jvm), "Duplicate case IDs"
print(f"Verified: {len(source)} source/tool checks + {len(jvm)} individual JVM scenarios")
passed = sum(r["result"] == "PASS" for r in source + jvm)
assert passed >= 250, f"Defensive gate: only {passed} distinct cases passed"
assert all(r["result"] == "PASS" for r in source + jvm), "Some checks were skipped or failed"
(path / "jvm.json").write_text(json.dumps(jvm, indent=2) + "\n")
PY
